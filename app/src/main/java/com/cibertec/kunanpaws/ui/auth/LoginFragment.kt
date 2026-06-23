package com.cibertec.kunanpaws.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.cibertec.kunanpaws.R
import com.cibertec.kunanpaws.data.local.AppDatabase
import com.cibertec.kunanpaws.data.repository.UserRepository
import com.cibertec.kunanpaws.databinding.FragmentLoginBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private val authViewModel: AuthViewModel by viewModels {
        val db = AppDatabase.getDatabase(requireContext())
        AuthViewModel.Factory(
            userRepository = UserRepository(
                auth = FirebaseAuth.getInstance(),
                firestore = FirebaseFirestore.getInstance(),
                userDao = db.userDao(),
                shelterDao = db.shelterDao()
            ),
            firebaseAuth = FirebaseAuth.getInstance()
        )
    }

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            account.idToken?.let { token -> authViewModel.signInWithGoogle(token, getSelectedRole()) }
        } catch (e: ApiException) {
            Toast.makeText(requireContext(), "Error de Google: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPassword.text.toString().trim()
            if (email.isNotEmpty() && pass.isNotEmpty()) authViewModel.login(email, pass, getSelectedRole())
            else Toast.makeText(requireContext(), "Llena todos los campos", Toast.LENGTH_SHORT).show()
        }
        binding.tvGoToRegister.setOnClickListener {
            findNavController().navigate(R.id.action_login_to_register)
        }
        binding.btnGoogle.setOnClickListener { startGoogleSignIn() }
    }

    // Devuelve "refugio" o "persona" según el botón seleccionado en el toggle
    private fun getSelectedRole(): String {
        return if (binding.toggleRole.checkedButtonId == R.id.btnRoleRefugio) "refugio" else "persona"
    }

    private fun startGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInLauncher.launch(GoogleSignIn.getClient(requireActivity(), gso).signInIntent)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                authViewModel.authState.collect { state ->
                    when (state) {
                        is AuthState.Loading -> {
                            binding.btnLogin.isEnabled = false
                        }
                        is AuthState.Success -> {
                            binding.btnLogin.isEnabled = true
                            // FIX: "persona" y "usuario" ambos van al explorador
                            when (state.role) {
                                "refugio" -> findNavController().navigate(R.id.action_login_to_shelterDashboard)
                                "persona", "usuario" -> findNavController().navigate(R.id.action_login_to_explorer)
                                else -> {
                                    // rol desconocido: lo tratamos como persona por seguridad
                                    findNavController().navigate(R.id.action_login_to_explorer)
                                }
                            }
                            // FIX: consumimos el estado para que no se vuelva a navegar
                            // si el StateFlow se re-emite (causaba fragmentos duplicados).
                            authViewModel.consumeAuthState()
                        }
                        is AuthState.Error -> {
                            binding.btnLogin.isEnabled = true
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                        else -> { }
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
