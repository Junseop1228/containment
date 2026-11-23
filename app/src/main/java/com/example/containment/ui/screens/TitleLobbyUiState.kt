package com.example.containment.ui.screens

import com.example.containment.navigation.Routes

/**
 * Minimal user information received from external authentication (e.g. Google Sign-In).
 * Neither email nor profile photo is strictly required.
 */
data class AuthUser(
    val uid: String,
    val displayName: String? = null,
    val email: String? = null,
)

/**
 * Status of the Google Sign-In flow.
 */
sealed interface SignInStatus {
    data object Idle : SignInStatus
    data object Processing : SignInStatus
    data class Error(val message: String) : SignInStatus
    data object Canceled : SignInStatus
}

/**
 * Status of checking the player's saved game data.
 */
sealed interface SaveCheckStatus {
    data object Loading : SaveCheckStatus
    data object NoSave : SaveCheckStatus
    data class HasSave(val hasCompletedTutorial: Boolean = false) : SaveCheckStatus
    data object Completed : SaveCheckStatus
    data class Error(val message: String) : SaveCheckStatus
}

/**
 * Status of lobby actions (New Game reset, Continue restore, Sign Out).
 */
sealed interface LobbyActionStatus {
    data object Idle : LobbyActionStatus
    data class Resetting(val isOverwriting: Boolean) : LobbyActionStatus
    data object Restoring : LobbyActionStatus
    data object SigningOut : LobbyActionStatus
    data class ActionFailed(val message: String) : LobbyActionStatus
}

/**
 * Overall immutable UI state for Title, Sign-In, and Lobby screens.
 */
data class TitleLobbyState(
    val authUser: AuthUser? = null,
    val isDevelopmentSession: Boolean = false,
    val signInStatus: SignInStatus = SignInStatus.Idle,
    val saveCheckStatus: SaveCheckStatus = SaveCheckStatus.Loading,
    val actionStatus: LobbyActionStatus = LobbyActionStatus.Idle,
    val showOverwriteDialog: Boolean = false,
    val showResetRecoveryDialog: Boolean = false,
    val pendingNavigationRoute: String? = null,
    val activeRequestId: Long = 0L,
    val pendingSessionReset: Boolean = false,
    val readySaveUid: String? = null,
) {
    val isAuthenticated: Boolean get() = authUser != null

    val canUseLocalSave: Boolean get() = isAuthenticated &&
        (isDevelopmentSession || authUser?.uid == readySaveUid)

    val isBusy: Boolean
        get() = (signInStatus is SignInStatus.Processing) ||
            (actionStatus is LobbyActionStatus.Resetting) ||
            (actionStatus is LobbyActionStatus.Restoring) ||
            (actionStatus is LobbyActionStatus.SigningOut)

    val canContinue: Boolean
        get() = canUseLocalSave &&
            (saveCheckStatus is SaveCheckStatus.HasSave) &&
            !isBusy

    companion object {
        val VALID_RESTORE_DESTINATIONS = setOf(
            Routes.HOME,
            Routes.INTRO,
            Routes.TUTORIAL,
            Routes.MESSAGES,
            Routes.RECORDER,
            Routes.GALLERY
        )
    }
}
