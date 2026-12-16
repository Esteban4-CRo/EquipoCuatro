package com.dogapp.viewmodel

import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dogapp.repository.AuthRepository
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
        val currentEmail = email.value.orEmpty()
        val currentPassword = password.value.orEmpty()
        if (currentEmail.isBlank() || currentPassword.isBlank()) return
        busy.value = true
        viewModelScope.launch {
            try {
                repository.signIn(currentEmail, currentPassword)
                authenticated.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorEvent.value = AuthError.LOGIN
            } finally {
                busy.value = false
            }
        }
    }

    fun register() {
        if (busy.value == true) return
        val currentEmail = email.value.orEmpty()
        val currentPassword = password.value.orEmpty()
        if (currentEmail.isBlank() || currentPassword.isBlank()) return
        busy.value = true
        viewModelScope.launch {
            try {
                repository.signUp(currentEmail, currentPassword)
                authenticated.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorEvent.value = AuthError.REGISTER
            } finally {
                busy.value = false
            }
        }
    }

    enum class AuthError {
        LOGIN,
        REGISTER,
    }
}
