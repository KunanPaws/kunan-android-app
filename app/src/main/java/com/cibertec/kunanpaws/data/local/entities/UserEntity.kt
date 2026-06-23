package com.cibertec.kunanpaws.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users_table")
data class UserEntity(
    @PrimaryKey
    val uid: String,
    val email: String,
    val role: String,
    val name: String, // "persona" o "refugio"
    val phone: String = ""
)