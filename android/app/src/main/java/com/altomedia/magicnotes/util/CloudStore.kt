package com.altomedia.magicnotes.util

import android.content.Context
import android.net.Uri
import com.altomedia.magicnotes.data.NoteDatabase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.io.File

class AccountDisabledException : Exception("Akun ini dinonaktifkan oleh admin.")

object CloudStore {
    private const val PREFS = "cloud_prefs"
    private const val AUTO_BACKUP_INTERVAL = 6L * 60L * 60L * 1000L
    private const val BACKUP_FILE = "latest.zip"

    fun user(): FirebaseUser? = try {
        FirebaseAuth.getInstance().currentUser
    } catch (error: IllegalStateException) {
        null
    }

    fun isSignedIn(): Boolean = user() != null

    suspend fun ensureProfile(context: Context, database: NoteDatabase): FirebaseUser {
        val user = user() ?: throw IllegalStateException("Belum masuk dengan Google.")
        val profile = FirebaseAuth.getInstance().currentUser
        val doc = FirebaseStorageHolder.firestore.collection("users").document(user.uid)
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
        return profile ?: user
    }

    suspend fun backup(context: Context, database: NoteDatabase): Long {
        val user = ensureProfile(context, database)
        val temp = File(context.cacheDir, "magicnote-cloud.zip")
        try {
            temp.outputStream().use { BackupManager.backup(context, database, it) }
            val ref = FirebaseStorage.getInstance().reference
                .child("users/${user.uid}/$BACKUP_FILE")
            ref.putFile(Uri.fromFile(temp)).await()

            val now = System.currentTimeMillis()
            FirebaseStorageHolder.firestore.collection("users").document(user.uid)
                .set(
                    mapOf(
                        "lastBackupAt" to now,
                        "lastSeenAt" to now,
                        "noteCount" to database.getAllIncludingDeleted().size
                    ),
                    SetOptions.merge()
                )
                .await()
            preferences(context).edit().putLong(key(user.uid), now).apply()
            return now
        } finally {
            temp.delete()
        }
    }

    suspend fun restore(context: Context, database: NoteDatabase): Int {
        val user = ensureProfile(context, database)
        val temp = File(context.cacheDir, "magicnote-cloud-restore.zip")
        try {
            val ref = FirebaseStorage.getInstance().reference
                .child("users/${user.uid}/$BACKUP_FILE")
            ref.getFile(Uri.fromFile(temp)).await()
            return temp.inputStream().use { BackupManager.restore(context, database, it) }
        } finally {
            temp.delete()
        }
    }

    fun shouldAutoBackup(context: Context): Boolean {
        val user = user() ?: return false
        val last = preferences(context).getLong(key(user.uid), 0L)
        return System.currentTimeMillis() - last >= AUTO_BACKUP_INTERVAL
    }

    fun lastBackupAt(context: Context): Long {
        val user = user() ?: return 0L
        return preferences(context).getLong(key(user.uid), 0L)
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(uid: String) = "last_backup_$uid"
}

private object FirebaseStorageHolder {
    val firestore get() = com.google.firebase.firestore.FirebaseFirestore.getInstance()
}
