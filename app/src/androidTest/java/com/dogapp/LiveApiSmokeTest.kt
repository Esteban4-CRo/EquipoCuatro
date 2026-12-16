package com.dogapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dogapp.data.remote.DogRemoteDataSource
import com.dogapp.di.NetworkModule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Optional external-service smoke check; deterministic tests do not depend on Dog CEO uptime. */
@RunWith(AndroidJUnit4::class)
class LiveApiSmokeTest {
    @Test
    fun catalogAndBreedPhotoOnAndroid() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveApi") == "true")
        val retrofit = NetworkModule.provideRetrofit(NetworkModule.provideOkHttpClient())
        val dogs = DogRemoteDataSource(NetworkModule.provideDogApi(retrofit))
        assertTrue("akita" in dogs.getBreeds().message)
        assertTrue(dogs.getRandomImage("akita").message.startsWith("https://"))
    }
}
