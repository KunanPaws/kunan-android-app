package com.cibertec.kunanpaws.ui.auth

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.cibertec.kunanpaws.R
import com.cibertec.kunanpaws.data.local.AppDatabase
import com.cibertec.kunanpaws.data.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashFragment : Fragment(R.layout.fragment_splash) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        lifecycleScope.launch {
            delay(2000)

            val currentUser = FirebaseAuth.getInstance().currentUser

            if (currentUser == null) {
                findNavController().navigate(R.id.action_splash_to_login)
            } else {
                // FIX: consultamos el rol para navegar al destino correcto
                val userRepository = UserRepository(
                    auth = FirebaseAuth.getInstance(),
                    firestore = FirebaseFirestore.getInstance(),
                    userDao = AppDatabase.getDatabase(requireContext()).userDao()
                )

                // Sincronizamos perfil local por si no existe en Room
                userRepository.syncUserProfile(currentUser.uid)

                val role = userRepository.getUserRole(currentUser.uid)

                if (role == "refugio") {
                    findNavController().navigate(R.id.action_splash_to_shelterDashboard)
                } else {
                    findNavController().navigate(R.id.action_splash_to_explorer)
                }
            }
        }
    }
}
