package com.cibertec.kunanpaws.data.repository

import android.util.Log
import com.cibertec.kunanpaws.data.local.dao.ShelterDao
import com.cibertec.kunanpaws.data.local.entities.ShelterEntity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.Flow

class ShelterRepository(
    private val shelterDao: ShelterDao,
    private val firestore: FirebaseFirestore
) {
    // FIX: colección "shelters" (minúscula), consistente con UserRepository
    private val COLLECTION = "shelters"

    fun getAllShelters(): Flow<List<ShelterEntity>> = shelterDao.getAllShelters()

    fun getShelterById(shelterId: String): Flow<ShelterEntity?> = shelterDao.getShelterById(shelterId)

    suspend fun insertSingleShelter(shelter: ShelterEntity) = shelterDao.insertSingleShelter(shelter)

    suspend fun syncShelters() {
        try {
            val snapshot = firestore.collection(COLLECTION).get().await()
            val remoteShelters = snapshot.documents.mapNotNull { doc ->
                ShelterEntity(
                    shelterId = doc.id,
                    name = doc.getString("name") ?: "Refugio Sin Nombre",
                    description = doc.getString("description") ?: "",
                    address = doc.getString("address") ?: "",
                    phone = doc.getString("phone") ?: "",
                    totalAnimals = doc.getLong("totalAnimals")?.toInt() ?: 0
                )
            }
            shelterDao.insertShelters(remoteShelters)
        } catch (e: Exception) {
            Log.e("ShelterRepository", "Error sincronizando refugios: ${e.message}")
        }
    }
}
