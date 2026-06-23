package com.cibertec.kunanpaws.ui.shelter

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cibertec.kunanpaws.data.local.entities.PetEntity
import com.cibertec.kunanpaws.data.repository.PetRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class ShelterDashboardViewModel(
    private val shelterId: String,
    private val petRepository: PetRepository,
    private val shelterRepository: ShelterRepository
) : ViewModel() {

    val myPets: StateFlow<List<PetEntity>> = petRepository.getShelterPets(shelterId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // FIX: nombre del refugio para el header del dashboard (no se estaba mostrando)
    val shelterName: StateFlow<String> = shelterRepository.getShelterById(shelterId)
        .map { it?.name ?: "" }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    // FIX: monto "recaudado" simulado (no hay módulo de donaciones por refugio aún),
    // tope S/.5000. Se calcula una sola vez por instancia de ViewModel, no en cada
    // recomposición, para que no cambie cada vez que se actualiza la lista de mascotas.
    val recaudadoMonto: Int = Random.nextInt(0, 5001)

    // FIX: "En adopción" ahora refleja el total real de peluditos con status "adoptado"
    val totalAdoptados: StateFlow<Int> = myPets
        .map { pets -> pets.count { it.status.equals("adoptado", ignoreCase = true) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    // FIX: ahora realmente llama al repositorio en vez de stub
    fun saveOrUpdatePet(
        petId: String?,
        name: String,
        age: String,
        gender: String,
        size: String,
        health: String,
        history: String,
        photoUri: Uri?,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                if (petId == null) {
                    // AGREGAR: llama al repositorio real
                    val result = petRepository.addPet(
                        shelterId = shelterId,
                        name = name,
                        age = age,
                        gender = gender,
                        size = size,
                        health = health,
                        history = history,
                        photoUri = photoUri
                    )
                    if (result.isSuccess) {
                        onResult(true, "Peludito agregado con éxito")
                    } else {
                        onResult(false, result.exceptionOrNull()?.message ?: "Error al agregar")
                    }
                } else {
                    // EDITAR: llama al repositorio real
                    val result = petRepository.updatePet(
                        petId = petId,
                        name = name,
                        age = age,
                        gender = gender,
                        size = size,
                        health = health,
                        history = history,
                        photoUri = photoUri
                    )
                    if (result.isSuccess) {
                        onResult(true, "Cambios guardados")
                    } else {
                        onResult(false, result.exceptionOrNull()?.message ?: "Error al editar")
                    }
                }
            } catch (e: Exception) {
                onResult(false, e.message ?: "Ocurrió un error")
            }
        }
    }

    // FIX: elimina al peludito del refugio actual
    fun deletePet(pet: PetEntity, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val result = petRepository.deletePet(pet.id, shelterId)
                if (result.isSuccess) {
                    onResult(true, "Peludito eliminado")
                } else {
                    onResult(false, result.exceptionOrNull()?.message ?: "Error al eliminar")
                }
            } catch (e: Exception) {
                onResult(false, e.message ?: "Ocurrió un error")
            }
        }
    }

    class Factory(
        private val shelterId: String,
        private val repo: PetRepository,
        private val shelterRepository: ShelterRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ShelterDashboardViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ShelterDashboardViewModel(shelterId, repo, shelterRepository) as T
            }
            throw IllegalArgumentException("ViewModel desconocido")
        }
    }
}
