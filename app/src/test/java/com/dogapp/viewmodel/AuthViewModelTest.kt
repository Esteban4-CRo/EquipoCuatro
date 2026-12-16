package com.dogapp.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.Observer
import com.dogapp.MainDispatcherRule
import com.dogapp.repository.AuthRepository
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
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    @get:Rule val instantExecutorRule = InstantTaskExecutorRule()

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository: AuthRepository = mock()

    private fun crearViewModel() = AuthViewModel(repository)

    private fun AuthViewModel.credenciales(
        email: String = "vet@dogapp.com",
        password: String = "123456",
    ) {
        this.email.value = email
        this.password.value = password
    }

    @Test
    fun `login exitoso autentica y apaga busy`() = runTest {
        whenever(repository.signIn(any(), any())).thenReturn(Unit)
        val viewModel = crearViewModel()
        viewModel.credenciales()

        viewModel.login()
        assertEquals(true, viewModel.busy.value)
        advanceUntilIdle()

        verify(repository).signIn("vet@dogapp.com", "123456")
        assertTrue(viewModel.authenticated.value)
        assertEquals(false, viewModel.busy.value)
        assertNull(viewModel.errorEvent.value)
    }

    @Test
    fun `login fallido emite error de login y no autentica`() = runTest {
        whenever(repository.signIn(any(), any())).thenThrow(RuntimeException("credenciales"))
        val viewModel = crearViewModel()
        viewModel.credenciales()

        viewModel.login()
        advanceUntilIdle()

        assertEquals(AuthViewModel.AuthError.LOGIN, viewModel.errorEvent.value)
        assertNull(viewModel.errorMessage.value)
        assertFalse(viewModel.authenticated.value)
        assertEquals(false, viewModel.busy.value)
    }

    @Test
    fun `login con campos vacios no llama al repositorio`() = runTest {
        val viewModel = crearViewModel()
        viewModel.credenciales(email = "", password = "123456")

        viewModel.login()
        advanceUntilIdle()

        verify(repository, never()).signIn(any(), any())
        assertEquals(false, viewModel.busy.value)
        assertFalse(viewModel.authenticated.value)
    }

    @Test
    fun `login ignora llamadas duplicadas mientras esta ocupado`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.stub { on { signIn(any(), any()) } doSuspendableAnswer { gate.await() } }
        val viewModel = crearViewModel()
        viewModel.credenciales()

        viewModel.login()
        runCurrent()
        assertEquals(true, viewModel.busy.value)

        viewModel.login()
        gate.complete(Unit)
        advanceUntilIdle()

        verify(repository, times(1)).signIn(any(), any())
        assertTrue(viewModel.authenticated.value)
        assertEquals(false, viewModel.busy.value)
    }

    @Test
    fun `register exitoso autentica y apaga busy`() = runTest {
        whenever(repository.signUp(any(), any())).thenReturn(Unit)
        val viewModel = crearViewModel()
        viewModel.credenciales()

        viewModel.register()
        assertEquals(true, viewModel.busy.value)
        advanceUntilIdle()

        verify(repository).signUp("vet@dogapp.com", "123456")
        assertTrue(viewModel.authenticated.value)
        assertEquals(false, viewModel.busy.value)
        assertNull(viewModel.errorEvent.value)
    }

    @Test
    fun `register fallido por cuenta existente emite mensaje por defecto`() = runTest {
        whenever(repository.signUp(any(), any())).thenThrow(RuntimeException("registro"))
        val viewModel = crearViewModel()
        viewModel.credenciales()

        viewModel.register()
        advanceUntilIdle()

        assertEquals(AuthViewModel.AuthError.REGISTER, viewModel.errorEvent.value)
        assertNull(viewModel.errorMessage.value)
        assertFalse(viewModel.authenticated.value)
        assertEquals(false, viewModel.busy.value)
    }

    @Test
    fun `register con validacion local conserva el mensaje descriptivo`() = runTest {
        whenever(repository.signUp(any(), any())).thenThrow(IllegalArgumentException("La contraseña debe tener 6 dígitos numéricos."))
        val viewModel = crearViewModel()
        viewModel.credenciales()

        viewModel.register()
        advanceUntilIdle()

        assertEquals(AuthViewModel.AuthError.REGISTER, viewModel.errorEvent.value)
        assertEquals("La contraseña debe tener 6 dígitos numéricos.", viewModel.errorMessage.value)
        assertFalse(viewModel.authenticated.value)
        assertEquals(false, viewModel.busy.value)
    }

    @Test
    fun `register con campos vacios no llama al repositorio`() = runTest {
        val viewModel = crearViewModel()
        viewModel.credenciales(email = "vet@dogapp.com", password = "")

        viewModel.register()
        advanceUntilIdle()

        verify(repository, never()).signUp(any(), any())
        assertEquals(false, viewModel.busy.value)
        assertFalse(viewModel.authenticated.value)
    }

    @Test
    fun `canSubmit solo se habilita con email password y sin operacion en curso`() {
        val viewModel = crearViewModel()
        val observer = Observer<Boolean> {}
        viewModel.canSubmit.observeForever(observer)
        try {
            assertEquals(false, viewModel.canSubmit.value)

            viewModel.email.value = "vet@dogapp.com"
            assertEquals(false, viewModel.canSubmit.value)

            viewModel.password.value = "123456"
            assertEquals(true, viewModel.canSubmit.value)

            viewModel.busy.value = true
            assertEquals(false, viewModel.canSubmit.value)
        } finally {
            viewModel.canSubmit.removeObserver(observer)
        }
    }
}
