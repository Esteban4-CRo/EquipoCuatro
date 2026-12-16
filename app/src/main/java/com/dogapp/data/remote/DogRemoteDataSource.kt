package com.dogapp.data.remote

import javax.inject.Inject

class DogRemoteDataSource @Inject constructor(private val api: DogApi) {
    suspend fun getBreeds(): BreedsResponse = api.breeds()

    suspend fun getRandomImage(breed: String): ImageResponse = api.image(breed)
}
