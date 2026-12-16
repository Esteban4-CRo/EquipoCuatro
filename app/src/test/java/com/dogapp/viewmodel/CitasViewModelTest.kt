package com.dogapp.viewmodel

import com.dogapp.MainDispatcherRule
import com.dogapp.data.model.Cita
import com.dogapp.repository.CitaRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CitasViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val sampleCitas =
        listOf(
            Cita(
                id = "cita-1",
                uid = "user-1",
                turno = 1L,
                nombre = "Luna",
                raza = "akita",
                propietario = "Ana Torres",
                telefono = "3001234567",
                sintoma = "No come",
                imagenUrl = "https://images.dog.ceo/breeds/akita/1.jpg",
            ),
            Cita(
                id = "cita-2",
                uid = "user-1",
                turno = 2L,
                nombre = "Max",
                raza = "beagle",
                propietario = "Luis Perez",
                telefono = "3119876543",
                sintoma = "Tiene pulgas",
                imagenUrl = "https://images.dog.ceo/breeds/beagle/2.jpg",
            ),
        )

    @Test
    fun `initial state starts loading with null citas and no error`() {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(emptyList()))

        val viewModel = CitasViewModel(repository)

        assertTrue(viewModel.loading.value)
        assertNull(viewModel.citas.value)
        assertNull(viewModel.error.value)
        assertFalse(viewModel.deleting.value)
        assertFalse(viewModel.deleted.value)
    }

    @Test
    fun `citas emits appointments from repository and turns off loading`() = runTest {
        val repository = mock<CitaRepository>()
        val source = MutableStateFlow(sampleCitas)
        whenever(repository.citas).thenReturn(source)

        val viewModel = CitasViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.citas.collect {}
        }

        advanceUntilIdle()

        assertEquals(sampleCitas, viewModel.citas.value)
        assertFalse(viewModel.loading.value)
        assertNull(viewModel.error.value)
        collectJob.cancel()
    }

    @Test
    fun `citas emits empty list and turns off loading`() = runTest {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(emptyList()))

        val viewModel = CitasViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.citas.collect {}
        }

        advanceUntilIdle()

        assertEquals(emptyList<Cita>(), viewModel.citas.value)
        assertFalse(viewModel.loading.value)
        assertNull(viewModel.error.value)
        collectJob.cancel()
    }

    @Test
    fun `citas read failure sets error message and stops loading`() = runTest {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(
            flow { throw IOException("Firestore unavailable") },
        )

        val viewModel = CitasViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.citas.collect {}
        }

        advanceUntilIdle()

        assertNull(viewModel.citas.value)
        assertFalse(viewModel.loading.value)
        assertEquals("No se pudo leer la agenda.", viewModel.error.value)
        collectJob.cancel()
    }

    @Test
    fun `retry clears error and reloads citas from repository`() = runTest {
        val repository = mock<CitaRepository>()
        var attempts = 0
        whenever(repository.citas).thenReturn(
            flow {
                attempts++
                if (attempts == 1) {
                    throw IOException("Temporary Firestore error")
                }
                emit(sampleCitas)
            },
        )

        val viewModel = CitasViewModel(repository)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.citas.collect {}
        }

        advanceUntilIdle()
        assertEquals("No se pudo leer la agenda.", viewModel.error.value)
        assertFalse(viewModel.loading.value)

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(2, attempts)
        assertEquals(sampleCitas, viewModel.citas.value)
        assertFalse(viewModel.loading.value)
        assertNull(viewModel.error.value)
        collectJob.cancel()
    }

    @Test
    fun `clearError resets error state to null`() {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(emptyList()))
        val viewModel = CitasViewModel(repository)
        viewModel.error.value = "Error de prueba"

        viewModel.clearError()

        assertNull(viewModel.error.value)
    }

    @Test
    fun `delete removes appointment and marks deleted true`() = runTest {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(sampleCitas))

        val viewModel = CitasViewModel(repository)
        viewModel.delete("cita-1")
        advanceUntilIdle()

        verify(repository, times(1)).delete("cita-1")
        assertTrue(viewModel.deleted.value)
        assertFalse(viewModel.deleting.value)
        assertNull(viewModel.error.value)
    }

    @Test
    fun `delete ignores blank id without calling repository`() = runTest {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(sampleCitas))

        val viewModel = CitasViewModel(repository)
        viewModel.delete("")
        viewModel.delete("   ")
        advanceUntilIdle()

        verify(repository, never()).delete(any())
        assertFalse(viewModel.deleted.value)
        assertFalse(viewModel.deleting.value)
        assertNull(viewModel.error.value)
    }

    @Test
    fun `delete prevents duplicate concurrent calls while deletion is in flight`() = runTest {
        val repository = mock<CitaRepository>()
        val gate = CompletableDeferred<Unit>()
        whenever(repository.citas).thenReturn(MutableStateFlow(sampleCitas))
        repository.stub {
            on { delete("cita-1") } doSuspendableAnswer { gate.await() }
        }

        val viewModel = CitasViewModel(repository)
        viewModel.delete("cita-1")
        runCurrent()
        assertTrue(viewModel.deleting.value)

        viewModel.delete("cita-1")
        gate.complete(Unit)
        advanceUntilIdle()

        verify(repository, times(1)).delete("cita-1")
        assertTrue(viewModel.deleted.value)
        assertFalse(viewModel.deleting.value)
    }

    @Test
    fun `delete failure sets error message and resets deleting state`() = runTest {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(sampleCitas))
        whenever(repository.delete("cita-1")).thenThrow(RuntimeException("Permission denied"))

        val viewModel = CitasViewModel(repository)
        viewModel.delete("cita-1")
        advanceUntilIdle()

        verify(repository, times(1)).delete("cita-1")
        assertFalse(viewModel.deleted.value)
        assertFalse(viewModel.deleting.value)
        assertEquals("No se pudo eliminar la cita. Intenta de nuevo.", viewModel.error.value)
    }

    @Test
    fun `detail follows the selected record until deletion`() = runTest {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(emptyList()))
        val cita = sampleCitas.first()
        whenever(repository.observe(cita.id)).thenReturn(flow { emit(cita); emit(null) })
        val model = CitasViewModel(repository)
        assertEquals(listOf(cita, null), model.cita(cita.id).toList())
        assertNull(model.error.value)
    }

    @Test
    fun `detail read failure is distinct from a deleted appointment`() = runTest {
        val repository = mock<CitaRepository>()
        whenever(repository.citas).thenReturn(MutableStateFlow(emptyList()))
        whenever(repository.observe("abc")).thenReturn(flow { throw IOException("offline") })
        val model = CitasViewModel(repository)
        assertTrue(model.cita("abc").toList().isEmpty())
        assertEquals("No se pudo cargar la cita.", model.error.value)
    }
}
