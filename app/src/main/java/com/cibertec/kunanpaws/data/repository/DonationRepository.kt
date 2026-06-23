package com.cibertec.kunanpaws.data.repository

import android.net.Uri
import com.cibertec.kunanpaws.data.local.dao.DonationDao
import com.cibertec.kunanpaws.data.local.entities.DonationEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class DonationRepository(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val donationDao: DonationDao
) {

    fun getUserDonations(userId: String): Flow<List<DonationEntity>> = donationDao.getDonationsByUser(userId)

    suspend fun submitDonation(
        userId: String, shelterId: String, amount: Double, method: String, voucherUri: Uri
    ): Result<Boolean> {
        return try {
            val donationId = UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis()

            // 1. Subir voucher a Storage
            val voucherRef = storage.reference.child("vouchers/$donationId.jpg")
            voucherRef.putFile(voucherUri).await()
            val voucherUrl = voucherRef.downloadUrl.await().toString()

            // 2. Crear registro
            val newDonation = DonationEntity(
                id = donationId, userId = userId, shelterId = shelterId,
                amount = amount, paymentMethod = method, voucherUrl = voucherUrl,
                timestamp = timestamp
            )

            // 3. Nube y Local
            firestore.collection("Donations").document(donationId).set(newDonation).await()
            donationDao.insertDonations(listOf(newDonation))

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}