package com.cibertec.kunanpaws.data.repository

import android.util.Log
import com.cibertec.kunanpaws.data.local.dao.UserDao
import com.cibertec.kunanpaws.data.local.entities.UserEntity
import com.cibertec.kunanpaws.data.local.entities.ShelterEntity
import com.cibertec.kunanpaws.data.local.dao.ShelterDao
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.Flow

class UserRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val userDao: UserDao,
    private val shelterDao: ShelterDao? = null  // opcional para no romper los que no lo pasan
) {
    // Una sola colección para todo
    private val USERS = "users"
    private val SHELTERS = "shelters"

    fun getUserProfile(uid: String): Flow<UserEntity?> = userDao.getUser(uid)

    suspend fun registerUser(email: String, pass: String, name: String, phone: String, role: String): Result<Boolean> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, pass).await()
            val uid = authResult.user?.uid ?: throw Exception("Error al obtener UID")

            val newUser = UserEntity(uid = uid, role = role, name = name, email = email, phone = phone)

            // Guardar en "users" (siempre minúscula)
            firestore.collection(USERS).document(uid).set(newUser).await()
            userDao.insertUser(newUser)

            // Si es refugio, crear también su documento en "shelters"
            if (role == "refugio") {
                val shelterData = hashMapOf(
                    "shelterId" to uid,
                    "name" to name,
                    "description" to "",
                    "address" to "",
                    "phone" to phone,
                    "totalAnimals" to 0
                )
                firestore.collection(SHELTERS).document(uid).set(shelterData).await()

                // Cachear en Room también
                shelterDao?.insertSingleShelter(
                    ShelterEntity(
                        shelterId = uid,
                        name = name,
                        description = "",
                        address = "",
                        phone = phone,
                        totalAnimals = 0
                    )
                )
            }

            Result.success(true)
        } catch (e: Exception) {
            Log.e("UserRepository", "Error en registro: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun loginUser(email: String, pass: String): Result<Boolean> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email, pass).await()
            val uid = authResult.user?.uid ?: throw Exception("Error en Login")
            syncUserProfile(uid)
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncUserProfile(uid: String) {
        val doc = firestore.collection(USERS).document(uid).get().await()
        if (doc.exists()) {
            val user = UserEntity(
                uid = doc.id,
                role = doc.getString("role") ?: "persona",
                name = doc.getString("name") ?: "Usuario",
                email = doc.getString("email") ?: "",
                phone = doc.getString("phone") ?: ""
            )
            userDao.insertUser(user)
        }
    }

    suspend fun getUserRole(uid: String): String {
        return try {
            // Primero intentamos desde Room (más rápido, sin red)
            val localUser = userDao.getUserOnce(uid)
            if (localUser != null) return localUser.role

            // Si no está en local, bajamos de Firestore
            val doc = firestore.collection(USERS).document(uid).get().await()
            doc.getString("role") ?: "persona"
        } catch (e: Exception) {
            "persona"
        }
    }

    // Usado tras un login social (Google): si la cuenta ya tenía perfil, lo sincroniza a Room.
    // Si es la primera vez que ingresa, crea su documento con el nombre/email reales de la cuenta.
    suspend fun ensureUserProfile(uid: String, defaultName: String, email: String, defaultRole: String) {
        val docRef = firestore.collection(USERS).document(uid)
        val doc = docRef.get().await()

        if (doc.exists()) {
            syncUserProfile(uid)
        } else {
            val newUser = UserEntity(uid = uid, role = defaultRole, name = defaultName, email = email, phone = "")
            docRef.set(newUser).await()
            userDao.insertUser(newUser)

            if (defaultRole == "refugio") {
                val shelterData = hashMapOf(
                    "shelterId" to uid,
                    "name" to defaultName,
                    "description" to "",
                    "address" to "",
                    "phone" to "",
                    "totalAnimals" to 0
                )
                firestore.collection(SHELTERS).document(uid).set(shelterData).await()
                shelterDao?.insertSingleShelter(
                    ShelterEntity(
                        shelterId = uid,
                        name = defaultName,
                        description = "",
                        address = "",
                        phone = "",
                        totalAnimals = 0
                    )
                )
            }
        }
    }
}
