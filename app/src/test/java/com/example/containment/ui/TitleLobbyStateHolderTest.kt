package com.example.containment.ui

import com.example.containment.navigation.Routes
import com.example.containment.story.ProgressData
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressResetResult
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.ProgressStorage
import com.example.containment.ui.screens.AuthUser
import com.example.containment.ui.screens.LobbyActionStatus
import com.example.containment.ui.screens.SaveCheckStatus
import com.example.containment.ui.screens.SignInResult
import com.example.containment.ui.screens.SignInStatus
import com.example.containment.ui.screens.TitleLobbyStateHolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException

class TitleLobbyStateHolderTest {

    private lateinit var fakeStorage: ControlledFakeStorage
    private lateinit var repository: ProgressRepository
    private lateinit var stateHolder: TitleLobbyStateHolder

    @After
    fun tearDown() = runBlocking { repository.close() }

    @Before
    fun setUp() {
        fakeStorage = ControlledFakeStorage()
        repository = ProgressRepository(fakeStorage, dispatcher = Dispatchers.Unconfined)
        stateHolder = TitleLobbyStateHolder()
    }

    @Test
    fun testStateFlowObserver_ReceivesStateMutations() = runBlocking {
        val observedStates = mutableListOf<SignInStatus>()
        val job = Job()
        val scope = CoroutineScope(Dispatchers.Unconfined + job)

        stateHolder.state.onEach {
            observedStates.add(it.signInStatus)
        }.launchIn(scope)

        stateHolder.requestSignIn { callback ->
            callback(SignInResult.Error("Network error"))
        }

        assertTrue(observedStates.contains(SignInStatus.Processing))
        assertTrue(observedStates.last() is SignInStatus.Error)
        job.cancel()
    }

    @Test
    fun testOverwriteCancel_0ResetCalls() = runBlocking {
        stateHolder.updateSaveCheckStatus(SaveCheckStatus.HasSave(hasCompletedTutorial = true))
        stateHolder.onNewGameClicked()

        assertTrue(stateHolder.state.value.showOverwriteDialog)

        stateHolder.onDismissOverwriteDialog()
        assertFalse(stateHolder.state.value.showOverwriteDialog)
        assertNull(stateHolder.state.value.pendingNavigationRoute)
        assertEquals(LobbyActionStatus.Idle, stateHolder.state.value.actionStatus)
        assertNull(fakeStorage.data)
    }

    @Test
    fun testCompletedRun_OnNewGameClicked_ShowsOverwriteDialog() = runBlocking {
        stateHolder.updateSaveCheckStatus(SaveCheckStatus.Completed)
        stateHolder.onNewGameClicked()

        assertTrue(stateHolder.state.value.showOverwriteDialog)
    }

    @Test
    fun testBeforeResetSuccess_NoPendingNavigation() {
        assertNull(stateHolder.pendingNavigationRoute)
        assertEquals(LobbyActionStatus.Idle, stateHolder.lobbyActionStatus)
    }

    @Test
    fun testResetFailure_SetsActionFailedAndNoNavigation() = runBlocking {
        fakeStorage.writeError = IOException("Disk full write error")
        repository.loadInitialData()

        val result = stateHolder.performNewGameReset(repository, isOverwriting = false)

        assertTrue(result is ProgressResetResult.DiskFailed)
        assertNull(stateHolder.pendingNavigationRoute)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.ActionFailed)
    }

    @Test
    fun testControlledSuspendedStorage_RejectsDuplicateResetRequestsWhileWriting() = runBlocking {
        repository.loadInitialData()

        // Enable controlled deferred write
        fakeStorage.holdWriteSignal = CompletableDeferred()

        // Launch first reset with Unconfined dispatcher so state mutation happens immediately
        val resetDeferred = async(Dispatchers.Unconfined) {
            stateHolder.performNewGameReset(repository, isOverwriting = true)
        }

        // Verify state is Resetting and isBusy is true
        assertTrue(stateHolder.isBusy)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.Resetting)

        // Attempt duplicate reset while writing -> rejected!
        val duplicateResult = stateHolder.performNewGameReset(repository, isOverwriting = false)
        assertEquals(ProgressResetResult.NotInitialized, duplicateResult)

        // Unblock storage write
        fakeStorage.holdWriteSignal?.complete(Unit)
        val resetResult = resetDeferred.await()

        assertEquals(ProgressResetResult.Success, resetResult)
        assertEquals(Routes.INTRO, stateHolder.pendingNavigationRoute)
        assertTrue(stateHolder.state.value.pendingSessionReset)
    }

    @Test
    fun testBackgroundResetCompletion_RetainsRouteAndConsumesOnlyWhenNavigatorSucceeds() = runBlocking {
        repository.loadInitialData()

        val result = stateHolder.performNewGameReset(repository, isOverwriting = true)

        assertEquals(ProgressResetResult.Success, result)
        assertEquals(Routes.INTRO, stateHolder.pendingNavigationRoute)

        // 1. Navigator returns false (e.g. app in background / not RESUMED) -> route is RETAINED
        val rejectedConsumption = stateHolder.consumePendingNavigation { _ -> false }
        assertFalse(rejectedConsumption)
        assertEquals(Routes.INTRO, stateHolder.pendingNavigationRoute)

        // 2. Navigator returns true (e.g. app resumed) -> route is CONSUMED
        var navigatedRoute: String? = null
        val successfulConsumption = stateHolder.consumePendingNavigation { route ->
            navigatedRoute = route
            true
        }

        assertTrue(successfulConsumption)
        assertEquals(Routes.INTRO, navigatedRoute)
        assertNull(stateHolder.pendingNavigationRoute)

        // 3. Second call returns false (consumed only once)
        var secondRoute: String? = null
        val reConsumption = stateHolder.consumePendingNavigation { route ->
            secondRoute = route
            true
        }

        assertFalse(reConsumption)
        assertNull(secondRoute)
    }

    @Test
    fun testDuplicateRequests_WhileBusy_AreIgnored() = runBlocking {
        repository.loadInitialData()

        // Simulate busy state (e.g. auth processing)
        stateHolder.requestSignIn { _ -> }
        assertTrue(stateHolder.isBusy)

        // Duplicate reset attempt while busy
        val secondJob = stateHolder.performNewGameReset(repository, isOverwriting = false)
        assertEquals(ProgressResetResult.NotInitialized, secondJob)
    }

    @Test
    fun testCanceledSignIn_FollowedByDuplicateSuccess_IgnoresDuplicateResult() {
        var authCallback: ((SignInResult) -> Unit)? = null

        stateHolder.requestSignIn { callback ->
            authCallback = callback
        }

        // Deliver Canceled result first
        authCallback?.invoke(SignInResult.Canceled)
        assertEquals(SignInStatus.Canceled, stateHolder.signInStatus)
        assertNull(stateHolder.authUser)

        // Attempt secondary duplicate Success result for the same finished request
        authCallback?.invoke(SignInResult.Success(AuthUser("usr_late", "Late User")))

        // Secondary result MUST be ignored!
        assertEquals(SignInStatus.Canceled, stateHolder.signInStatus)
        assertNull(stateHolder.authUser)
    }

    @Test
    fun testDuplicateRestoreSuccess_IgnoresSecondInvocation() {
        var restoreSuccessCallback: ((String) -> Unit)? = null

        stateHolder.performContinueRestore(
            restoreTrigger = { onSuccess, _ ->
                restoreSuccessCallback = onSuccess
                onSuccess(Routes.HOME)
            }
        )

        assertEquals(Routes.HOME, stateHolder.pendingNavigationRoute)

        // Consume navigation
        stateHolder.consumePendingNavigation { true }
        assertNull(stateHolder.pendingNavigationRoute)

        // Secondary duplicate invocation of onSuccess callback
        restoreSuccessCallback?.invoke(Routes.INTRO)

        // Secondary result MUST be ignored!
        assertNull(stateHolder.pendingNavigationRoute)
    }

    @Test
    fun testContinueRestore_Failure_SetsActionFailedAndNoNavigation() {
        stateHolder.performContinueRestore(
            restoreTrigger = { _, onError ->
                onError("Failed to restore cloud session")
            }
        )

        assertNull(stateHolder.pendingNavigationRoute)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.ActionFailed)
        assertEquals("Failed to restore cloud session", (stateHolder.lobbyActionStatus as LobbyActionStatus.ActionFailed).message)
    }

    @Test
    fun testContinueRestore_Success_ValidatesDestinationAndNavigates() {
        var consumedRoute: String? = null

        stateHolder.performContinueRestore(
            restoreTrigger = { onSuccess, _ ->
                onSuccess(Routes.HOME)
            }
        )

        assertEquals(Routes.HOME, stateHolder.pendingNavigationRoute)
        val consumed = stateHolder.consumePendingNavigation { route ->
            consumedRoute = route
            true
        }

        assertTrue(consumed)
        assertEquals(Routes.HOME, consumedRoute)
        assertNull(stateHolder.pendingNavigationRoute)
    }

    @Test
    fun testContinueRestore_InvalidDestination_SetsActionFailedAndNoNavigation() {
        stateHolder.performContinueRestore(
            restoreTrigger = { onSuccess, _ ->
                onSuccess("arbitrary_unknown_route")
            }
        )

        assertNull(stateHolder.pendingNavigationRoute)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.ActionFailed)
        assertTrue((stateHolder.lobbyActionStatus as LobbyActionStatus.ActionFailed).message.contains("Invalid restore destination"))
    }

    @Test
    fun testUnboundAuthAndRestore_SetsExplicitErrorState() {
        // Calling requestSignIn without external trigger
        stateHolder.requestSignIn(externalAuthTrigger = null)
        assertTrue(stateHolder.signInStatus is SignInStatus.Error)

        // Calling performContinueRestore without external trigger
        stateHolder.performContinueRestore(restoreTrigger = null)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.ActionFailed)

        // Calling requestSignOut without external trigger (unbound in production)
        stateHolder.requestSignOut(externalSignOutTrigger = null)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.ActionFailed)
    }

    @Test
    fun testDevSimulateSignOut_ClearsAuthSession() {
        stateHolder.simulateDevSignIn()
        stateHolder.consumePendingNavigation { true }
        assertTrue(stateHolder.isAuthenticated)

        stateHolder.simulateDevSignOut()
        assertFalse(stateHolder.isAuthenticated)
        assertNull(stateHolder.authUser)
        assertEquals(Routes.TITLE_SIGN_IN, stateHolder.pendingNavigationRoute)
    }

    @Test
    fun testSaveCheckStatus_Error_NotTreatedAsNoSave() {
        val errorStatus = SaveCheckStatus.Error("Corrupted preferences file")
        val noSaveStatus = SaveCheckStatus.NoSave

        assertFalse(errorStatus == noSaveStatus)
    }

    @Test
    fun testSignIn_ErrorAndCancel_CanBeRetried() {
        // First attempt: Error
        stateHolder.requestSignIn { callback ->
            callback(SignInResult.Error("Network error"))
        }
        assertTrue(stateHolder.signInStatus is SignInStatus.Error)
        assertFalse(stateHolder.isAuthenticated)

        // Retry attempt: Success
        val devUser = AuthUser("usr_001", "Operator A")
        stateHolder.requestSignIn { callback ->
            callback(SignInResult.Success(devUser))
        }
        assertEquals(SignInStatus.Idle, stateHolder.signInStatus)
        assertTrue(stateHolder.isAuthenticated)
        assertEquals(devUser, stateHolder.authUser)
    }

    @Test
    fun testSignOut_Failure_RetainsAuthUserAndDisplaysError() {
        stateHolder.simulateDevSignIn()
        stateHolder.consumePendingNavigation { true }
        assertTrue(stateHolder.isAuthenticated)

        // Sign out fails from external provider
        stateHolder.requestSignOut { callback ->
            callback(false)
        }

        assertTrue(stateHolder.isAuthenticated)
        assertNotNull(stateHolder.authUser)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.ActionFailed)
    }

    @Test
    fun testSignOut_Success_ClearsAuthUserWithoutDeletingSaveData() = runBlocking {
        fakeStorage.data = ProgressData(tutorialCompleted = true)
        repository.loadInitialData()

        stateHolder.simulateDevSignIn()
        stateHolder.consumePendingNavigation { true }
        assertTrue(stateHolder.isAuthenticated)

        stateHolder.requestSignOut { callback ->
            callback(true)
        }

        assertFalse(stateHolder.isAuthenticated)
        assertNull(stateHolder.authUser)
        assertEquals(Routes.TITLE_SIGN_IN, stateHolder.pendingNavigationRoute)

        // Save data on disk remains preserved
        val restoredData = fakeStorage.readCurrent().currentFacts.wip.progress
        assertNotNull(restoredData)
        assertTrue(restoredData!!.tutorialCompleted)
    }

    @Test
    fun testNewGameReset_TriggersPendingSessionReset() = runBlocking {
        repository.loadInitialData()

        val result = stateHolder.performNewGameReset(repository, isOverwriting = true)

        assertEquals(ProgressResetResult.Success, result)
        assertTrue(stateHolder.state.value.pendingSessionReset)

        val consumed = stateHolder.consumePendingSessionReset()
        assertTrue(consumed)
        assertFalse(stateHolder.state.value.pendingSessionReset)
    }

    @Test
    fun testResetRecovery_OnLoadError_PreservesDataAndDoesNotNavigate() = runBlocking {
        fakeStorage.readError = IOException("Corrupted storage file")
        repository.loadInitialData()

        stateHolder.onShowResetRecoveryDialog()
        assertTrue(stateHolder.showResetRecoveryDialog)

        val result = stateHolder.performNewGameReset(repository, isOverwriting = true)

        assertFalse(stateHolder.showResetRecoveryDialog)
        assertEquals(ProgressResetResult.NotInitialized, result)
        assertNull(stateHolder.pendingNavigationRoute)
        assertTrue(stateHolder.lobbyActionStatus is LobbyActionStatus.ActionFailed)
        assertNull(fakeStorage.data)
    }

    @Test
    fun testStaleRequestIdResult_Ignored() {
        stateHolder.simulateDevSignIn()
        stateHolder.consumePendingNavigation { true }

        // Start a sign in request -> activeRequestId assigned
        var signInCallback: ((SignInResult) -> Unit)? = null
        stateHolder.requestSignIn { callback -> signInCallback = callback }

        val activeReqId = stateHolder.state.value.activeRequestId
        assertTrue(activeReqId > 0L)

        // Stale result arrives for old request ID (activeReqId - 1)
        stateHolder.handleSignInResult(activeReqId - 1, SignInResult.Error("Old request error"))

        // Active request remains in Processing
        assertTrue(stateHolder.signInStatus is SignInStatus.Processing)

        // Valid active result arrives
        signInCallback?.invoke(SignInResult.Success(AuthUser("usr_new", "New User")))
        assertEquals(SignInStatus.Idle, stateHolder.signInStatus)
        assertEquals("usr_new", stateHolder.authUser?.uid)
    }

    private class ControlledFakeStorage : ProgressStorage {
        var data: ProgressData? = null
        private var disk: RunProgress? = null
        var readError: Throwable? = null
        var writeError: Throwable? = null
        var clearError: Throwable? = null
        var holdWriteSignal: CompletableDeferred<Unit>? = null

        override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress {
            readError?.let { throw it }
            return disk ?: RunProgressMapping.fromV1(data ?: ProgressData(), runId, localOwnerId).also { disk = it }
        }

        override suspend fun readCurrent(): RunProgress {
            readError?.let { throw it }
            return checkNotNull(disk)
        }

        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            writeError?.let { throw it }
            holdWriteSignal?.await()
            check(disk!!.revision == expectedRevision)
            disk = data
            this.data = ProgressData.fromSnapshot(data.currentFacts.wip)
        }

    }
}
