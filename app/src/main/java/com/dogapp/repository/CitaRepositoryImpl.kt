package com.dogapp.repository

import com.dogapp.data.model.Cita
import com.dogapp.data.remote.CitaDataSource
import com.dogapp.data.remote.DogRemoteDataSource
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CitaRepositoryImpl
@Inject
constructor(
    private val dataSource: CitaDataSource,
    private val dogs: DogRemoteDataSource,
) : CitaRepository {
    override val citas = dataSource.observeAll()

    override fun observe(id: String) = dataSource.observe(id)

    override suspend fun get(id: String) = dataSource.get(id)

    override suspend fun breeds(): List<Breed> {
        val response = dogs.getBreeds()
        check(response.status == "success") { "No se pudo obtener el catálogo de razas." }
        return response.message
            .flatMap { (parent, children) ->
                listOf(Breed(parent, parent.replaceFirstChar { it.titlecase(Locale.ROOT) })) +
                    children.map { child ->
                        Breed(
                            "$parent/$child",
                            "$parent $child".replaceFirstChar { it.titlecase(Locale.ROOT) },
                        )
                    }
            }
            .sortedBy { it.label }
    }

    // Fetch before writing: failed network requests never leave a partial appointment.
    override suspend fun save(
        id: String,
        nombre: String,
        breed: Breed,
        propietario: String,
        telefono: String,
        sintoma: String,
    ): String {
        require(CitaValidation.valid(nombre, propietario, telefono)) {
            "Revisa los datos del paciente."
        }
        require(sintoma in CitaValidation.symptoms) { "Selecciona un síntoma" }
        require(breed.path.matches(Regex("[a-z]+(/[a-z]+)?"))) {
            "Selecciona una raza del listado."
        }
        val previous =
            if (id.isNotBlank()) requireNotNull(dataSource.get(id)) { "La cita ya no existe." }
            else null
        val photo =
            if (previous?.raza == breed.path) previous.imagenUrl
            else {
                val response = dogs.getRandomImage(breed.path)
                check(response.status == "success" && response.message.startsWith("https://")) {
                    "No se pudo obtener la foto. Intenta de nuevo."
                }
                response.message
            }
        val cita =
            Cita(
                id = id,
                uid = previous?.uid.orEmpty(),
                turno = previous?.turno ?: 0L,
                nombre = nombre.trim(),
                raza = breed.path,
                propietario = propietario.trim(),
                telefono = telefono,
                sintoma = sintoma,
                imagenUrl = photo,
            )
        return if (id.isBlank()) dataSource.insert(cita)
        else {
            dataSource.update(cita)
            id
        }
    }

    override suspend fun delete(id: String) {
        dataSource.delete(id)
    }
}
