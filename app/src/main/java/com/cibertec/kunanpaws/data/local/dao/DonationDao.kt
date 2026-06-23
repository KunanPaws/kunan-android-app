package com.cibertec.kunanpaws.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.cibertec.kunanpaws.data.local.entities.DonationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DonationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDonations(donations: List<DonationEntity>)

    // Historial de la "Persona"
    @Query("SELECT * FROM donations_table WHERE userId = :userId ORDER BY timestamp DESC")
    fun getDonationsByUser(userId: String): Flow<List<DonationEntity>>

    // Panel de control del "Refugio"
    @Query("SELECT * FROM donations_table WHERE shelterId = :shelterId ORDER BY timestamp DESC")
    fun getDonationsByShelter(shelterId: String): Flow<List<DonationEntity>>
}