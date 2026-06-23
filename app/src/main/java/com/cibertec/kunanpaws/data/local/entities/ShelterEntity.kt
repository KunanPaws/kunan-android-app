package com.cibertec.kunanpaws.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shelters_table")
data class ShelterEntity(
    @PrimaryKey
    val shelterId: String,    // Es el mismo UID de UserEntity
    val name: String,
    val description: String,  // Para la frase "Luchando por los peluditos..." del wireframe
    val address: String,
    val phone: String,
    val totalAnimals: Int     // Para estadísticas rápidas
)