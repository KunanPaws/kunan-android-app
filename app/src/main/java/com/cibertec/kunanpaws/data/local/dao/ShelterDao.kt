package com.cibertec.kunanpaws.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.cibertec.kunanpaws.data.local.entities.ShelterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShelterDao {

    // 1. Inserción (Se usa cuando bajamos datos de Firestore)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShelters(shelters: List<ShelterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSingleShelter(shelter: ShelterEntity)

    // 2. Actualización (Por si el refugio edita su info desde la app)
    @Update
    suspend fun updateShelter(shelter: ShelterEntity)

    // 3. Lectura Individual (Para el Panel de Administración del Refugio)
    @Query("SELECT * FROM shelters_table WHERE shelterId = :shelterId LIMIT 1")
    fun getShelterById(shelterId: String): Flow<ShelterEntity?>

    // 4. Lectura Múltiple (Para el RecyclerView de la pantalla Explorador de la Persona)
    @Query("SELECT * FROM shelters_table")
    fun getAllShelters(): Flow<List<ShelterEntity>>
}