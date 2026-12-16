package com.dogapp.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import com.dogapp.MainDispatcherRule
import com.dogapp.data.model.Cita
import com.dogapp.repository.Breed
import com.dogapp.repository.CitaRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class FormViewModelTest {
    @get:Rule val instantExecutorRule = InstantTaskExecutorRule()

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository: CitaRepository = mock()

    private val catalogo = listOf(Breed("akita", "Akita"), Breed("hound/afghan", "Hound afghan"))

    private val cita =
        Cita(
            id = "cita-1",
            uid = "user-1",
            turno = 4L,
            nombre = "Luna",
            raza = "akita",
            propietario = "Ana Torres",
            telefono = "3001234567",
            sintoma = "No come",
            imagenUrl = "https://images.dog.ceo/breeds/akita/1.jpg",
        )

    private suspend fun crearViewModel(estado: Map<String, Any?> = emptyMap()): FormViewModel {
        whenever(repository.breeds()).thenReturn(catalogo)
        return FormViewModel(repository, SavedStateHandle(estado))
    }

    private fun FormViewModel.completarFormulario() {
        nombre = "Luna"
        raza = "Akita"
        propietario = "Ana Torres"
        telefono = "3001234567"
        sintoma = "No come"
        updateCanSave()
    }

    @Test
    fun `carga el catalogo de razas al iniciar`() = runTest {
        val viewModel = crearViewModel()
        advanceUntilIdle()

        assertEquals(catalogo, viewModel.breeds.value)
        assertFalse(viewModel.loadingBreeds.value)
        assertNull(viewModel.error.value)
        verify(repository).breeds()
    }

    @Test
    fun `si falla el catalogo muestra error y apaga loading`() = runTest {
        whenever(repository.breeds()).thenAnswer { throw IOException("sin red") }
        val viewModel = FormViewModel(repository, SavedStateHandle())
        advanceUntilIdle()

        assertTrue(viewModel.breeds.value.isEmpty())
        assertEquals(
            "Sin conexión al catálogo. Comprueba internet y pulsa Reintentar.",
            viewModel.error.value,
        )
        assertFalse(viewModel.loadingBreeds.value)
    }

    @Test
    fun `initialize con id vacio marca ready sin consultar el repositorio`() = runTest {
        val viewModel = crearViewModel()
        advanceUntilIdle()

        viewModel.initialize("")

        assertTrue(viewModel.ready.value)
        assertFalse(viewModel.loadingRecord.value)
        verify(repository, never()).get(any())
    }

    @Test
    fun `initialize con id carga la cita y llena los campos`() = runTest {
        whenever(repository.get("cita-1")).thenReturn(cita)
        val viewModel = crearViewModel()
        advanceUntilIdle()

        viewModel.initialize("cita-1")
        advanceUntilIdle()

        assertEquals("Luna", viewModel.nombre)
        assertEquals("Akita", viewModel.raza)
        assertEquals("Ana Torres", viewModel.propietario)
        assertEquals("3001234567", viewModel.telefono)
        assertEquals("No come", viewModel.sintoma)
        assertTrue(viewModel.ready.value)
        assertFalse(viewModel.loadingRecord.value)
        verify(repository).get("cita-1")
    }

    @Test
    fun `initialize con id inexistente reporta error y no queda ready`() = runTest {
        whenever(repository.get("missing")).thenReturn(null)
        val viewModel = crearViewModel()
        advanceUntilIdle()

        viewModel.initialize("missing")
        advanceUntilIdle()

        assertEquals("La cita ya no existe.", viewModel.error.value)
        assertFalse(viewModel.ready.value)
        assertFalse(viewModel.loadingRecord.value)
    }

    @Test
    fun `initialize no vuelve a consultar si ya esta ready`() = runTest {
        val viewModel = crearViewModel()
        advanceUntilIdle()

        viewModel.initialize("")
        viewModel.initialize("cita-1")
        advanceUntilIdle()

        verify(repository, never()).get(any())
    }

    @Test
    fun `updateCanSave exige ready campos requeridos y no estar ocupado`() = runTest {
        val viewModel = crearViewModel()
        advanceUntilIdle()
        assertEquals(false, viewModel.canSave.value)

        viewModel.initialize("")
        assertEquals(false, viewModel.canSave.value)

        viewModel.nombre = "Luna"
        viewModel.raza = "Akita"
        viewModel.propietario = "Ana"
        viewModel.telefono = "300"
        viewModel.updateCanSave()
        assertEquals(true, viewModel.canSave.value)

        viewModel.busy.value = true
        viewModel.updateCanSave()
        assertEquals(false, viewModel.canSave.value)
    }

    @Test
    fun `save sin sintoma reporta error y no escribe`() = runTest {
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()
        viewModel.sintoma = ""

        viewModel.save("")
        advanceUntilIdle()

        assertEquals("Selecciona un síntoma", viewModel.error.value)
        verify(repository, never()).save(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `save con raza fuera del catalogo reporta error y no escribe`() = runTest {
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()
        viewModel.raza = "Doberman"

        viewModel.save("")
        advanceUntilIdle()

        assertEquals("Selecciona una raza válida del listado.", viewModel.error.value)
        verify(repository, never()).save(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `save valido llama al repositorio una sola vez y completa`() = runTest {
        whenever(repository.save(any(), any(), any(), any(), any(), any())).thenReturn("new-id")
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()

        viewModel.save("")
        advanceUntilIdle()

        verify(repository)
            .save(
                eq(""),
                eq("Luna"),
                eq(Breed("akita", "Akita")),
                eq("Ana Torres"),
                eq("3001234567"),
                eq("No come"),
            )
        assertTrue(viewModel.completed.value)
        assertFalse(viewModel.busy.value)
        assertNull(viewModel.error.value)
    }

    @Test
    fun `save en edicion conserva la raza original y llama una vez`() = runTest {
        whenever(repository.get("cita-1")).thenReturn(cita)
        whenever(repository.save(any(), any(), any(), any(), any(), any())).thenReturn("cita-1")
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("cita-1")
        advanceUntilIdle()

        viewModel.save("cita-1")
        advanceUntilIdle()

        verify(repository, times(1))
            .save(
                eq("cita-1"),
                eq("Luna"),
                eq(Breed("akita", "Akita")),
                eq("Ana Torres"),
                eq("3001234567"),
                eq("No come"),
            )
        assertTrue(viewModel.completed.value)
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun `save con error de red conserva el formulario y apaga busy`() = runTest {
        whenever(repository.save(any(), any(), any(), any(), any(), any()))
            .thenAnswer { throw IOException("sin red") }
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()

        viewModel.save("")
        advanceUntilIdle()

        assertEquals(
            "No se guardó la cita. Revisa internet e intenta de nuevo.",
            viewModel.error.value,
        )
        assertFalse(viewModel.completed.value)
        assertFalse(viewModel.busy.value)
        assertEquals("Luna", viewModel.nombre)
    }

    @Test
    fun `save ignora llamadas duplicadas mientras esta ocupado`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.stub {
            on { save(any(), any(), any(), any(), any(), any()) } doSuspendableAnswer {
                gate.await()
                "new-id"
            }
        }
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()

        viewModel.save("")
        runCurrent()
        assertEquals(true, viewModel.busy.value)

        viewModel.save("")
        gate.complete(Unit)
        advanceUntilIdle()

        verify(repository, times(1)).save(any(), any(), any(), any(), any(), any())
        assertTrue(viewModel.completed.value)
        assertFalse(viewModel.busy.value)
    }

    @Test
    fun `restaura el contenido desde SavedStateHandle`() = runTest {
        val viewModel =
            crearViewModel(
                mapOf(
                    "nombre" to "Luna",
                    "raza" to "akita",
                    "propietario" to "Ana",
                    "telefono" to "300",
                    "sintoma" to "No come",
                )
            )
        advanceUntilIdle()

        assertEquals("Luna", viewModel.nombre)
        assertEquals("akita", viewModel.raza)
        assertEquals("Ana", viewModel.propietario)
        assertEquals("300", viewModel.telefono)
        assertEquals("No come", viewModel.sintoma)
    }

    @Test
    fun `breedLabel convierte rutas en etiquetas legibles`() {
        assertEquals("Akita", FormViewModel.breedLabel("akita"))
        assertEquals("Hound afghan", FormViewModel.breedLabel("hound/afghan"))
    }

    @Test
    fun `save rechaza telefono invalido sin llamar al repositorio`() = runTest {
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()
        viewModel.telefono = "abc"
        viewModel.updateCanSave()

        assertEquals(false, viewModel.canSave.value)
        viewModel.save("")
        advanceUntilIdle()

        verify(repository, never()).save(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `save completado bloquea un segundo envio duplicado`() = runTest {
        whenever(repository.save(any(), any(), any(), any(), any(), any())).thenReturn("new-id")
        val viewModel = crearViewModel()
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()

        viewModel.save("")
        advanceUntilIdle()
        assertTrue(viewModel.completed.value)
        assertEquals(false, viewModel.canSave.value)

        viewModel.save("")
        advanceUntilIdle()

        verify(repository, times(1)).save(any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `loadBreeds tras fallo conserva los datos escritos en el formulario`() = runTest {
        whenever(repository.breeds())
            .thenThrow(IllegalStateException("offline"))
            .thenReturn(catalogo)
        val viewModel = FormViewModel(repository, SavedStateHandle())
        advanceUntilIdle()
        viewModel.initialize("")
        viewModel.completarFormulario()

        assertTrue(viewModel.breeds.value.isEmpty())
        viewModel.loadBreeds()
        advanceUntilIdle()

        assertEquals(catalogo, viewModel.breeds.value)
        assertEquals("Luna", viewModel.nombre)
        assertEquals("Akita", viewModel.raza)
        assertNull(viewModel.error.value)
    }
}
