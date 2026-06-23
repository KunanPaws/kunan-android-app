package com.cibertec.kunanpaws.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "donations_table")
data class DonationEntity(
    @PrimaryKey
    val id: String,           // Generado por Firestore
    val userId: String,       // Quién dona
    val shelterId: String,    // A qué refugio
    val amount: Double,
    val paymentMethod: String,// "Yape" o "Plin"
    val voucherUrl: String,   // URL de Firebase Storage
    val timestamp: Long       // Para ordenar el historial
)
