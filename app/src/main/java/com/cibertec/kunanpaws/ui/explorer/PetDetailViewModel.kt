package com.cibertec.kunanpaws.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cibertec.kunanpaws.data.local.entities.PetEntity
import com.cibertec.kunanpaws.data.repository.PetRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PetDetailViewModel(
    private val petId: String,
    private val petRepository: PetRepository,
    private val shelterRepository: ShelterRepository
) : ViewModel() {

    val petInfo: StateFlow<PetEntity?> = petRepository.getPetById(petId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Resuelve el nombre del refugio a partir del shelterId del pet
    val shelterName: StateFlow<String> = petInfo
        .flatMapLatest { pet ->
            val shelterId = pet?.shelterId ?: ""
            if (shelterId.isBlank()) flowOf("")
            else shelterRepository.getShelterById(shelterId).map { it?.name ?: "" }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    fun adoptPet(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = petRepository.adoptPet(petId)
            onResult(result.isSuccess)
        }
    }

    class Factory(
        private val petId: String,
        private val petRepository: PetRepository,
        private val shelterRepository: ShelterRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PetDetailViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return PetDetailViewModel(petId, petRepository, shelterRepository) as T
            }
            throw IllegalArgumentException("ViewModel desconocido")
        }
    }
}