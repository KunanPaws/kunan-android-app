package com.cibertec.kunanpaws.data.remote

import com.cibertec.kunanpaws.data.local.entities.PetEntity
import com.cibertec.kunanpaws.utils.Constants
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class PetRemoteDataSource(private val firestore: FirebaseFirestore) {

    suspend fun fetchPetsByShelter(shelterId: String): List<PetEntity> {
        val snapshot = firestore.collection(Constants.COL_PETS)
            .whereEqualTo("shelterId", shelterId)
            .get()
            .await()
        return snapshot.toObjects(PetEntity::class.java)
    }

    suspend fun updatePetStatus(petId: String, status: String) {
        firestore.collection(Constants.COL_PETS)
            .document(petId)
            .update("status", status)
            .await()
    }
}