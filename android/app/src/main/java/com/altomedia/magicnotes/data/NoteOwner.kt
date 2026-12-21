package com.altomedia.magicnotes.data

import com.google.firebase.auth.FirebaseAuth

/**
 * Scope key for local notes. Signed-in users get their Firebase UID; notes created
 * without an account stay in a separate device-local scope.
 */
object NoteOwner {
    const val LOCAL = "local"

    fun current(): String = try {
        FirebaseAuth.getInstance().currentUser?.uid
            ?.takeIf { it.isNotBlank() }
            ?: LOCAL
    } catch (error: IllegalStateException) {
        LOCAL
    }
}
