package com.dogapp.data.remote

interface AuthDataSource {
    suspend fun signIn(email: String, password: String)

    suspend fun signUp(email: String, password: String)
}
