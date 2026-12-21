package com.altomedia.magicnotes.util

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.tasks.await

data class AdminUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val noteCount: Int,
    val lastSeenAt: Long,
    val lastBackupAt: Long,
    val disabled: Boolean
)

data class AdminAltoKey(
    val id: String,
    var label: String,
    var key: String,
    var active: Boolean
)

data class AdminAltoConfig(
    var enabled: Boolean,
    var model: String,
    var systemPrompt: String,
    val keys: MutableList<AdminAltoKey>
)

object AdminStore {
    const val ADMIN_EMAIL = "appsidhanie@gmail.com"
    const val DEFAULT_MODEL = "gemini-2.5-flash"
    const val DEFAULT_PROMPT =
        "Kamu adalah ALTO, asisten menulis di aplikasi MagicNote. " +
            "Bantu pengguna mengembangkan catatan mereka dalam Bahasa Indonesia. " +
            "Pertahankan gaya bahasa pengguna, jangan menambahkan fakta yang tidak ada di catatan, " +
            "dan berikan hasil yang ringkas, jelas, serta siap dipakai."

    fun isAdmin(user: FirebaseUser? = CloudStore.user()): Boolean =
        user?.email?.equals(ADMIN_EMAIL, ignoreCase = true) == true && user.isEmailVerified

    suspend fun users(): List<AdminUser> {
        val snapshot = FirebaseFirestore.getInstance()
            .collection("users")
            .get()
            .await()
        return snapshot.documents.map { document ->
            val data = document.data.orEmpty()
            AdminUser(
                uid = document.id,
                email = data["email"] as? String ?: "",
                displayName = data["displayName"] as? String ?: "",
                noteCount = (data["noteCount"] as? Number)?.toInt() ?: 0,
                lastSeenAt = (data["lastSeenAt"] as? Number)?.toLong() ?: 0L,
                lastBackupAt = (data["lastBackupAt"] as? Number)?.toLong() ?: 0L,
                disabled = data["disabled"] == true
            )
        }.sortedByDescending { it.lastSeenAt }
    }

    suspend fun setUserDisabled(uid: String, disabled: Boolean) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .update("disabled", disabled)
            .await()
    }

    suspend fun deleteUserCloud(uid: String) {
        val reference = FirebaseStorage.getInstance().reference
            .child("users/$uid/latest.zip")
        try {
            reference.delete().await()
        } catch (error: StorageException) {
            if (error.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND) throw error
        }
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .set(
                mapOf(
                    "disabled" to true,
                    "dataDeletedAt" to System.currentTimeMillis(),
                    "lastBackupAt" to null,
                    "noteCount" to 0
                ),
                SetOptions.merge()
            )
            .await()
    }

    suspend fun backupUrl(uid: String): String =
        FirebaseStorage.getInstance().reference
            .child("users/$uid/latest.zip")
            .downloadUrl
            .await()
            .toString()

    suspend fun loadAlto(): AdminAltoConfig {
        val snapshot = FirebaseFirestore.getInstance()
            .collection("config")
            .document("alto")
            .get()
            .await()
        if (!snapshot.exists()) {
            return AdminAltoConfig(
                enabled = true,
                model = DEFAULT_MODEL,
                systemPrompt = DEFAULT_PROMPT,
                keys = mutableListOf()
            )
        }
        val keys = (snapshot.get("keys") as? List<*>).orEmpty().mapNotNull { raw ->
            val item = raw as? Map<*, *> ?: return@mapNotNull null
            AdminAltoKey(
                id = item["id"]?.toString().orEmpty().ifBlank { java.util.UUID.randomUUID().toString() },
                label = item["label"]?.toString().orEmpty(),
                key = item["key"]?.toString().orEmpty(),
                active = item["active"] != false
            )
        }.toMutableList()
        return AdminAltoConfig(
            enabled = snapshot.getBoolean("enabled") != false,
            model = snapshot.getString("model")?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL,
            systemPrompt = snapshot.getString("systemPrompt")?.takeIf { it.isNotBlank() }
                ?: DEFAULT_PROMPT,
            keys = keys
        )
    }

    suspend fun saveAlto(config: AdminAltoConfig) {
        FirebaseFirestore.getInstance()
            .collection("config")
            .document("alto")
            .set(
                mapOf(
                    "enabled" to config.enabled,
                    "model" to config.model.trim().ifBlank { DEFAULT_MODEL },
                    "systemPrompt" to config.systemPrompt.trim(),
                    "keys" to config.keys.map { key ->
                        mapOf(
                            "id" to key.id,
                            "label" to key.label.trim(),
                            "key" to key.key.trim(),
                            "active" to key.active,
                            "updatedAt" to System.currentTimeMillis()
                        )
                    },
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
            .await()
    }
}
