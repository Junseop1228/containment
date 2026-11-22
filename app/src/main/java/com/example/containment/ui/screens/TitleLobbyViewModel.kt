package com.example.containment.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.story.ProgressRepository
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
