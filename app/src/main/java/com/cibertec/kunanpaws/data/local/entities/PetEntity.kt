package com.cibertec.kunanpaws.data.local.entities


import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pets_table")
data class PetEntity(
    @PrimaryKey
    val id: String= "",          // Generado por Firestore
    val shelterId: String= "",    // UID del refugio al que pertenece
    val name: String= "",
    val species: String= "",      // "Perro", "Gato"
    val age: String= "",
    val size: String= "",
    val gender: String= "",
    val health: String= "",
    val history: String= "",
    val photoUrl: String= "",
    val status: String= "disponible"        // "disponible" o "adoptado"
)
