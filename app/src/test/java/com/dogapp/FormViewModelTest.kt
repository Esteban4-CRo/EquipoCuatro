package com.dogapp

import androidx.arch.core.executor.ArchTaskExecutor
import androidx.arch.core.executor.TaskExecutor
import androidx.lifecycle.SavedStateHandle
import com.dogapp.repository.Breed
import com.dogapp.repository.CitaRepository
import com.dogapp.viewmodel.FormViewModel

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.*

@OptIn(ExperimentalCoroutinesApi::class)
class FormViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val repository = mock<CitaRepository>()
    private val akita = Breed("akita", "Akita")

    @Before fun setup() {
        ArchTaskExecutor.getInstance().setDelegate(object : TaskExecutor() {
            override fun executeOnDiskIO(runnable: Runnable) = runnable.run()
            override fun postToMainThread(runnable: Runnable) = runnable.run()
            override fun isMainThread() = true
        })
    }

    @After fun cleanup() { ArchTaskExecutor.getInstance().setDelegate(null) }

    private fun form(saved: SavedStateHandle = SavedStateHandle()): FormViewModel {
        val model = FormViewModel(repository, saved)
        model.canSave.observeForever { }
        model.initialize("")
        return model
    }

    private fun fill(model: FormViewModel) {
        model.nombre = "Luna"
        model.raza = "Akita"
        model.propietario = "Ana Torres"
        model.telefono = "3001234567"
        model.sintoma = "No come"
    }

    @Test fun `four fields enable saving but missing symptom never writes`() = runTest {
        whenever(repository.breeds()).thenReturn(listOf(akita))
        val model = form()
        assertFalse(model.canSave.value!!)
        fill(model)
        model.sintoma = ""
        advanceUntilIdle()
        assertTrue(model.canSave.value!!)
        model.save("")
        assertEquals("Selecciona un síntoma", model.error.value)
        verify(repository, never()).save(any(), any(), any(), any(), any(), any())
    }

    @Test fun `invalid restored fields cannot be submitted`() = runTest {
        whenever(repository.breeds()).thenReturn(listOf(akita))
        val model = form()
        fill(model)
        model.telefono = "abc"
        advanceUntilIdle()
        assertFalse(model.canSave.value!!)
        model.save("")
        advanceUntilIdle()
        verify(repository, never()).save(any(), any(), any(), any(), any(), any())
    }

    @Test fun `successful submission cannot create another appointment`() = runTest {
        whenever(repository.breeds()).thenReturn(listOf(akita))
        whenever(repository.save(any(), any(), any(), any(), any(), any())).thenReturn("new-id")
        val model = form()
        fill(model)
        advanceUntilIdle()
        model.save("")
        advanceUntilIdle()
        assertTrue(model.completed.value)
        assertFalse(model.canSave.value!!)
        model.save("")
        advanceUntilIdle()
        verify(repository, times(1)).save("", "Luna", akita, "Ana Torres", "3001234567", "No come")
    }

    @Test fun `pending write blocks double tap and keeps its input snapshot`() = runTest {
        whenever(repository.breeds()).thenReturn(listOf(akita))
        val gate = CompletableDeferred<String>()
        repository.stub { on { save(any(), any(), any(), any(), any(), any()) } doSuspendableAnswer { gate.await() } }
        val model = form()
        fill(model)
        advanceUntilIdle()
        model.save("")
        model.nombre = "Cambio"
        model.save("")
        runCurrent()
        assertTrue(model.busy.value)
        assertFalse(model.canSave.value!!)
        assertFalse(model.completed.value)
        gate.complete("new-id")
        advanceUntilIdle()
        verify(repository, times(1)).save("", "Luna", akita, "Ana Torres", "3001234567", "No come")
    }

    @Test fun `write failure keeps fields and permits retry without navigating`() = runTest {
        whenever(repository.breeds()).thenReturn(listOf(akita))
        whenever(repository.save(any(), any(), any(), any(), any(), any()))
            .thenThrow(IllegalStateException("offline")).thenReturn("new-id")
        val model = form()
        fill(model)
        advanceUntilIdle()
        model.save("")
        advanceUntilIdle()
        assertFalse(model.completed.value)
        assertFalse(model.busy.value)
        assertTrue(model.canSave.value!!)
        assertEquals("Luna", model.nombre)
        assertEquals("No come", model.sintoma)
        assertNotNull(model.error.value)
        model.save("")
        advanceUntilIdle()
        assertTrue(model.completed.value)
        assertNull(model.error.value)
    }

    @Test fun `catalog retry preserves input and supports selected breed`() = runTest {
        whenever(repository.breeds()).thenThrow(IllegalStateException("offline")).thenReturn(listOf(akita))
        val model = form()
        fill(model)
        advanceUntilIdle()
        assertTrue(model.breeds.value.isEmpty())
        assertFalse(model.loadingBreeds.value)
        model.loadBreeds()
        advanceUntilIdle()
        assertEquals(listOf(akita), model.breeds.value)
        assertEquals("Akita", model.raza)
        assertEquals("Luna", model.nombre)
        assertNull(model.error.value)
    }

    @Test fun `unrecognized breed never reaches persistence`() = runTest {
        whenever(repository.breeds()).thenReturn(listOf(akita))
        val model = form()
        fill(model)
        model.raza = "Inventada"
        advanceUntilIdle()
        model.save("")
        advanceUntilIdle()
        assertEquals("Selecciona una raza válida del listado.", model.error.value)
        verify(repository, never()).save(any(), any(), any(), any(), any(), any())
    }
}
