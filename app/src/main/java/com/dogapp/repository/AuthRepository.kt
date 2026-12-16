package com.dogapp.repository

import com.dogapp.data.remote.AuthDataSource
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository
@Inject
constructor(private val dataSource: AuthDataSource) {
    fun isSignedIn(): Boolean = !dataSource.currentUserUid.isNullOrBlank()

    suspend fun signIn(email: String, password: String) {
        val cleanEmail = email.trim()
        require(cleanEmail.length in 1..40) { "Email inválido." }
        require(password.matches(Regex("[0-9]{1,6}"))) { "Contraseña inválida." }
        dataSource.signIn(cleanEmail, password)
    }

    suspend fun signUp(email: String, password: String) {
        val cleanEmail = email.trim()
        require(cleanEmail.length in 3..40 && EMAIL_REGEX.matches(cleanEmail)) {
            "Ingresa un correo electrónico válido."
        }
        require(password.matches(Regex("[0-9]{6}"))) {
            "La contraseña debe tener 6 dígitos numéricos."
        }
        dataSource.signUp(cleanEmail, password)
    }

    fun signOut() = dataSource.signOut()

    companion object {
        private val EMAIL_REGEX = Regex("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")
    }
}
