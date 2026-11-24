package com.example.containment.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.story.ProgressRepository
import com.example.containment.ui.auth.GoogleAuthSession
import com.example.containment.ui.auth.GoogleTokenResult
import com.example.containment.ui.auth.UserProfileStore
import com.example.containment.ui.auth.UserProfileSync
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
    private val userProfiles by lazy { UserProfileSync(scope) }
    val userProfileStatus get() = userProfiles.status

    fun restoreGoogleSession(session: GoogleAuthSession, profiles: UserProfileStore? = null) {
        if (sessionRestoreAttempted) return
        sessionRestoreAttempted = true
        session.currentUser()?.let { user ->
            stateHolder.requestSignIn { complete -> complete(SignInResult.Success(user)) }
            syncUserProfile(user, profiles)
        }
    }

    /** The picker belongs to the screen; token exchange survives Activity recreation. */
    fun requestGoogleSignIn(
        session: GoogleAuthSession,
        profiles: UserProfileStore? = null,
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
                            val user = session.signIn(result.value)
                            complete(SignInResult.Success(user))
                            syncUserProfile(user, profiles)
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
            if (!state.value.isAuthenticated) userProfiles.clear()
            return
        }
        stateHolder.requestSignOut { complete ->
            scope.launch {
                try {
                    val signedOut = session.signOut()
                    complete(signedOut)
                    if (signedOut && !state.value.isAuthenticated) userProfiles.clear()
                } catch (error: CancellationException) {
                    complete(false)
                    throw error
                } catch (_: Exception) {
                    complete(false)
                }
            }
        }
    }

    private fun syncUserProfile(user: AuthUser, profiles: UserProfileStore?) {
        if (profiles != null && state.value.authUser?.uid == user.uid && !state.value.isDevelopmentSession) {
            userProfiles.bind(user, profiles)
        }
    }

    fun retryUserProfile() {
        if (state.value.isAuthenticated && !state.value.isDevelopmentSession && !state.value.isBusy) {
            userProfiles.retry()
        }
    }

    fun requestSignIn(externalAuthTrigger: ((onResult: (SignInResult) -> Unit) -> Unit)? = null) {
        stateHolder.requestSignIn(externalAuthTrigger)
    }

    fun simulateDevSignIn(user: AuthUser = AuthUser("op_dev_01", "Dev Operator")) {
        stateHolder.simulateDevSignIn(user)
        if (state.value.isDevelopmentSession) userProfiles.clear()
    }

    fun simulateDevSignOut() {
        stateHolder.simulateDevSignOut()
        if (!state.value.isAuthenticated) userProfiles.clear()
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
