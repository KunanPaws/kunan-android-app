package com.cibertec.kunanpaws.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cibertec.kunanpaws.data.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// CORRECCIÓN: Success ahora transporta el rol del usuario
sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Success(val role: String) : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModel(
    private val userRepository: UserRepository,
    private val firebaseAuth: FirebaseAuth
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    // Helper interno para obtener el rol desde Firestore
    private suspend fun fetchUserRole(): String {
        val uid = firebaseAuth.currentUser?.uid ?: return "usuario"
        return userRepository.getUserRole(uid) // Asegúrate de tener este método en tu repo
    }

    // Determina si el rol real de la cuenta coincide con el rol elegido en el toggle de Login
    private fun roleMatches(expectedRole: String, actualRole: String): Boolean {
        return if (expectedRole == "refugio") {
            actualRole.equals("refugio", ignoreCase = true)
        } else {
            actualRole.equals("persona", ignoreCase = true) || actualRole.equals("usuario", ignoreCase = true)
        }
    }

    private fun roleLabel(role: String): String =
        if (role.equals("refugio", ignoreCase = true)) "Refugio" else "Persona"

    fun login(email: String, pass: String, expectedRole: String) {
        _authState.value = AuthState.Loading
        viewModelScope.launch {
            val result = userRepository.loginUser(email, pass)
            if (result.isSuccess) {
                val role = fetchUserRole()
                if (roleMatches(expectedRole, role)) {
                    _authState.value = AuthState.Success(role)
                } else {
                    firebaseAuth.signOut()
                    _authState.value = AuthState.Error(
                        "Esta cuenta es de tipo ${roleLabel(role)}. Selecciona la opción correcta para ingresar."
                    )
                }
            } else {
                _authState.value = AuthState.Error(result.exceptionOrNull()?.message ?: "Error de autenticación")
            }
        }
    }

    fun signInWithGoogle(idToken: String, expectedRole: String) {
        _authState.value = AuthState.Loading
        viewModelScope.launch {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = firebaseAuth.signInWithCredential(credential).await()
                val firebaseUser = authResult.user

                if (firebaseUser != null) {
                    // Si es la primera vez que esta cuenta entra, crea su perfil con el
                    // nombre/correo reales de Google. Si ya existía, lo sincroniza.
                    userRepository.ensureUserProfile(
                        uid = firebaseUser.uid,
                        defaultName = firebaseUser.displayName ?: "Usuario",
                        email = firebaseUser.email ?: "",
                        defaultRole = expectedRole
                    )

                    val role = fetchUserRole()
                    if (roleMatches(expectedRole, role)) {
                        _authState.value = AuthState.Success(role)
                    } else {
                        firebaseAuth.signOut()
                        _authState.value = AuthState.Error(
                            "Esta cuenta es de tipo ${roleLabel(role)}. Selecciona la opción correcta para ingresar."
                        )
                    }
                } else {
                    _authState.value = AuthState.Error("No se pudo obtener el usuario")
                }
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.message ?: "Error desconocido con Google")
            }
        }
    }

    // FIX: el StateFlow retiene su último valor (Success/Error). Si no lo "consumimos",
    // cada vez que el Fragment vuelve a STARTED (repeatOnLifecycle) se re-emite Success
    // y navigate() se dispara otra vez, duplicando el fragmento de destino (ej. FAB x2
    // en ShelterDashboard). Lo reseteamos a Idle apenas el Fragment actúa sobre el estado.
    fun consumeAuthState() {
        _authState.value = AuthState.Idle
    }

    fun register(email: String, pass: String, name: String, phone: String, role: String) {
        _authState.value = AuthState.Loading
        viewModelScope.launch {
            val result = userRepository.registerUser(email, pass, name, phone, role)
            if (result.isSuccess) {
                // Tras registrar, asumimos el rol con el que se registró
                _authState.value = AuthState.Success(role)
            } else {
                _authState.value = AuthState.Error(result.exceptionOrNull()?.message ?: "Error en el registro")
            }
        }
    }

    class Factory(
        private val userRepository: UserRepository,
        private val firebaseAuth: FirebaseAuth
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return AuthViewModel(userRepository, firebaseAuth) as T
            }
            throw IllegalArgumentException("Clase ViewModel desconocida")
        }
    }
}