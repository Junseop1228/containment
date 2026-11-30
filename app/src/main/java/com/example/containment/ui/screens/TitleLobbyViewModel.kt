package com.example.containment.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.navigation.Routes
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.save.SaveSession
import com.example.containment.story.CurrentRun
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressResetResult
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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

    private var localSaves: AccountLocalSaves? = null
    private var authSession: GoogleAuthSession? = null
    private var navigationSave: Pair<AccountSaveState.Ready, String>? = null

    private fun selectedSession(): SaveSession? = state.value.authUser?.let {
        SaveSession(it.uid, state.value.isDevelopmentSession)
    }

    fun connectLocalSaves(saves: AccountLocalSaves, auth: GoogleAuthSession) {
        if (localSaves != null) return
        localSaves = saves
        authSession = auth
        scope.launch {
            state.map { it.authUser?.let { user -> SaveSession(user.uid, it.isDevelopmentSession) } }
                .distinctUntilChanged().collect { session ->
                    if (session == selectedSession()) saves.select(session)
                }
        }
        scope.launch {
            saves.state.collect {
                val ready = it as? AccountSaveState.Ready
                stateHolder.updateReadySaveUid(ready?.takeIf(::isCurrent)?.session?.uid)
            }
        }
    }

    fun prepareLocalSave(expected: AccountSaveState, consent: Boolean = false) {
        val saves = localSaves ?: return
        val session = selectedSession() ?: return
        scope.launch {
            if (saves.state.value === expected && selectedSession() == session &&
                (session.development || authSession?.currentUser()?.uid == session.uid)
            ) {
                if (consent) {
                    val request = expected as? AccountSaveState.ConsentRequired ?: return@launch
                    saves.select(session, request)
                } else {
                    saves.select(session)
                }
            }
        }
    }

    fun isCurrent(ready: AccountSaveState.Ready): Boolean =
        localSaves?.state?.value === ready && selectedSession() == ready.session &&
            (ready.session.development || authSession?.currentUser()?.uid == ready.session.uid)

    fun startLocalGame(ready: AccountSaveState.Ready, overwriting: Boolean) {
        val runId = ready.repository.runProgress.value?.currentFacts?.runId ?: return
        scope.launch {
            val result = stateHolder.performNewGameReset(ready.repository, overwriting, runId) { isCurrent(ready) }
            if (result is ProgressResetResult.Success && isCurrent(ready)) {
                val newRun = ready.repository.runProgress.value ?: return@launch
                navigationSave = ready to newRun.currentFacts.runId
            }
        }
    }

    fun continueLocalGame(ready: AccountSaveState.Ready) {
        if (!isCurrent(ready) || !state.value.canContinue) return
        val currentRun = ready.repository.runProgress.value?.current
        if (currentRun is CurrentRun.Completed) {
            stateHolder.performContinueRestore { _, failure ->
                failure("The current run is already completed. Select New Game to start a new run.")
            }
            return
        }
        val expected = ready.repository.runProgress.value?.currentFacts?.runId ?: return
        stateHolder.performContinueRestore { success, failure ->
            scope.launch {
                try {
                    val run = ready.repository.restoreCommittedRun()
                    if (!isCurrent(ready) || run.currentFacts.runId != expected ||
                        ready.repository.runProgress.value?.currentFacts?.runId != expected
                    ) {
                        failure("The current save changed. Try again.")
                        return@launch
                    }
                    if (run.current is CurrentRun.Completed) {
                        failure("The current run is already completed. Select New Game to start a new run.")
                        return@launch
                    }
                    navigationSave = ready to expected
                    success(
                        if (run.currentFacts.wip.progress.tutorialCompleted) {
                            Routes.HOME
                        } else Routes.INTRO
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    failure("Could not verify the local save.")
                }
            }
        }
    }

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
        return stateHolder.consumePendingNavigation navigate@{ route ->
            if (localSaves != null && route != Routes.LOBBY && route != Routes.TITLE_SIGN_IN) {
                val (ready, runId) = navigationSave ?: return@navigate true
                if (!isCurrent(ready) || ready.repository.runProgress.value?.currentFacts?.runId != runId) {
                    navigationSave = null
                    return@navigate true
                }
            }
            navigator(route).also { if (it) navigationSave = null }
        }
    }

    fun consumePendingSessionReset(): Boolean {
        return stateHolder.consumePendingSessionReset()
    }
}
