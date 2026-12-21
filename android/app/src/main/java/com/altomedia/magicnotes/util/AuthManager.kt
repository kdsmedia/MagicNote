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
    fun currentUser(): FirebaseUser? = FirebaseAuth.getInstance().currentUser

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
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        } else {
            null
        }
    }.getOrNull()

    fun signOut() {
        FirebaseAuth.getInstance().signOut()
    }

    fun message(error: Throwable): String = when (error) {
        is GetCredentialCancellationException -> "Login Google dibatalkan."
        is NoCredentialException -> "Tidak ada akun Google di perangkat ini."
        is GetCredentialException -> error.message ?: "Login Google gagal."
        else -> error.message ?: "Login Google gagal."
    }
}
