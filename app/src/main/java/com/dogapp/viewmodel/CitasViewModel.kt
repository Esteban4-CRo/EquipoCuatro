package com.dogapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dogapp.data.model.Cita
import com.dogapp.repository.CitaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class CitasViewModel @Inject constructor(private val repository: CitaRepository) : ViewModel() {
    private val reloadTrigger = MutableStateFlow(0)
    private var hasLoadedOnce = false

    private val _loading = MutableStateFlow(value = true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    val error = MutableStateFlow<String?>(null)
    val citas: StateFlow<List<Cita>?> =
        reloadTrigger
            .flatMapLatest {
                repository.citas
                    .onStart {
                        if (!hasLoadedOnce) _loading.value = true
                    }
                    .onEach {
                        hasLoadedOnce = true
                        _loading.value = false
                    }
                    .catch {
                        _loading.value = false
                        error.value = "No se pudo leer la agenda."
                    }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val deleting = MutableStateFlow(value = false)
    val deleted = MutableStateFlow(value = false)

    fun cita(id: String) =
        repository.observe(id).catch { error.value = "No se pudo cargar la cita." }

    fun retry() {
        hasLoadedOnce = false
        error.value = null
        _loading.value = true
        reloadTrigger.value += 1
    }

    fun clearError() {
        error.value = null
    }

    fun delete(id: String) {
        if (deleting.value || id.isBlank()) return
        deleting.value = true
        viewModelScope.launch {
            try {
                repository.delete(id)
                deleted.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error.value = "No se pudo eliminar la cita. Intenta de nuevo."
            } finally {
                deleting.value = false
            }
        }
    }
}
