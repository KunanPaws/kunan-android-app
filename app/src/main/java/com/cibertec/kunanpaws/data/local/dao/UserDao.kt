package com.cibertec.kunanpaws.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.cibertec.kunanpaws.data.local.entities.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Query("SELECT * FROM users_table WHERE uid = :uid LIMIT 1")
    fun getUser(uid: String): Flow<UserEntity?>

    // Versión suspend para consultas puntuales sin Flow
    @Query("SELECT * FROM users_table WHERE uid = :uid LIMIT 1")
    suspend fun getUserOnce(uid: String): UserEntity?
}
