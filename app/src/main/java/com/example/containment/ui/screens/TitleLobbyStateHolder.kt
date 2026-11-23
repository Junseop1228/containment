package com.example.containment.ui.screens

import com.example.containment.navigation.Routes
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressResetResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Result of an external Google Sign-In attempt.
 */
sealed interface SignInResult {
    data class Success(val user: AuthUser) : SignInResult
    data class Error(val message: String) : SignInResult
    data object Canceled : SignInResult
}

/**
 * State holder managing Title, Sign-In, and Lobby UI transitions using observable StateFlow.
 * Tracks unique request IDs to isolate asynchronous results across sessions.
 */
class TitleLobbyStateHolder(
    initialUser: AuthUser? = null,
) {
    private var nextRequestId: Long = 0L

    private val _state = MutableStateFlow(TitleLobbyState(authUser = initialUser))
    val state: StateFlow<TitleLobbyState> = _state.asStateFlow()

    val authUser: AuthUser? get() = _state.value.authUser
    val signInStatus: SignInStatus get() = _state.value.signInStatus
    val lobbyActionStatus: LobbyActionStatus get() = _state.value.actionStatus
    val showOverwriteDialog: Boolean get() = _state.value.showOverwriteDialog
    val showResetRecoveryDialog: Boolean get() = _state.value.showResetRecoveryDialog
    val pendingNavigationRoute: String? get() = _state.value.pendingNavigationRoute
    val isAuthenticated: Boolean get() = _state.value.isAuthenticated
    val isBusy: Boolean get() = _state.value.isBusy

    fun updateReadySaveUid(uid: String?) {
        _state.update { it.copy(readySaveUid = uid) }
    }

    fun updateSaveCheckStatus(status: SaveCheckStatus) {
        _state.update { it.copy(saveCheckStatus = status) }
    }

    /**
     * Request external authentication.
     */
    fun requestSignIn(
        externalAuthTrigger: ((onResult: (SignInResult) -> Unit) -> Unit)? = null
    ) {
        if (isBusy || _state.value.pendingNavigationRoute != null) return
        val reqId = ++nextRequestId
        _state.update {
            it.copy(
                signInStatus = SignInStatus.Processing,
                activeRequestId = reqId
            )
        }

        if (externalAuthTrigger != null) {
            try {
                externalAuthTrigger { result ->
                    handleSignInResult(reqId, result)
                }
            } catch (e: Exception) {
                if (reqId == _state.value.activeRequestId) {
                    _state.update {
                        it.copy(
                            signInStatus = SignInStatus.Error(e.localizedMessage ?: "Sign-in exception"),
                            activeRequestId = 0L
                        )
                    }
                }
            }
        } else {
            _state.update {
                it.copy(
                    signInStatus = SignInStatus.Error("Auth provider unlinked. Connect Google Auth provider."),
                    activeRequestId = 0L
                )
            }
        }
    }

    /**
     * Deliver result from external authentication callback with request ID verification.
     */
    fun handleSignInResult(requestId: Long, result: SignInResult) {
        if (requestId == 0L || requestId != _state.value.activeRequestId) return

        when (result) {
            is SignInResult.Success -> {
                _state.update {
                    it.copy(
                        authUser = result.user,
                        readySaveUid = null,
                        isDevelopmentSession = false,
                        signInStatus = SignInStatus.Idle,
                        pendingNavigationRoute = Routes.LOBBY,
                        activeRequestId = 0L
                    )
                }
            }
            is SignInResult.Error -> {
                _state.update {
                    it.copy(
                        signInStatus = SignInStatus.Error(result.message),
                        activeRequestId = 0L
                    )
                }
            }
            SignInResult.Canceled -> {
                _state.update {
                    it.copy(
                        signInStatus = SignInStatus.Canceled,
                        activeRequestId = 0L
                    )
                }
            }
        }
    }

    /**
     * Development bypass for debug testing.
     */
    fun simulateDevSignIn(user: AuthUser = AuthUser("op_dev_01", "Dev Operator")) {
        if (isBusy || _state.value.pendingNavigationRoute != null) return
        _state.update {
            it.copy(
                authUser = user,
                isDevelopmentSession = true,
                signInStatus = SignInStatus.Idle,
                pendingNavigationRoute = Routes.LOBBY,
                activeRequestId = 0L
            )
        }
    }

    /**
     * Development bypass for dev sign out.
     */
    fun simulateDevSignOut() {
        if (isBusy || _state.value.pendingNavigationRoute != null) return
        _state.update {
            it.copy(
                authUser = null,
                    readySaveUid = null,
                isDevelopmentSession = false,
                signInStatus = SignInStatus.Idle,
                actionStatus = LobbyActionStatus.Idle,
                pendingNavigationRoute = Routes.TITLE_SIGN_IN,
                activeRequestId = 0L
            )
        }
    }

    /**
     * Request sign out. Does NOT modify or delete local game save data on disk.
     */
    fun requestSignOut(
        externalSignOutTrigger: ((onResult: (Boolean) -> Unit) -> Unit)? = null
    ) {
        if (isBusy || _state.value.pendingNavigationRoute != null) return
        val reqId = ++nextRequestId
        _state.update {
            it.copy(
                actionStatus = LobbyActionStatus.SigningOut,
                activeRequestId = reqId
            )
        }

        if (externalSignOutTrigger != null) {
            try {
                externalSignOutTrigger { success ->
                    handleSignOutResult(reqId, success)
                }
            } catch (e: Exception) {
                if (reqId == _state.value.activeRequestId) {
                    _state.update {
                        it.copy(
                            actionStatus = LobbyActionStatus.ActionFailed(e.localizedMessage ?: "Sign-out exception"),
                            activeRequestId = 0L
                        )
                    }
                }
            }
        } else {
            _state.update {
                it.copy(
                    actionStatus = LobbyActionStatus.ActionFailed("Sign-out provider unlinked. Connect auth provider."),
                    activeRequestId = 0L
                )
            }
        }
    }

    /**
     * Deliver result from external sign-out callback with request ID verification.
     */
    fun handleSignOutResult(requestId: Long, success: Boolean) {
        if (requestId == 0L || requestId != _state.value.activeRequestId) return

        if (success) {
            _state.update {
                it.copy(
                    authUser = null,
                    readySaveUid = null,
                    isDevelopmentSession = false,
                    signInStatus = SignInStatus.Idle,
                    actionStatus = LobbyActionStatus.Idle,
                    pendingNavigationRoute = Routes.TITLE_SIGN_IN,
                    activeRequestId = 0L
                )
            }
        } else {
            _state.update {
                it.copy(
                    actionStatus = LobbyActionStatus.ActionFailed("Sign-out request failed. Session retained."),
                    activeRequestId = 0L
                )
            }
        }
    }

    fun onNewGameClicked() {
        if (isAuthenticated && !_state.value.canUseLocalSave) return
        if (isBusy || _state.value.pendingNavigationRoute != null) return
        val hasSave = _state.value.saveCheckStatus is SaveCheckStatus.HasSave ||
            _state.value.saveCheckStatus is SaveCheckStatus.Completed
        _state.update { it.copy(showOverwriteDialog = hasSave) }
    }

    fun onDismissOverwriteDialog() {
        _state.update { it.copy(showOverwriteDialog = false) }
    }

    fun onShowResetRecoveryDialog() {
        if (isAuthenticated && !_state.value.canUseLocalSave) return
        _state.update { it.copy(showResetRecoveryDialog = true) }
    }

    fun onDismissResetRecoveryDialog() {
        _state.update { it.copy(showResetRecoveryDialog = false) }
    }

    /**
     * Execute new game reset asynchronously.
     */
    suspend fun performNewGameReset(
        repository: ProgressRepository,
        isOverwriting: Boolean,
        expectedRunId: String? = null,
        stillCurrent: () -> Boolean = { true },
    ): ProgressResetResult {
        if (isAuthenticated && !_state.value.canUseLocalSave) return ProgressResetResult.NotInitialized
        if (!stillCurrent() || isBusy || _state.value.pendingNavigationRoute != null) return ProgressResetResult.NotInitialized

        val reqId = ++nextRequestId
        _state.update {
            it.copy(
                showOverwriteDialog = false,
                showResetRecoveryDialog = false,
                actionStatus = LobbyActionStatus.Resetting(isOverwriting),
                activeRequestId = reqId
            )
        }

        val result = try {
            repository.resetNewGame(expectedRunId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (reqId == _state.value.activeRequestId) onRetryAction()
            throw e
        } catch (e: Exception) {
            ProgressResetResult.DiskFailed(e)
        }

        if (reqId != _state.value.activeRequestId) return result
        if (!stillCurrent()) {
            onRetryAction()
            return result
        }

        when (result) {
            is ProgressResetResult.Success -> {
                _state.update {
                    it.copy(
                        actionStatus = LobbyActionStatus.Idle,
                        pendingNavigationRoute = Routes.INTRO,
                        pendingSessionReset = true,
                        activeRequestId = 0L
                    )
                }
            }
            is ProgressResetResult.DiskFailed -> {
                _state.update {
                    it.copy(
                        actionStatus = LobbyActionStatus.ActionFailed(
                            result.cause.localizedMessage ?: "Failed to reset save data."
                        ),
                        activeRequestId = 0L
                    )
                }
            }
            ProgressResetResult.NotInitialized -> {
                _state.update {
                    it.copy(
                        actionStatus = LobbyActionStatus.ActionFailed("Save repository not initialized."),
                        activeRequestId = 0L
                    )
                }
            }
            is ProgressResetResult.Rejected -> {
                _state.update {
                    it.copy(
                        actionStatus = LobbyActionStatus.ActionFailed("New game was rejected: ${result.reason}"),
                        activeRequestId = 0L
                    )
                }
            }
        }
        return result
    }

    /**
     * Execute Continue restore asynchronously using supplied restore callback contract.
     */
    fun performContinueRestore(
        restoreTrigger: ((onSuccess: (targetRoute: String) -> Unit, onError: (String) -> Unit) -> Unit)? = null
    ) {
        if (isAuthenticated && !_state.value.canUseLocalSave) return
        if (isBusy || _state.value.pendingNavigationRoute != null) return
        val reqId = ++nextRequestId
        _state.update {
            it.copy(
                actionStatus = LobbyActionStatus.Restoring,
                activeRequestId = reqId
            )
        }

        if (restoreTrigger != null) {
            try {
                restoreTrigger(
                    { targetRoute ->
                        if (reqId != _state.value.activeRequestId) return@restoreTrigger

                        if (TitleLobbyState.VALID_RESTORE_DESTINATIONS.contains(targetRoute)) {
                            _state.update {
                                it.copy(
                                    actionStatus = LobbyActionStatus.Idle,
                                    pendingNavigationRoute = targetRoute,
                                    activeRequestId = 0L
                                )
                            }
                        } else {
                            _state.update {
                                it.copy(
                                    actionStatus = LobbyActionStatus.ActionFailed("Invalid restore destination: $targetRoute"),
                                    activeRequestId = 0L
                                )
                            }
                        }
                    },
                    { errorMsg ->
                        if (reqId != _state.value.activeRequestId) return@restoreTrigger
                        _state.update {
                            it.copy(
                                actionStatus = LobbyActionStatus.ActionFailed(errorMsg),
                                activeRequestId = 0L
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (reqId == _state.value.activeRequestId) {
                    _state.update {
                        it.copy(
                            actionStatus = LobbyActionStatus.ActionFailed(e.localizedMessage ?: "Restore exception"),
                            activeRequestId = 0L
                        )
                    }
                }
            }
        } else {
            _state.update {
                it.copy(
                    actionStatus = LobbyActionStatus.ActionFailed("Restore provider unlinked. Connect restore handler."),
                    activeRequestId = 0L
                )
            }
        }
    }

    fun onRetryAction() {
        _state.update { it.copy(actionStatus = LobbyActionStatus.Idle) }
    }

    fun consumePendingNavigation(navigator: (String) -> Boolean): Boolean {
        val route = _state.value.pendingNavigationRoute ?: return false
        val success = navigator(route)
        if (success) {
            _state.update { it.copy(pendingNavigationRoute = null) }
            return true
        }
        return false
    }

    fun consumePendingSessionReset(): Boolean {
        if (_state.value.pendingSessionReset) {
            _state.update { it.copy(pendingSessionReset = false) }
            return true
        }
        return false
    }
}
