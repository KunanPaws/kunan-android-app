package com.cibertec.kunanpaws.ui.explorer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cibertec.kunanpaws.data.local.entities.ShelterEntity
import com.cibertec.kunanpaws.data.repository.DonationRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class DonationState {
    object Idle : DonationState()
    object Uploading : DonationState()
    object Success : DonationState()
    data class Error(val message: String) : DonationState()
}

class DonationViewModel(
    private val repository: DonationRepository,
    private val shelterRepository: ShelterRepository
) : ViewModel() {

    private val _donationState = MutableStateFlow<DonationState>(DonationState.Idle)
    val donationState: StateFlow<DonationState> = _donationState

    // FIX: exponemos los datos del refugio para mostrar su número de celular en la donación
    private val _shelter = MutableStateFlow<ShelterEntity?>(null)
    val shelter: StateFlow<ShelterEntity?> = _shelter

    fun loadShelter(shelterId: String) {
        viewModelScope.launch {
            shelterRepository.getShelterById(shelterId).collect { _shelter.value = it }
        }
    }

    fun processDonation(userId: String, shelterId: String, amount: Double, method: String, voucherUri: Uri) {
        _donationState.value = DonationState.Uploading

        viewModelScope.launch {
            val result = repository.submitDonation(userId, shelterId, amount, method, voucherUri)
            if (result.isSuccess) {
                _donationState.value = DonationState.Success
            } else {
                _donationState.value = DonationState.Error(result.exceptionOrNull()?.message ?: "Error al subir voucher")
            }
        }
    }

    class Factory(
        private val repository: DonationRepository,
        private val shelterRepository: ShelterRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DonationViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return DonationViewModel(repository, shelterRepository) as T
            }
            throw IllegalArgumentException("ViewModel desconocido")
        }
    }
}