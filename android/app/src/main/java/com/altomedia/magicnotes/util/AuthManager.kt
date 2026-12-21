package com.altomedia.magicnotes.util

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.altomedia.magicnotes.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

data class GoogleSignInResult(
    val user: FirebaseUser,
    val idToken: String
)

object AuthManager {
    private const val GOOGLE_TOKEN_TTL_MS = 50 * 60 * 1000L

    @Volatile
    private var cachedGoogleToken: String? = null

    @Volatile
    private var cachedGoogleEmail: String? = null

    @Volatile
    private var cachedGoogleTokenAt = 0L

    fun currentUser(): FirebaseUser? = FirebaseAuth.getInstance().currentUser

    fun cachedGoogleIdToken(email: String? = null): String? {
        val token = cachedGoogleToken ?: return null
        if (System.currentTimeMillis() - cachedGoogleTokenAt > GOOGLE_TOKEN_TTL_MS) {
            clearCachedGoogleToken()
            return null
        }
        val cachedEmail = cachedGoogleEmail
        if (!email.isNullOrBlank() && !cachedEmail.isNullOrBlank() &&
            !cachedEmail.equals(email, ignoreCase = true)
        ) {
            return null
        }
        return token
    }

    private fun cacheGoogleToken(token: String, email: String?) {
        cachedGoogleToken = token
        cachedGoogleEmail = email
        cachedGoogleTokenAt = System.currentTimeMillis()
    }

    private fun clearCachedGoogleToken() {
        cachedGoogleToken = null
        cachedGoogleEmail = null
        cachedGoogleTokenAt = 0L
    }

    suspend fun signIn(activity: Activity): FirebaseUser = signInWithGoogle(activity).user

    suspend fun signInWithGoogle(activity: Activity): GoogleSignInResult {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(activity.getString(R.string.default_web_client_id))
                    .setAutoSelectEnabled(false)
                    .build()
            )
            .build()

        val response = CredentialManager.create(activity).getCredential(activity, request)
        val credential = response.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw IllegalStateException("Kredensial Google tidak valid.")
        }

        val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val user = FirebaseAuth.getInstance()
            .signInWithCredential(GoogleAuthProvider.getCredential(googleCredential.idToken, null))
            .await()
            .user
            ?: throw IllegalStateException("Akun Google tidak tersedia.")
        cacheGoogleToken(googleCredential.idToken, user.email)
        return GoogleSignInResult(user, googleCredential.idToken)
    }

    suspend fun silentGoogleIdToken(activity: Activity): String? = runCatching {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(true)
                    .setServerClientId(activity.getString(R.string.default_web_client_id))
                    .setAutoSelectEnabled(true)
                    .build()
            )
            .build()
        val response = CredentialManager.create(activity).getCredential(activity, request)
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            cacheGoogleToken(token, FirebaseAuth.getInstance().currentUser?.email)
            token
        } else {
            null
        }
    }.getOrNull()

    fun signOut() {
        clearCachedGoogleToken()
        FirebaseAuth.getInstance().signOut()
    }

    fun message(error: Throwable): String = when (error) {
        is GetCredentialCancellationException -> "Login Google dibatalkan."
        is NoCredentialException -> "Tidak ada akun Google di perangkat ini."
        is GetCredentialException -> error.message ?: "Login Google gagal."
        else -> error.message ?: "Login Google gagal."
    }
}
