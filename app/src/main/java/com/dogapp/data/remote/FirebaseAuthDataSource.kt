package com.dogapp.data.remote

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.tasks.await

@Singleton
class FirebaseAuthDataSource
@Inject
constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) : AuthDataSource {
    override val currentUserUid: String?
        get() = auth.currentUser?.uid

    override suspend fun signIn(email: String, password: String) {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: auth.currentUser ?: throw IllegalStateException("Usuario no autenticado.")
        user.getIdToken(false).await()
        syncUserProfile(user, email, isNewUser = false)
    }

    override suspend fun signUp(email: String, password: String) {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: auth.currentUser ?: throw IllegalStateException("Usuario no autenticado.")
        user.getIdToken(false).await()
        syncUserProfile(user, email, isNewUser = true)
    }

    override fun signOut() {
        auth.signOut()
    }

    private suspend fun syncUserProfile(
        user: FirebaseUser,
        fallbackEmail: String,
        isNewUser: Boolean,
    ) {
        val uid = user.uid
        val resolvedEmail = (user.email ?: fallbackEmail).trim().lowercase()
        val docRef = firestore.collection(USERS_COLLECTION).document(uid)
        val shouldCreate = isNewUser || !docRef.get().await().exists()
        if (shouldCreate) {
            val payload =
                mapOf(
                    "uid" to uid,
                    "email" to resolvedEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            docRef.set(payload).await()
        } else {
            docRef
                .update(
                    mapOf(
                        "email" to resolvedEmail,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        }
    }

    companion object {
        private const val USERS_COLLECTION = "users"
    }
}
