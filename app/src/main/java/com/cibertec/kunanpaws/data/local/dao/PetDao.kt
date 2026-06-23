package com.cibertec.kunanpaws.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.cibertec.kunanpaws.data.local.entities.PetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PetDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPets(pets: List<PetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSinglePet(pet: PetEntity)

    @Query("SELECT * FROM pets_table WHERE status = 'disponible'")
    fun getAllAvailablePets(): Flow<List<PetEntity>>

    @Query("SELECT * FROM pets_table WHERE shelterId = :shelterId")
    fun getPetsByShelter(shelterId: String): Flow<List<PetEntity>>

    // FIX: necesario para calcular la cantidad real de animalitos por refugio en el Explorador
    @Query("SELECT * FROM pets_table")
    fun getAllPets(): Flow<List<PetEntity>>

    @Query("UPDATE pets_table SET status = :newStatus WHERE id = :petId")
    suspend fun updatePetStatus(petId: String, newStatus: String)

    @Query("SELECT * FROM pets_table WHERE id = :petId LIMIT 1")
    fun getPetById(petId: String): Flow<PetEntity?>

    // FIX: versión suspend (sin Flow) necesaria para PetRepository.updatePet
    @Query("SELECT * FROM pets_table WHERE id = :petId LIMIT 1")
    suspend fun getPetByIdOnce(petId: String): PetEntity?

    @Query("DELETE FROM pets_table WHERE id = :petId")
    suspend fun deletePetById(petId: String)

    // Solo los disponibles (excluye adoptados) — usado en el detalle del refugio
    @Query("SELECT * FROM pets_table WHERE shelterId = :shelterId AND status = 'disponible'")
    fun getAvailablePetsByShelter(shelterId: String): Flow<List<PetEntity>>
}
