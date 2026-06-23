package com.cibertec.kunanpaws.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cibertec.kunanpaws.data.local.entities.PetEntity
import com.cibertec.kunanpaws.data.local.entities.ShelterEntity
import com.cibertec.kunanpaws.data.repository.PetRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class RefugeDetailViewModel(
    shelterId: String,
    shelterRepository: ShelterRepository,
    petRepository: PetRepository
) : ViewModel() {

    // Flujo 1: La información del Refugio (Nombre, descripción, etc.)
    val shelterInfo: StateFlow<ShelterEntity?> = shelterRepository.getShelterById(shelterId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Flujo 2: La lista de peluditos DISPONIBLES de este refugio (excluye a los ya adoptados)
    val shelterPets: StateFlow<List<PetEntity>> = petRepository.getAvailableShelterPets(shelterId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // --- FACTORY MANUAL ---
    // Le enseñamos a Android cómo construir este ViewModel pasándole los repositorios y el ID
    class Factory(
        private val shelterId: String,
        private val shelterRepo: ShelterRepository,
        private val petRepo: PetRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(RefugeDetailViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return RefugeDetailViewModel(shelterId, shelterRepo, petRepo) as T
            }
            throw IllegalArgumentException("ViewModel desconocido")
        }
    }
}