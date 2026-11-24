package com.example.containment.ui

import com.example.containment.ui.auth.GoogleAuthSession
import com.example.containment.ui.auth.GoogleTokenResult
import com.example.containment.ui.auth.UserProfileStatus
import com.example.containment.ui.auth.UserProfileStore
import com.example.containment.ui.auth.UserProfileSync
import com.example.containment.ui.auth.profileFields
import com.example.containment.ui.screens.AuthUser
import com.example.containment.ui.screens.TitleLobbyViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class UserProfileSyncTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    private val sync = UserProfileSync(scope)
    private val user = AuthUser("test-user", "Operator", "not-uploaded@example.invalid")

    @After fun tearDown() { scope.cancel() }

    @Test fun pendingWriteIsNotReportedAsSavedAndRetryIsDeduplicated() = runBlocking {
        val store = FakeStore().apply { gate = CompletableDeferred() }
        sync.bind(user, store)
        assertEquals(UserProfileStatus.Saving, sync.status.value)
        sync.retry()
        assertEquals(1, store.calls)
        store.gate!!.complete(Unit)
        assertEquals(UserProfileStatus.Saved, sync.status.value)
    }

    @Test fun failedWriteCanRetryWithoutChangingUser() {
        val store = FakeStore().apply { fails = true }
        sync.bind(user, store)
        assertEquals(UserProfileStatus.Unconfirmed, sync.status.value)
        store.fails = false
        sync.retry()
        assertEquals(UserProfileStatus.Saved, sync.status.value)
        assertEquals(listOf(user.uid, user.uid), store.users.map { it.uid })
    }

    @Test fun offlineWriteTimesOutAndRemainsRetryable() = runBlocking {
        val limitedSync = UserProfileSync(scope, serverTimeoutMillis = 1L)
        val store = FakeStore().apply { gate = CompletableDeferred() }
        limitedSync.bind(user, store)
        withTimeout(2_000L) {
            limitedSync.status.first { it == UserProfileStatus.Unconfirmed }
        }
        store.gate = null
        limitedSync.retry()
        assertEquals(UserProfileStatus.Saved, limitedSync.status.value)
        assertEquals(2, store.calls)
    }

    @Test fun logoutDiscardsLateCompletion() = runBlocking {
        val store = FakeStore().apply { gate = CompletableDeferred(); ignoreCancellation = true }
        sync.bind(user, store)
        sync.clear()
        store.gate!!.complete(Unit)
        assertEquals(UserProfileStatus.Idle, sync.status.value)
        sync.retry()
        assertEquals(1, store.calls)
    }

    @Test fun oldAccountFailureCannotReplaceNewAccountSuccess() = runBlocking {
        val old = FakeStore().apply { gate = CompletableDeferred(); ignoreCancellation = true; fails = true }
        sync.bind(user, old)
        val next = FakeStore()
        sync.bind(AuthUser("another-user"), next)
        assertEquals(UserProfileStatus.Saved, sync.status.value)
        old.gate!!.complete(Unit)
        assertEquals(UserProfileStatus.Saved, sync.status.value)
        assertEquals("another-user", next.users.single().uid)
    }

    @Test fun profilePatchPreservesExistingFactsAndMissingName() {
        val existing = mutableMapOf<String, Any>(
            "permanent_facts" to mapOf("weather_clue" to true),
            "display_name" to "Existing name",
        )
        existing.putAll(AuthUser(user.uid).profileFields())
        assertEquals("Existing name", existing["display_name"])
        assertEquals(mapOf("weather_clue" to true), existing["permanent_facts"])
        existing.putAll(user.profileFields())
        assertEquals("Operator", existing["display_name"])
        assertEquals(user.uid, existing["user_id"])
        assertFalse(existing.containsKey("email"))
    }

    @Test fun authenticatedUserReachesLobbyEvenWhenProfileWriteFailsAndCanRetry() {
        val model = TitleLobbyViewModel(externalScope = scope)
        val store = FakeStore().apply { fails = true }
        val session = FakeSession(user)
        model.requestGoogleSignIn(session, store) { it(GoogleTokenResult.Token("test-token")) }
        assertEquals(user, model.state.value.authUser)
        assertEquals(UserProfileStatus.Unconfirmed, model.userProfileStatus.value)
        model.consumePendingNavigation { true }
        store.fails = false
        model.retryUserProfile()
        assertEquals(UserProfileStatus.Saved, model.userProfileStatus.value)
        assertFalse(model.state.value.canUseLocalSave)
    }

    @Test fun restoredSessionSyncsOnceAndLogoutClearsProfileStatus() {
        val model = TitleLobbyViewModel(externalScope = scope)
        val store = FakeStore()
        val session = FakeSession(user)
        model.restoreGoogleSession(session, store)
        model.restoreGoogleSession(session, store)
        assertEquals(1, store.calls)
        assertEquals(UserProfileStatus.Saved, model.userProfileStatus.value)
        model.consumePendingNavigation { true }
        model.requestGoogleSignOut(session)
        assertEquals(UserProfileStatus.Idle, model.userProfileStatus.value)
        assertNull(model.state.value.authUser)
    }

    @Test fun developmentSessionNeverStartsProfileSync() {
        val model = TitleLobbyViewModel(externalScope = scope)
        model.simulateDevSignIn()
        model.consumePendingNavigation { true }
        model.retryUserProfile()
        assertEquals(UserProfileStatus.Idle, model.userProfileStatus.value)
    }

    private class FakeStore : UserProfileStore {
        val users = mutableListOf<AuthUser>()
        val calls get() = users.size
        var fails = false
        var gate: CompletableDeferred<Unit>? = null
        var ignoreCancellation = false

        override suspend fun upsert(user: AuthUser) {
            users += user
            if (ignoreCancellation) withContext(NonCancellable) { gate?.await() }
            else gate?.await()
            if (fails) error("private-provider-detail")
        }
    }

    private class FakeSession(private val user: AuthUser) : GoogleAuthSession {
        override fun currentUser() = user
        override suspend fun signIn(idToken: String) = user
        override suspend fun signOut() = true
    }
}
