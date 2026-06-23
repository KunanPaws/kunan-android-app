package com.cibertec.kunanpaws.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.cibertec.kunanpaws.R
import com.cibertec.kunanpaws.data.local.AppDatabase
import com.cibertec.kunanpaws.data.repository.UserRepository
import com.cibertec.kunanpaws.databinding.FragmentRegisterBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    private val authViewModel: AuthViewModel by viewModels {
        val db = AppDatabase.getDatabase(requireContext())
        AuthViewModel.Factory(
            userRepository = UserRepository(
                auth = FirebaseAuth.getInstance(),
                firestore = FirebaseFirestore.getInstance(),
                userDao = db.userDao(),
                shelterDao = db.shelterDao()  // necesario para crear el doc en "shelters"
            ),
            firebaseAuth = FirebaseAuth.getInstance()
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        binding.tvGoToLogin.setOnClickListener { findNavController().navigateUp() }

        binding.btnRegisterSubmit.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmailRegister.text.toString().trim()
            val phone = binding.etPhoneRegister.text.toString().trim()
            val pass = binding.etPasswordRegister.text.toString().trim()
            val confirmPass = binding.etConfirmPassword.text.toString().trim()

            val selectedRole = if (binding.toggleRoleRegister.checkedButtonId == R.id.btnRoleRefugioRegister)
                "refugio" else "persona"

            if (name.isEmpty() || email.isEmpty() || phone.isEmpty() || pass.isEmpty()) {
                Toast.makeText(requireContext(), "Llena todos los campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (pass != confirmPass) {
                Toast.makeText(requireContext(), "Las contraseñas no coinciden", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (pass.length < 6) {
                Toast.makeText(requireContext(), "Contraseña mínimo 6 caracteres", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            authViewModel.register(email, pass, name, phone, selectedRole)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                authViewModel.authState.collect { state ->
                    when (state) {
                        is AuthState.Idle -> { }
                        is AuthState.Loading -> {
                            binding.btnRegisterSubmit.isEnabled = false
                            binding.btnRegisterSubmit.text = "Creando cuenta..."
                        }
                        is AuthState.Success -> {
                            binding.btnRegisterSubmit.isEnabled = true
                            binding.btnRegisterSubmit.text = "Registrarse"
                            if (state.role == "refugio") {
                                findNavController().navigate(R.id.action_register_to_shelterDashboard)
                            } else {
                                findNavController().navigate(R.id.action_register_to_explorer)
                            }
                            // FIX: consumimos el estado para que no se vuelva a navegar
                            // si el StateFlow se re-emite (causaba fragmentos duplicados).
                            authViewModel.consumeAuthState()
                        }
                        is AuthState.Error -> {
                            binding.btnRegisterSubmit.isEnabled = true
                            binding.btnRegisterSubmit.text = "Registrarse"
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
