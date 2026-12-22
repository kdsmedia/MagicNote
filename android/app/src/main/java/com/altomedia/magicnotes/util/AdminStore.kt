package com.altomedia.magicnotes.util

import com.altomedia.magicnotes.BuildConfig
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

data class AdminUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val noteCount: Int,
    val lastSeenAt: Long,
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
    const val DEFAULT_MODEL = "gemini-flash-lite-latest"
    const val DEFAULT_PROMPT =
        "Kamu adalah ALTO, asisten menulis di aplikasi MagicNote. " +
            "Bantu pengguna mengembangkan catatan mereka dalam Bahasa Indonesia. " +
            "Pertahankan gaya bahasa pengguna, jangan menambahkan fakta yang tidak ada di catatan, " +
            "dan berikan hasil yang ringkas, jelas, serta siap dipakai."

    fun isAdmin(user: FirebaseUser? = CloudStore.user()): Boolean =
        user?.email?.equals(ADMIN_EMAIL, ignoreCase = true) == true && user.isEmailVerified

    fun defaultGeminiKey(): String = BuildConfig.DEFAULT_GEMINI_API_KEY.trim()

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

    suspend fun clearUserProfile(uid: String) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .set(
                mapOf(
                    "disabled" to true,
                    "dataDeletedAt" to System.currentTimeMillis(),
                    "noteCount" to 0
                ),
                SetOptions.merge()
            )
            .await()
    }

    suspend fun loadAlto(): AdminAltoConfig {
        val firestore = FirebaseFirestore.getInstance()
        val publicSnapshot = firestore.collection("config").document("altoPublic").get().await()
        val legacySnapshot = firestore.collection("config").document("alto").get().await()
        val snapshot = publicSnapshot.takeIf { it.exists() } ?: legacySnapshot
        val secrets = runCatching {
            firestore.collection("config").document("altoSecrets").get().await()
        }.getOrNull()
        val rawKeys = secrets?.get("keys") as? List<*>
            ?: legacySnapshot.get("keys") as? List<*>
        val keys = rawKeys.orEmpty().mapNotNull { raw ->
            val item = raw as? Map<*, *> ?: return@mapNotNull null
            AdminAltoKey(
                id = item["id"]?.toString().orEmpty().ifBlank { java.util.UUID.randomUUID().toString() },
                label = item["label"]?.toString().orEmpty(),
                key = item["key"]?.toString().orEmpty(),
                active = item["active"] != false
            )
        }.toMutableList()
        return AdminAltoConfig(
            enabled = !snapshot.exists() || snapshot.getBoolean("enabled") != false,
            model = snapshot.getString("model")?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL,
            systemPrompt = snapshot.getString("systemPrompt")?.takeIf { it.isNotBlank() }
                ?: DEFAULT_PROMPT,
            keys = keys
        )
    }

    suspend fun saveAlto(config: AdminAltoConfig) {
        val firestore = FirebaseFirestore.getInstance()
        val now = System.currentTimeMillis()
        val publicData = mapOf(
            "enabled" to config.enabled,
            "model" to config.model.trim().ifBlank { DEFAULT_MODEL },
            "systemPrompt" to config.systemPrompt.trim(),
            "updatedAt" to now
        )
        val batch = firestore.batch()
        batch.set(firestore.collection("config").document("altoPublic"), publicData)
        // Keep the legacy document in sync, but never put keys in it.
        batch.set(firestore.collection("config").document("alto"), publicData)
        batch.set(
            firestore.collection("config").document("altoSecrets"),
            mapOf(
                "keys" to config.keys.toList().map { key ->
                    mapOf(
                        "id" to key.id,
                        "label" to key.label.trim(),
                        "key" to key.key.trim(),
                        "active" to key.active,
                        "updatedAt" to now
                    )
                },
                "updatedAt" to now
            )
        )
        batch.commit().await()
    }
}
