package com.example.containment.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.story.ProgressRepository
import com.example.containment.ui.auth.GoogleAuthSession
import com.example.containment.ui.auth.GoogleTokenResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Retained ViewModel preserving [TitleLobbyStateHolder] and coroutines across Activity recreation and rotation.
 */
class TitleLobbyViewModel(
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {
    val stateHolder = TitleLobbyStateHolder()
    val state: StateFlow<TitleLobbyState> = stateHolder.state

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private var sessionRestoreAttempted = false

    fun restoreGoogleSession(session: GoogleAuthSession) {
        if (sessionRestoreAttempted) return
        sessionRestoreAttempted = true
        session.currentUser()?.let { user ->
            stateHolder.requestSignIn { complete -> complete(SignInResult.Success(user)) }
        }
    }

    /** The picker belongs to the screen; token exchange survives Activity recreation. */
    fun requestGoogleSignIn(
        session: GoogleAuthSession,
        requestToken: ((GoogleTokenResult) -> Unit) -> Unit,
    ) {
        stateHolder.requestSignIn { complete ->
            var tokenHandled = false
            requestToken tokenResult@{ result ->
                if (tokenHandled) return@tokenResult
                tokenHandled = true
                when (result) {
                    GoogleTokenResult.Canceled -> complete(SignInResult.Canceled)
                    is GoogleTokenResult.Error -> complete(SignInResult.Error(result.message))
                    is GoogleTokenResult.Token -> scope.launch {
                        try {
                            complete(SignInResult.Success(session.signIn(result.value)))
                        } catch (error: CancellationException) {
                            complete(SignInResult.Canceled)
                            throw error
                        } catch (_: Exception) {
                            complete(SignInResult.Error("Google sign-in failed. Please try again."))
                        }
                    }
                }
            }
        }
    }

    fun requestGoogleSignOut(session: GoogleAuthSession) {
        if (state.value.isDevelopmentSession) {
            stateHolder.simulateDevSignOut()
            return
        }
        stateHolder.requestSignOut { complete ->
            scope.launch {
                try {
                    complete(session.signOut())
                } catch (error: CancellationException) {
                    complete(false)
                    throw error
                } catch (_: Exception) {
                    complete(false)
                }
            }
        }
    }

    fun requestSignIn(externalAuthTrigger: ((onResult: (SignInResult) -> Unit) -> Unit)? = null) {
        stateHolder.requestSignIn(externalAuthTrigger)
    }

    fun simulateDevSignIn(user: AuthUser = AuthUser("op_dev_01", "Dev Operator")) {
        stateHolder.simulateDevSignIn(user)
    }

    fun simulateDevSignOut() {
        stateHolder.simulateDevSignOut()
    }

    fun requestSignOut(externalSignOutTrigger: ((onResult: (Boolean) -> Unit) -> Unit)? = null) {
        stateHolder.requestSignOut(externalSignOutTrigger)
    }

    fun onNewGameClicked() {
        stateHolder.onNewGameClicked()
    }

    fun onDismissOverwriteDialog() {
        stateHolder.onDismissOverwriteDialog()
    }

    fun onShowResetRecoveryDialog() {
        stateHolder.onShowResetRecoveryDialog()
    }

    fun onDismissResetRecoveryDialog() {
        stateHolder.onDismissResetRecoveryDialog()
    }

    fun performNewGameReset(
        repository: ProgressRepository,
        isOverwriting: Boolean,
    ) {
        scope.launch {
            stateHolder.performNewGameReset(repository, isOverwriting)
        }
    }

    fun performContinueRestore(
        restoreTrigger: ((onSuccess: (targetRoute: String) -> Unit, onError: (String) -> Unit) -> Unit)? = null
    ) {
        stateHolder.performContinueRestore(restoreTrigger)
    }

    fun onRetryAction() {
        stateHolder.onRetryAction()
    }

    fun consumePendingNavigation(navigator: (String) -> Boolean): Boolean {
        return stateHolder.consumePendingNavigation(navigator)
    }

    fun consumePendingSessionReset(): Boolean {
        return stateHolder.consumePendingSessionReset()
    }
}
