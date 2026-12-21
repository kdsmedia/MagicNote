package com.altomedia.magicnotes.util

import com.altomedia.magicnotes.data.NoteDatabase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class AccountDisabledException : Exception("Akun ini dinonaktifkan oleh admin.")

object CloudStore {
    fun user(): FirebaseUser? = try {
        FirebaseAuth.getInstance().currentUser
    } catch (error: IllegalStateException) {
        null
    }

    fun isSignedIn(): Boolean = user() != null

    suspend fun ensureProfile(database: NoteDatabase): FirebaseUser {
        val user = user() ?: throw IllegalStateException("Belum masuk dengan Google.")
        val doc = FirebaseFirestore.getInstance().collection("users").document(user.uid)
        val snapshot = doc.get().await()
        if (snapshot.getBoolean("disabled") == true) throw AccountDisabledException()

        val data = mutableMapOf<String, Any>(
            "email" to (user.email ?: ""),
            "displayName" to (user.displayName ?: ""),
            "photoUrl" to (user.photoUrl?.toString() ?: ""),
            "lastSeenAt" to System.currentTimeMillis(),
            "noteCount" to database.getAllIncludingDeleted().size
        )
        if (!snapshot.exists()) data["createdAt"] = System.currentTimeMillis()
        doc.set(data, SetOptions.merge()).await()
        return user
    }
}
