package com.example.containment.ui

import com.example.containment.navigation.Routes
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressResetResult
import com.example.containment.story.ProgressStorage
import com.example.containment.story.RunProgress
import com.example.containment.ui.auth.GoogleAuthSession
import com.example.containment.ui.auth.GoogleTokenResult
import com.example.containment.ui.screens.AuthUser
import com.example.containment.ui.screens.LobbyActionStatus
import com.example.containment.ui.screens.SignInResult
import com.example.containment.ui.screens.SignInStatus
import com.example.containment.ui.screens.TitleLobbyStateHolder
import com.example.containment.ui.screens.TitleLobbyViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class GoogleAuthenticationTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    private val session = FakeSession()
    private val model = TitleLobbyViewModel(externalScope = scope)

    @After fun tearDown() { scope.cancel() }

    @Test fun successfulExchangeUsesAuthenticatedUidAndBlocksUnboundSave() {
        model.requestGoogleSignIn(session) { it(GoogleTokenResult.Token("test-token")) }
        assertEquals("firebase-user", model.state.value.authUser?.uid)
        assertEquals(Routes.LOBBY, model.state.value.pendingNavigationRoute)
        assertFalse(model.state.value.canUseLocalSave)
        assertEquals(1, session.signInCalls)
    }

    @Test fun missingConfigurationDoesNotExchangeTokenAndCanRetry() {
        model.requestGoogleSignIn(session) { it(GoogleTokenResult.Error("Not configured")) }
        assertTrue(model.state.value.signInStatus is SignInStatus.Error)
        assertEquals(0, session.signInCalls)
        model.requestGoogleSignIn(session) { it(GoogleTokenResult.Token("test-token")) }
        assertNotNull(model.state.value.authUser)
    }

    @Test fun cancelledPickerAllowsRetry() {
        model.requestGoogleSignIn(session) { it(GoogleTokenResult.Canceled) }
        assertEquals(SignInStatus.Canceled, model.state.value.signInStatus)
        model.requestGoogleSignIn(session) { it(GoogleTokenResult.Token("test-token")) }
        assertNotNull(model.state.value.authUser)
    }

    @Test fun exchangeFailureDoesNotExposeProviderException() {
        session.failSignIn = true
        model.requestGoogleSignIn(session) { it(GoogleTokenResult.Token("test-token")) }
        assertNull(model.state.value.authUser)
        val error = model.state.value.signInStatus as SignInStatus.Error
        assertFalse(error.message.contains("provider-private-detail"))
    }

    @Test fun duplicatePickerResultAndRapidTapExchangeOnlyOnce() = runBlocking {
        session.exchangeGate = CompletableDeferred()
        var callback: ((GoogleTokenResult) -> Unit)? = null
        model.requestGoogleSignIn(session) { callback = it }
        model.requestGoogleSignIn(session) { fail("Duplicate picker opened") }
        callback!!(GoogleTokenResult.Token("test-token"))
        callback!!(GoogleTokenResult.Token("duplicate-token"))
        assertEquals(1, session.signInCalls)
        assertEquals(SignInStatus.Processing, model.state.value.signInStatus)
        session.exchangeGate!!.complete(Unit)
        assertNotNull(model.state.value.authUser)
    }

    @Test fun restoredSessionIsAppliedOnlyOnceAndDoesNotRestoreAfterSignOut() {
        session.user = AuthUser("restored")
        model.restoreGoogleSession(session)
        assertEquals("restored", model.state.value.authUser?.uid)
        model.consumePendingNavigation { true }
        model.requestGoogleSignOut(session)
        model.consumePendingNavigation { true }
        model.restoreGoogleSession(session)
        assertNull(model.state.value.authUser)
        assertEquals(1, session.restoreCalls)
    }

    @Test fun failedSignOutRetainsUserAndCanRetry() {
        session.user = AuthUser("restored")
        model.restoreGoogleSession(session)
        model.consumePendingNavigation { true }
        session.signOutSucceeds = false
        model.requestGoogleSignOut(session)
        assertEquals("restored", model.state.value.authUser?.uid)
        assertTrue(model.state.value.actionStatus is LobbyActionStatus.ActionFailed)
        session.signOutSucceeds = true
        model.requestGoogleSignOut(session)
        assertNull(model.state.value.authUser)
        assertEquals(Routes.TITLE_SIGN_IN, model.state.value.pendingNavigationRoute)
    }

    @Test fun developmentSignOutDoesNotTouchFirebaseSession() {
        model.simulateDevSignIn()
        model.consumePendingNavigation { true }
        model.requestGoogleSignOut(session)
        assertEquals(0, session.signOutCalls)
        assertNull(model.state.value.authUser)
    }

    @Test fun realSessionCannotResetOrContinueSharedSave() = runBlocking {
        val holder = TitleLobbyStateHolder()
        holder.requestSignIn { it(SignInResult.Success(AuthUser("real-user"))) }
        holder.consumePendingNavigation { true }
        holder.onNewGameClicked()
        holder.onShowResetRecoveryDialog()
        holder.performContinueRestore { _, _ -> fail("Shared save was accessed") }
        assertFalse(holder.state.value.showOverwriteDialog)
        assertFalse(holder.state.value.showResetRecoveryDialog)
        assertNull(holder.pendingNavigationRoute)
    }

    @Test fun realSessionResetDoesNotTouchExistingStorage() = runBlocking {
        val storage = object : ProgressStorage {
            override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress =
                error("Existing storage must not be accessed")
            override suspend fun readCurrent(): RunProgress = error("Existing storage must not be accessed")
            override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
                fail("Existing storage must not be overwritten")
            }
        }
        val repository = ProgressRepository(storage, dispatcher = Dispatchers.Unconfined)
        try {
            model.requestGoogleSignIn(session) { it(GoogleTokenResult.Token("test-token")) }
            model.consumePendingNavigation { true }
            assertEquals(
                ProgressResetResult.NotInitialized,
                model.stateHolder.performNewGameReset(repository, isOverwriting = true),
            )
        } finally {
            repository.close()
        }
    }

    private class FakeSession : GoogleAuthSession {
        var user: AuthUser? = null
        var signInCalls = 0
        var signOutCalls = 0
        var restoreCalls = 0
        var failSignIn = false
        var signOutSucceeds = true
        var exchangeGate: CompletableDeferred<Unit>? = null

        override fun currentUser(): AuthUser? {
            restoreCalls++
            return user
        }

        override suspend fun signIn(idToken: String): AuthUser {
            signInCalls++
            exchangeGate?.await()
            if (failSignIn) error("provider-private-detail")
            return AuthUser("firebase-user").also { user = it }
        }

        override suspend fun signOut(): Boolean {
            signOutCalls++
            if (signOutSucceeds) user = null
            return signOutSucceeds
        }
    }
}
