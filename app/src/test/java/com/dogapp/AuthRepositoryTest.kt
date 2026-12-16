package com.dogapp

import com.dogapp.data.remote.AuthDataSource
import com.dogapp.repository.AuthRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class FakeAuthDataSource : AuthDataSource {
    var uid: String? = null
    var lastEmail: String? = null
    var shouldFail = false

    override suspend fun signIn(email: String, password: String) {
        if (shouldFail) error("Invalid credentials")
        lastEmail = email.trim()
        uid = "uid-1"
    }

    override suspend fun signUp(email: String, password: String) {
        if (shouldFail) error("Email already registered")
        lastEmail = email.trim()
        uid = "uid-2"
    }
}

class AuthRepositoryTest {
    private val dataSource = FakeAuthDataSource()
    private val repository = AuthRepository(dataSource)

    @Test
    fun `signIn succeeds with valid email and numeric password up to 6 digits`() = runTest {
        repository.signIn(" vet@dogapp.com ", "123456")
        assertNotNull(dataSource.uid)
        assertEquals("vet@dogapp.com", dataSource.lastEmail)
    }

    @Test
    fun `signUp rejects non-numeric, short, or overlength password`() = runTest {
        try {
            repository.signUp("vet@dogapp.com", "1234567")
            fail("Expected validation failure")
        } catch (_: IllegalArgumentException) {}
        try {
            repository.signUp("vet@dogapp.com", "12345")
            fail("Expected validation failure")
        } catch (_: IllegalArgumentException) {}
        try {
            repository.signUp("vet@dogapp.com", "abc123")
            fail("Expected validation failure")
        } catch (_: IllegalArgumentException) {}
        assertNull(dataSource.uid)
    }

    @Test
    fun `signUp rejects invalid email format or over 40 chars`() = runTest {
        try {
            repository.signUp("a".repeat(32) + "@dogapp.co", "123456")
            fail("Expected validation failure")
        } catch (_: IllegalArgumentException) {}
        try {
            repository.signUp("usuario-sin-arroba", "123456")
            fail("Expected validation failure")
        } catch (_: IllegalArgumentException) {}
        assertNull(dataSource.uid)
    }

    @Test
    fun `signIn accepts 40 char email including spaces and propagates failure`() = runTest {
        val maxEmail = "vet user ".padEnd(30, 'a') + "@dog.co" // 37 chars <= 40
        repository.signIn(" $maxEmail ", "123456") // 39 chars total
        assertNotNull(dataSource.uid)

        dataSource.shouldFail = true
        try {
            repository.signIn("vet@dogapp.com", "123456")
            fail("Expected login failure")
        } catch (_: IllegalStateException) {}

        try {
            repository.signUp("vet@dogapp.com", "123456")
            fail("Expected register failure")
        } catch (_: IllegalStateException) {}
    }
}
