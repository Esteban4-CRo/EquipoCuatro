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
        require(email.trim().length in 1..40) { "Email inválido." }
        require(password.matches(Regex("[0-9]{1,6}"))) { "Contraseña inválida." }
        dataSource.signIn(email, password)
    }

    suspend fun signUp(email: String, password: String) {
        require(email.trim().length in 1..40) { "Email inválido." }
        require(password.matches(Regex("[0-9]{1,6}"))) { "Contraseña inválida." }
        dataSource.signUp(email, password)
    }

    fun signOut() = dataSource.signOut()
}
