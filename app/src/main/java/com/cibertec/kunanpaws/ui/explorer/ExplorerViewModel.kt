package com.cibertec.kunanpaws.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cibertec.kunanpaws.data.local.entities.ShelterEntity
import com.cibertec.kunanpaws.data.repository.PetRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// FIX: envuelve al refugio junto con una foto de portada elegida al azar
// entre sus mascotas disponibles (la entidad de Room no guarda foto de portada propia)
data class ShelterListItem(
    val shelter: ShelterEntity,
    val coverPhotoUrl: String?
)

class ExplorerViewModel(
    private val repository: ShelterRepository,
    private val petRepository: PetRepository
) : ViewModel() {

    // FIX: combinamos los refugios con el conteo real de mascotas DISPONIBLES en Room
    // (excluye a las ya adoptadas), así "totalAnimals" refleja solo lo que el usuario puede adoptar.
    // También elegimos una foto "al azar" de las mascotas disponibles de cada refugio como portada.
    val shelters: StateFlow<List<ShelterListItem>> = combine(
        repository.getAllShelters(),
        petRepository.getAvailablePets()
    ) { shelters, pets ->
        val petsByShelter = pets.groupBy { it.shelterId }
        shelters.map { shelter ->
            val shelterPets = petsByShelter[shelter.shelterId].orEmpty()
            ShelterListItem(
                shelter = shelter.copy(totalAnimals = shelterPets.size),
                coverPhotoUrl = pickRandomCoverPhoto(shelter.shelterId, shelterPets)
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        // Apenas la pantalla carga, lanzamos la sincronización silenciosa con la nube
        viewModelScope.launch {
            repository.syncShelters()
            petRepository.syncAvailablePets()
        }
    }

    // Factory Manual
    class Factory(
        private val repository: ShelterRepository,
        private val petRepository: PetRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ExplorerViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ExplorerViewModel(repository, petRepository) as T
            }
            throw IllegalArgumentException("ViewModel desconocido")
        }
    }
}