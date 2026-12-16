package com.dogapp.viewmodel

import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dogapp.repository.AuthRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AuthViewModel @Inject constructor(private val repository: AuthRepository) : ViewModel() {
    val email = MutableLiveData("")
    val password = MutableLiveData("")
    val busy = MutableLiveData(false)
    val authenticated = MutableStateFlow(false)
    val errorEvent = MutableStateFlow<AuthError?>(null)
    val errorMessage = MutableStateFlow<String?>(null)

    val canSubmit =
        MediatorLiveData(false).apply {
            addSource(email) { value = computeCanSubmit() }
            addSource(password) { value = computeCanSubmit() }
            addSource(busy) { value = computeCanSubmit() }
        }

    private fun computeCanSubmit(): Boolean =
        busy.value != true &&
            !email.value.isNullOrBlank() &&
            !password.value.isNullOrBlank()

    fun login() {
        if (busy.value == true) return
        val currentEmail = email.value.orEmpty().trim()
        val currentPassword = password.value.orEmpty()
        if (currentEmail.isBlank() || currentPassword.isBlank()) return
        busy.value = true
        viewModelScope.launch {
            try {
                repository.signIn(currentEmail, currentPassword)
                authenticated.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage.value = resolveErrorMessage(e, AuthError.LOGIN)
                errorEvent.value = AuthError.LOGIN
            } finally {
                busy.value = false
            }
        }
    }

    fun register() {
        if (busy.value == true) return
        val currentEmail = email.value.orEmpty().trim()
        val currentPassword = password.value.orEmpty()
        if (currentEmail.isBlank() || currentPassword.isBlank()) return
        busy.value = true
        viewModelScope.launch {
            try {
                repository.signUp(currentEmail, currentPassword)
                authenticated.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage.value = resolveErrorMessage(e, AuthError.REGISTER)
                errorEvent.value = AuthError.REGISTER
            } finally {
                busy.value = false
            }
        }
    }

    private fun resolveErrorMessage(error: Exception, type: AuthError): String? =
        when (error) {
            is IllegalArgumentException -> error.message
            is FirebaseAuthWeakPasswordException ->
                "La contraseña debe tener 6 dígitos numéricos."
            is FirebaseAuthUserCollisionException ->
                "Este correo ya está registrado. Toca Login para iniciar sesión."
            is FirebaseAuthInvalidUserException ->
                "No existe una cuenta registrada con este correo."
            is FirebaseAuthInvalidCredentialsException ->
                if (type == AuthError.REGISTER) "Ingresa un correo electrónico válido."
                else "Correo o contraseña incorrectos."
            is FirebaseNetworkException ->
                "Sin conexión a internet. Verifica tu red."
            is FirebaseAuthException ->
                when (error.errorCode) {
                    "ERROR_INVALID_EMAIL" -> "Ingresa un correo electrónico válido."
                    "ERROR_EMAIL_ALREADY_IN_USE" ->
                        "Este correo ya está registrado. Toca Login para iniciar sesión."
                    "ERROR_WEAK_PASSWORD" -> "La contraseña debe tener 6 dígitos numéricos."
                    "ERROR_USER_NOT_FOUND" -> "No existe una cuenta registrada con este correo."
                    "ERROR_WRONG_PASSWORD",
                    "ERROR_INVALID_CREDENTIAL" -> "Correo o contraseña incorrectos."
                    else -> null
                }
            is FirebaseFirestoreException ->
                "No se pudo guardar tu perfil en Firestore. Intenta de nuevo."
            else -> null
        }

    enum class AuthError {
        LOGIN,
        REGISTER,
    }
}
