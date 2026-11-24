package com.example.containment.ui.auth

import com.example.containment.ui.screens.AuthUser

/** Authentication only; this boundary never grants access to a game save. */
interface GoogleAuthSession {
    fun currentUser(): AuthUser?
    suspend fun signIn(idToken: String): AuthUser
    suspend fun signOut(): Boolean
}

/** Short-lived credential result. Tokens must never be logged or stored as game data. */
sealed interface GoogleTokenResult {
    class Token(val value: String) : GoogleTokenResult
    data class Error(val message: String) : GoogleTokenResult
    data object Canceled : GoogleTokenResult
}
