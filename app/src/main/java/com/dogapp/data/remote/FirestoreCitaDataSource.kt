package com.dogapp.data.remote

import com.dogapp.data.model.Cita
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Singleton
class FirestoreCitaDataSource
@Inject
constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
) : CitaDataSource {
    override fun observeAll(): Flow<List<Cita>> = callbackFlow {
        var registration: ListenerRegistration? = null
        var currentUid: String? = null
        var hasSubscribed = false

        fun subscribe(uid: String?) {
            if (hasSubscribed && uid == currentUid) return
            hasSubscribed = true
            currentUid = uid
            registration?.remove()
            registration = null
            if (uid == null) {
                trySend(emptyList())
                return
            }
            registration =
                firestore
                    .collection(CITAS_COLLECTION)
                    .whereEqualTo("uid", uid)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val items =
                            snapshot
                                ?.documents
                                ?.mapNotNull { it.toCita() }
                                ?.sortedBy { it.turno }
                                .orEmpty()
                        trySend(items)
                    }
        }
        val authListener =
            FirebaseAuth.AuthStateListener { firebaseAuth ->
                subscribe(firebaseAuth.currentUser?.uid)
            }
        auth.addAuthStateListener(authListener)
        awaitClose {
            auth.removeAuthStateListener(authListener)
            registration?.remove()
        }
    }

    override fun observe(id: String): Flow<Cita?> = callbackFlow {
        if (id.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val registration =
            firestore.collection(CITAS_COLLECTION).document(id).addSnapshotListener {
                snapshot,
                error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val uid = auth.currentUser?.uid
                val cita =
                    snapshot
                        ?.takeIf { it.exists() }
                        ?.toCita()
                        ?.takeIf { uid == null || it.uid == uid }
                trySend(cita)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun get(id: String): Cita? {
        if (id.isBlank()) return null
        val snapshot = firestore.collection(CITAS_COLLECTION).document(id).get().await()
        return if (snapshot.exists()) snapshot.toCita() else null
    }

    override suspend fun insert(cita: Cita): String {
        val uid = auth.currentUser?.uid ?: throw IllegalStateException("Usuario no autenticado.")
        val counterRef = firestore.collection(COUNTERS_COLLECTION).document(uid)
        val citaRef = firestore.collection(CITAS_COLLECTION).document()
        firestore
            .runTransaction { tx ->
                val counterSnap = tx.get(counterRef)
                val nextTurn =
                    if (counterSnap.exists()) (counterSnap.getLong("lastTurn") ?: 0L) + 1L else 1L
                val payload =
                    mapOf(
                        "uid" to uid,
                        "turno" to nextTurn,
                        "nombre" to cita.nombre,
                        "raza" to cita.raza,
                        "propietario" to cita.propietario,
                        "telefono" to cita.telefono,
                        "sintoma" to cita.sintoma,
                        "imagenUrl" to cita.imagenUrl,
                    )
                tx.set(counterRef, mapOf("lastTurn" to nextTurn))
                tx.set(citaRef, payload)
            }
            .await()
        return citaRef.id
    }

    override suspend fun update(cita: Cita) {
        val uid = auth.currentUser?.uid ?: throw IllegalStateException("Usuario no autenticado.")
        val payload =
            mapOf(
                "uid" to cita.uid.ifBlank { uid },
                "turno" to cita.turno,
                "nombre" to cita.nombre,
                "raza" to cita.raza,
                "propietario" to cita.propietario,
                "telefono" to cita.telefono,
                "sintoma" to cita.sintoma,
                "imagenUrl" to cita.imagenUrl,
            )
        firestore.collection(CITAS_COLLECTION).document(cita.id).set(payload).await()
    }

    override suspend fun delete(id: String) {
        firestore.collection(CITAS_COLLECTION).document(id).delete().await()
    }

    private fun DocumentSnapshot.toCita(): Cita? {
        val nombre = getString("nombre") ?: return null
        return Cita(
            id = id,
            uid = getString("uid").orEmpty(),
            turno = getLong("turno") ?: 0L,
            nombre = nombre,
            raza = getString("raza").orEmpty(),
            propietario = getString("propietario").orEmpty(),
            telefono = getString("telefono").orEmpty(),
            sintoma = getString("sintoma").orEmpty(),
            imagenUrl = getString("imagenUrl").orEmpty(),
        )
    }

    companion object {
        private const val CITAS_COLLECTION = "citas"
        private const val COUNTERS_COLLECTION = "counters"
    }
}
