package com.dogapp.di

import com.dogapp.data.remote.AuthDataSource
import com.dogapp.data.remote.CitaDataSource
import com.dogapp.data.remote.FirebaseAuthDataSource
import com.dogapp.data.remote.FirestoreCitaDataSource
import com.dogapp.repository.CitaRepository
import com.dogapp.repository.CitaRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindCitaRepository(impl: CitaRepositoryImpl): CitaRepository

    @Binds @Singleton abstract fun bindCitaDataSource(impl: FirestoreCitaDataSource): CitaDataSource

    @Binds @Singleton abstract fun bindAuthDataSource(impl: FirebaseAuthDataSource): AuthDataSource
}
