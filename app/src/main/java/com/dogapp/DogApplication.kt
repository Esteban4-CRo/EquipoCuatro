package com.dogapp

import android.app.Application
import com.dogapp.repository.CitaRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DogApplication : Application() {
    // Expuesto para la prueba instrumentada opcional LiveApiSmokeTest.
    @Inject lateinit var repository: CitaRepository
}
