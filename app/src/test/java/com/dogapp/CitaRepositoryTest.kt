package com.dogapp

import com.dogapp.data.model.Cita
import com.dogapp.data.remote.*
import com.dogapp.repository.*
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class MemoryCitaDataSource : CitaDataSource {
    val rows = MutableStateFlow<List<Cita>>(emptyList())
    private var nextDoc = 1
    private var nextTurn = 1L

    override fun observeAll() = rows

    override fun observe(id: String) = rows.map { list -> list.find { it.id == id } }

    override suspend fun get(id: String) = rows.value.find { it.id == id }

    override suspend fun insert(cita: Cita): String {
        val id = "doc-${nextDoc++}"
        val turn = nextTurn++
        rows.value += cita.copy(id = id, uid = "user-1", turno = turn)
        return id
    }

    override suspend fun update(cita: Cita) {
        if (get(cita.id) == null) throw IllegalArgumentException("La cita ya no existe.")
        rows.value = rows.value.map { if (it.id == cita.id) cita else it }
    }

    override suspend fun delete(id: String) {
        if (get(id) == null) throw IllegalArgumentException("La cita ya no existe.")
        rows.value = rows.value.filterNot { it.id == id }
    }
}

class FakeDogApi : DogApi {
    var calls = 0
    var offline = false

    override suspend fun breeds() =
        BreedsResponse(mapOf("hound" to listOf("afghan"), "akita" to emptyList()), "success")

    override suspend fun image(breed: String): ImageResponse {
        calls++
        if (offline) throw IOException("offline")
        return ImageResponse("https://images.dog.ceo/$breed/test.jpg", "success")
    }
}

class CitaRepositoryTest {
    private val dataSource = MemoryCitaDataSource()
    private val api = FakeDogApi()
    private val repository = CitaRepositoryImpl(dataSource, DogRemoteDataSource(api))

    private suspend fun save(id: String = "", breed: String = "akita", symptom: String = "No come") =
        repository.save(id, "  Luna  ", Breed(breed, breed), " Ana ", "3001234567", symptom)

    @Test
    fun `create stores all fields with generated turn`() = runTest {
        val id = save()
        val saved = dataSource.get(id)!!
        assertEquals(1L, saved.turno)
        assertEquals("Luna", saved.nombre)
        assertEquals("Ana", saved.propietario)
        assertEquals("3001234567", saved.telefono)
        assertEquals("No come", saved.sintoma)
        assertEquals("https://images.dog.ceo/akita/test.jpg", saved.imagenUrl)
    }

    @Test
    fun `same breed edit keeps turn photo and symptom offline`() = runTest {
        val id = save()
        val original = dataSource.get(id)!!
        api.offline = true
        repository.save(id, "Sol", Breed("akita", "Akita"), "Luis", "123", "No come")
        val updated = dataSource.get(id)!!
        assertEquals(original.turno, updated.turno)
        assertEquals("Sol", updated.nombre)
        assertEquals(original.imagenUrl, updated.imagenUrl)
        assertEquals(1, api.calls)
    }

    @Test
    fun `breed change replaces image but keeps turn`() = runTest {
        val id = save()
        val originalTurn = dataSource.get(id)!!.turno
        save(id, "hound/afghan")
        val updated = dataSource.get(id)!!
        assertEquals(originalTurn, updated.turno)
        assertEquals("hound/afghan", updated.raza)
        assertEquals("https://images.dog.ceo/hound/afghan/test.jpg", updated.imagenUrl)
        assertEquals(2, api.calls)
        assertEquals(1, dataSource.rows.value.size)
    }

    @Test
    fun `failed photo does not create partial appointment`() = runTest {
        api.offline = true
        try {
            save()
            fail("Expected network failure")
        } catch (_: IOException) {}
        assertTrue(dataSource.rows.value.isEmpty())
    }

    @Test
    fun `failed edit leaves original intact`() = runTest {
        val id = save()
        val before = dataSource.get(id)
        api.offline = true
        try {
            save(id, "beagle")
            fail("Expected network failure")
        } catch (_: IOException) {}
        assertEquals(before, dataSource.get(id))
    }

    @Test
    fun `missing symptom cannot write or fetch photo`() = runTest {
        try {
            save(symptom = "")
            fail("Expected validation failure")
        } catch (_: IllegalArgumentException) {}
        assertEquals(0, api.calls)
        assertTrue(dataSource.rows.value.isEmpty())
    }

    @Test
    fun `deleting removes only selected record and turns are not reused`() = runTest {
        val first = save()
        val second = save()
        val secondTurn = dataSource.get(second)!!.turno
        repository.delete(first)
        val third = save()
        assertNull(dataSource.get(first))
        assertNotNull(dataSource.get(second))
        assertTrue(dataSource.get(third)!!.turno > secondTurn)
    }

    @Test
    fun `missing appointment cannot be recreated by editing`() = runTest {
        try {
            save("missing-id")
            fail("Expected missing appointment")
        } catch (_: IllegalArgumentException) {}
        assertTrue(dataSource.rows.value.isEmpty())
    }

    @Test
    fun `breeds include valid subbreed path sorted by label`() = runTest {
        assertEquals(listOf("akita", "hound", "hound/afghan"), repository.breeds().map { it.path })
    }

    @Test
    fun `required fields reject whitespace`() {
        assertFalse(CitaValidation.required(" ", "Akita", "Ana", "123"))
        assertTrue(CitaValidation.required("Luna", "Akita", "Ana", "123"))
    }

    @Test
    fun `length and numeric constraints are enforced in repository layer`() {
        assertFalse(CitaValidation.valid("a".repeat(16), "Ana", "123"))
        assertFalse(CitaValidation.valid("Luna", "a".repeat(31), "123"))
        assertFalse(CitaValidation.valid("Luna", "Ana", "12345678901"))
        assertFalse(CitaValidation.valid("Luna", "Ana", "+57abc"))
        assertTrue(CitaValidation.valid("a".repeat(15), "a".repeat(30), "1234567890"))
    }
}
