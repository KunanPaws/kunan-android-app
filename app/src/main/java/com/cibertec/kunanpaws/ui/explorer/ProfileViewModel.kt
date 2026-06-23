package com.cibertec.kunanpaws.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.cibertec.kunanpaws.data.repository.DonationRepository
import com.cibertec.kunanpaws.data.repository.UserRepository

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val donationRepository: DonationRepository
) : ViewModel() {

    // Retorna el Flow del perfil de usuario desde Room
    fun getUser(uid: String) = userRepository.getUserProfile(uid)

    // Retorna el Flow del historial de donaciones del usuario desde Room
    fun getDonations(uid: String) = donationRepository.getUserDonations(uid)

    // Factory para instanciar manualmente
    class Factory(
        private val userRepo: UserRepository,
        private val donationRepo: DonationRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ProfileViewModel(userRepo, donationRepo) as T
            }
            throw IllegalArgumentException("ViewModel desconocido")
        }
    }
}