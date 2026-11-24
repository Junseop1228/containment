package com.example.containment.ui.auth

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.containment.R
import com.example.containment.ui.screens.AuthUser
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** App-scoped Firebase adapter; the Activity is used only by the credential picker. */
class FirebaseGoogleAuthSession private constructor(
    private val context: Context,
    private val auth: FirebaseAuth?,
    private val webClientId: String?,
) : GoogleAuthSession {
    private val credentials = CredentialManager.create(context)

    override fun currentUser(): AuthUser? = auth?.currentUser?.toAuthUser()

    suspend fun requestToken(activityContext: Context): GoogleTokenResult {
        if (auth == null || webClientId.isNullOrBlank()) {
            return GoogleTokenResult.Error(context.getString(R.string.google_auth_not_configured))
        }
        return try {
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val response = credentials.getCredential(
                activityContext,
                GetCredentialRequest.Builder().addCredentialOption(option).build(),
            )
            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                GoogleTokenResult.Error(context.getString(R.string.google_auth_failed))
            } else {
                GoogleTokenResult.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleTokenResult.Canceled
        } catch (_: GetCredentialException) {
            GoogleTokenResult.Error(context.getString(R.string.google_auth_failed))
        } catch (_: IllegalArgumentException) {
            GoogleTokenResult.Error(context.getString(R.string.google_auth_failed))
        }
    }

    override suspend fun signIn(idToken: String): AuthUser {
        val firebaseAuth = checkNotNull(auth) { "Google authentication is not configured" }
        val result = firebaseAuth.signInWithCredential(
            GoogleAuthProvider.getCredential(idToken, null),
        ).awaitResult()
        return checkNotNull(result.user).toAuthUser()
    }

    override suspend fun signOut(): Boolean {
        val firebaseAuth = auth ?: return false
        // Retain the Firebase session if clearing the provider state fails.
        credentials.clearCredentialState(ClearCredentialStateRequest())
        firebaseAuth.signOut()
        return true
    }

    companion object {
        /** Missing OAuth resources produce a sign-in error rather than a simulated session. */
        @SuppressLint("DiscouragedApi")
        fun create(context: Context): FirebaseGoogleAuthSession {
            val appContext = context.applicationContext
            val app = FirebaseApp.initializeApp(appContext)
            val resourceId = appContext.resources.getIdentifier(
                "default_web_client_id", "string", appContext.packageName,
            )
            val clientId = if (resourceId == 0) null else appContext.getString(resourceId)
            return FirebaseGoogleAuthSession(
                appContext, app?.let { FirebaseAuth.getInstance(it) }, clientId,
            )
        }
    }
}

private fun FirebaseUser.toAuthUser() = AuthUser(uid, displayName, email)

internal suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (continuation.isActive) {
            if (task.isSuccessful) continuation.resume(task.result)
            else continuation.resumeWithException(task.exception ?: IllegalStateException("Authentication failed"))
        }
    }
}
