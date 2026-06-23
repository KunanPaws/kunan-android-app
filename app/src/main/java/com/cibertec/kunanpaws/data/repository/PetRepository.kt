package com.cibertec.kunanpaws.data.repository

import android.net.Uri
import android.util.Log
import com.cibertec.kunanpaws.data.local.dao.PetDao
import com.cibertec.kunanpaws.data.local.entities.PetEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class PetRepository(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val petDao: PetDao
) {

    fun getAvailablePets(): Flow<List<PetEntity>> = petDao.getAllAvailablePets()
    fun getShelterPets(shelterId: String): Flow<List<PetEntity>> = petDao.getPetsByShelter(shelterId)
    fun getAvailableShelterPets(shelterId: String): Flow<List<PetEntity>> = petDao.getAvailablePetsByShelter(shelterId)
    fun getPetById(petId: String): Flow<PetEntity?> = petDao.getPetById(petId)
    fun getAllPetsFlow(): Flow<List<PetEntity>> = petDao.getAllPets()

    suspend fun adoptPet(petId: String): Result<Boolean> {
        return try {
            firestore.collection("Pets").document(petId).update("status", "adoptado").await()
            petDao.updatePetStatus(petId, "adoptado")
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncAvailablePets() {
        try {
            val snapshot = firestore.collection("Pets").whereEqualTo("status", "disponible").get().await()
            val remotePets = snapshot.documents.map { doc ->
                PetEntity(
                    id = doc.id,
                    shelterId = doc.getString("shelterId") ?: "",
                    name = doc.getString("name") ?: "",
                    species = doc.getString("species") ?: "Perro",
                    age = doc.getString("age") ?: "",
                    size = doc.getString("size") ?: "Mediano",
                    gender = doc.getString("gender") ?: "",
                    health = doc.getString("health") ?: "Sano",
                    history = doc.getString("history") ?: "",
                    photoUrl = doc.getString("photoUrl") ?: "",
                    status = doc.getString("status") ?: "disponible"
                )
            }
            petDao.insertPets(remotePets)
        } catch (e: Exception) {
            Log.e("PetRepository", "Error sincronizando: ${e.message}")
        }
    }

    suspend fun addPet(
        shelterId: String,
        name: String,
        age: String,
        gender: String,
        size: String,
        health: String,
        history: String,
        photoUri: Uri?
    ): Result<Boolean> {
        return try {
            val petId = UUID.randomUUID().toString()
            var downloadUrl = ""

            if (photoUri != null) {
                // FIX: misma convención de ruta que updatePet (pets/{petId}.jpg), así
                // siempre sabemos dónde está la foto de cada mascota sin importar el refugio.
                val imageRef = storage.reference.child("pets/$petId.jpg")
                imageRef.putFile(photoUri).await()
                downloadUrl = imageRef.downloadUrl.await().toString()
            }

            val newPet = PetEntity(
                id = petId,
                shelterId = shelterId,
                name = name,
                age = age,
                size = size,
                gender = gender,
                health = health,
                history = history,
                photoUrl = downloadUrl,
                status = "disponible"
            )

            firestore.collection("Pets").document(petId).set(newPet).await()
            petDao.insertSinglePet(newPet)

            // Actualizamos el contador de animalitos del refugio en Firestore
            firestore.collection("shelters").document(shelterId)
                .update("totalAnimals", com.google.firebase.firestore.FieldValue.increment(1))
                .await()

            Result.success(true)
        } catch (e: Exception) {
            Log.e("PetRepository", "Error al guardar mascota: ${e.message}")
            Result.failure(e)
        }
    }

    // FIX: método updatePet que faltaba para el flujo de edición del dashboard
    suspend fun updatePet(
        petId: String,
        name: String,
        age: String,
        gender: String,
        size: String,
        health: String,
        history: String,
        photoUri: Uri?
    ): Result<Boolean> {
        return try {
            // Guardamos la foto anterior ANTES de sobrescribir, para poder borrarla después
            val existingPet = petDao.getPetByIdOnce(petId)
            val oldPhotoUrl = existingPet?.photoUrl

            val updates = mutableMapOf<String, Any>(
                "name" to name,
                "age" to age,
                "gender" to gender,
                "size" to size,
                "health" to health,
                "history" to history
            )

            // Solo subimos nueva foto si el refugio seleccionó una
            var newPhotoUrl: String? = null
            if (photoUri != null) {
                val imageRef = storage.reference.child("pets/$petId.jpg")
                imageRef.putFile(photoUri).await()
                newPhotoUrl = imageRef.downloadUrl.await().toString()
                updates["photoUrl"] = newPhotoUrl
            }

            // Actualizar en Firestore
            firestore.collection("Pets").document(petId).update(updates).await()

            // Actualizar en Room (traemos el registro actual y lo reemplazamos con los nuevos datos)
            if (existingPet != null) {
                val updatedPet = existingPet.copy(
                    name = name,
                    age = age,
                    gender = gender,
                    size = size,
                    health = health,
                    history = history,
                    photoUrl = newPhotoUrl ?: existingPet.photoUrl
                )
                petDao.insertSinglePet(updatedPet)
            }

            // FIX: si se subió una foto nueva, borramos la anterior de Storage (si existía
            // y apunta a una ruta distinta a la nueva, para no borrar el archivo recién subido)
            if (newPhotoUrl != null && !oldPhotoUrl.isNullOrBlank()) {
                try {
                    val oldRef = storage.getReferenceFromUrl(oldPhotoUrl)
                    val newRef = storage.getReferenceFromUrl(newPhotoUrl)
                    if (oldRef.path != newRef.path) {
                        oldRef.delete().await()
                    }
                } catch (e: Exception) {
                    Log.w("PetRepository", "No se pudo borrar la foto anterior: ${e.message}")
                }
            }

            Result.success(true)
        } catch (e: Exception) {
            Log.e("PetRepository", "Error al actualizar mascota: ${e.message}")
            Result.failure(e)
        }
    }

    // FIX: elimina al peludito de Firestore, Room, su foto en Storage y descuenta el contador del refugio
    suspend fun deletePet(petId: String, shelterId: String): Result<Boolean> {
        return try {
            val existingPet = petDao.getPetByIdOnce(petId)

            firestore.collection("Pets").document(petId).delete().await()
            petDao.deletePetById(petId)

            firestore.collection("shelters").document(shelterId)
                .update("totalAnimals", com.google.firebase.firestore.FieldValue.increment(-1))
                .await()

            if (!existingPet?.photoUrl.isNullOrEmpty()) {
                try {
                    storage.getReferenceFromUrl(existingPet!!.photoUrl).delete().await()
                } catch (e: Exception) {
                    Log.w("PetRepository", "No se pudo borrar la foto: ${e.message}")
                }
            }

            Result.success(true)
        } catch (e: Exception) {
            Log.e("PetRepository", "Error al eliminar mascota: ${e.message}")
            Result.failure(e)
        }
    }
}
