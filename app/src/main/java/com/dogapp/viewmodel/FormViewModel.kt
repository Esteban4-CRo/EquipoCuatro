package com.dogapp.viewmodel

import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dogapp.data.model.Cita
import com.dogapp.repository.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class FormViewModel
@Inject
constructor(
    private val repository: CitaRepository,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val nombreLive: MutableLiveData<String> = saved.getLiveData("nombre", "")
    val propietarioLive: MutableLiveData<String> = saved.getLiveData("propietario", "")
    val telefonoLive: MutableLiveData<String> = saved.getLiveData("telefono", "")

    var nombre: String
        get() = nombreLive.value ?: ""
        set(v) {
            if (nombreLive.value != v) nombreLive.value = v
        }

    var raza: String
        get() = saved["raza"] ?: ""
        set(v) {
            saved["raza"] = v
            updateCanSave()
        }

    var propietario: String
        get() = propietarioLive.value ?: ""
        set(v) {
            if (propietarioLive.value != v) propietarioLive.value = v
        }

    var telefono: String
        get() = telefonoLive.value ?: ""
        set(v) {
            if (telefonoLive.value != v) telefonoLive.value = v
        }

    var sintoma: String
        get() = saved["sintoma"] ?: ""
        set(v) {
            saved["sintoma"] = v
        }

    val breeds = MutableStateFlow<List<Breed>>(emptyList())
    val loadingBreeds = MutableStateFlow(false)
    val loadingRecord = MutableStateFlow(false)
    val busy = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val completed = MutableStateFlow(false)
    val ready = MutableStateFlow(false)
    val canSave =
        MediatorLiveData(false).apply {
            addSource(nombreLive) { value = computeCanSave() }
            addSource(propietarioLive) { value = computeCanSave() }
            addSource(telefonoLive) { value = computeCanSave() }
        }
    private var original: Cita? = null

    init {
        loadBreeds()
    }

    private fun computeCanSave() =
        ready.value &&
            !busy.value &&
            !completed.value &&
            CitaValidation.valid(nombre, propietario, telefono) &&
            CitaValidation.required(nombre, raza, propietario, telefono)

    fun updateCanSave() {
        canSave.value = computeCanSave()
    }

    fun loadBreeds() {
        if (loadingBreeds.value) return
        loadingBreeds.value = true
        error.value = null
        viewModelScope.launch {
            try {
                breeds.value = repository.breeds()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error.value = "Sin conexión al catálogo. Comprueba internet y pulsa Reintentar."
            } finally {
                loadingBreeds.value = false
            }
        }
    }

    fun initialize(id: String) {
        if (ready.value || loadingRecord.value) return
        if (id.isBlank()) {
            ready.value = true
            updateCanSave()
            return
        }
        loadingRecord.value = true
        viewModelScope.launch {
            try {
                original = requireNotNull(repository.get(id)) { "La cita ya no existe." }
                if (saved.get<Boolean>("initialized") != true) {
                    original!!.let {
                        nombre = it.nombre
                        raza = breedLabel(it.raza)
                        propietario = it.propietario
                        telefono = it.telefono
                        sintoma = it.sintoma
                    }
                    saved["initialized"] = true
                }
                ready.value = true
                updateCanSave()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error.value = e.message ?: "No se pudo cargar la cita."
            } finally {
                loadingRecord.value = false
            }
        }
    }

    fun save(id: String) {
        if (busy.value || !ready.value || completed.value) return
        error.value = null
        if (!computeCanSave()) {
            error.value = "Revisa los datos del paciente."
            return
        }
        if (sintoma !in CitaValidation.symptoms) {
            error.value = "Selecciona un síntoma"
            return
        }
        val breed =
            breeds.value.firstOrNull { it.label.equals(raza.trim(), true) }
                ?: original
                    ?.takeIf { breedLabel(it.raza).equals(raza.trim(), true) }
                    ?.let { Breed(it.raza, breedLabel(it.raza)) }
        if (breed == null) {
            error.value = "Selecciona una raza válida del listado."
            return
        }
        busy.value = true
        updateCanSave()
        // Snapshot inputs: never mix edits made while the request is in flight.
        val n = nombre
        val p = propietario
        val t = telefono
        val s = sintoma
        viewModelScope.launch {
            try {
                repository.save(id, n, breed, p, t, s)
                completed.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                error.value = "No se guardó la cita. Revisa internet e intenta de nuevo."
            } catch (e: Exception) {
                error.value = "No se guardó la cita. ${e.message ?: "Intenta de nuevo."}"
            } finally {
                busy.value = false
                updateCanSave()
            }
        }
    }

    companion object {
        @JvmStatic
        fun breedLabel(path: String) =
            path.replace('/', ' ').replaceFirstChar { it.uppercaseChar() }
    }
}
