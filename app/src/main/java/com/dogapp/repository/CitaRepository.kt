package com.dogapp.repository

import com.dogapp.data.model.Cita
import kotlinx.coroutines.flow.Flow

interface CitaRepository {
    val citas: Flow<List<Cita>>

    fun observe(id: String): Flow<Cita?>

    suspend fun get(id: String): Cita?

    suspend fun breeds(): List<Breed>

    suspend fun save(
        id: String,
        nombre: String,
        breed: Breed,
        propietario: String,
        telefono: String,
        sintoma: String,
    ): String

    suspend fun delete(id: String)
}

data class Breed(val path: String, val label: String) {
    override fun toString() = label
}

object CitaValidation {
    val symptoms =
        listOf(
            "Solo duerme",
            "No come",
            "Fractura extremidad",
            "Tiene pulgas",
            "Tiene garrapatas",
            "Bota demasiado pelo",
        )

    fun required(nombre: String, raza: String, propietario: String, telefono: String) =
        listOf(nombre, raza, propietario, telefono).all { it.isNotBlank() }

    fun valid(nombre: String, propietario: String, telefono: String) =
        nombre.trim().length in 1..15 &&
            propietario.trim().length in 1..30 &&
            telefono.matches(Regex("[0-9]{1,10}"))
}
