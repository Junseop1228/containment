package com.example.containment.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.navigation.Routes
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.save.SaveSession
import com.example.containment.story.CompletedRun
import com.example.containment.story.CurrentRun
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.EndingResult
import com.example.containment.story.EndingRules
import com.example.containment.story.FinalChoice
import com.example.containment.story.HistoricalRunFixtures
import com.example.containment.story.ProgressData
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressStorage
import com.example.containment.story.RunEvidence
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressCodec
import com.example.containment.story.RunProgressMapping
import com.example.containment.ui.auth.GoogleAuthSession
import com.example.containment.ui.screens.AuthUser
import com.example.containment.ui.screens.LobbyActionStatus
import com.example.containment.ui.screens.SaveCheckStatus
import com.example.containment.ui.screens.SignInResult
import com.example.containment.ui.screens.SignInStatus
import com.example.containment.ui.screens.TitleLobbyViewModel
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class TitleLobbyViewModelTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val testTimeout: Timeout = Timeout.seconds(30)

    private var accountSaves: AccountLocalSaves? = null
    private lateinit var fakeStorage: FakeProgressStorage
    private lateinit var repository: ProgressRepository
    private lateinit var viewModel: TitleLobbyViewModel
    private lateinit var testScope: CoroutineScope

    @After
    fun tearDown() = runBlocking {
        withTimeout(5000) {
            testScope.cancel()
            accountSaves?.close()
            repository.close()
        }
    }

    @Before
    fun setUp() {
        fakeStorage = FakeProgressStorage()
        repository = ProgressRepository(fakeStorage, dispatcher = Dispatchers.Unconfined)
        testScope = CoroutineScope(Dispatchers.Unconfined)
        viewModel = TitleLobbyViewModel(externalScope = testScope)
    }

    private fun slotOf(uid: String): String =
        MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    @Test
    fun testViewModelStateFlow_ObservesEmissions() = runBlocking {
        val observedStates = mutableListOf<SignInStatus>()
        val job = Job()
        val scope = CoroutineScope(Dispatchers.Unconfined + job)

        viewModel.state.onEach {
            observedStates.add(it.signInStatus)
        }.launchIn(scope)

        viewModel.requestSignIn { callback ->
            callback(SignInResult.Error("Network error"))
        }

        assertTrue(observedStates.contains(SignInStatus.Processing))
        assertTrue(observedStates.last() is SignInStatus.Error)
        job.cancel()
    }

    @Test
    fun testViewModel_PerformNewGameReset_ExecutesInViewModelScopeAndSetsPendingSessionReset() = runBlocking {
        repository.loadInitialData()

        viewModel.performNewGameReset(
            repository = repository,
            isOverwriting = true
        )

        assertEquals(Routes.INTRO, viewModel.state.value.pendingNavigationRoute)
        assertTrue(viewModel.state.value.pendingSessionReset)

        val consumed = viewModel.consumePendingSessionReset()
        assertTrue(consumed)
    }

    @Test
    fun testViewModel_PerformContinueRestore_RejectsInvalidRoute() {
        viewModel.performContinueRestore(
            restoreTrigger = { onSuccess, _ ->
                onSuccess("unknown_invalid_route")
            }
        )

        assertNull(viewModel.state.value.pendingNavigationRoute)
        assertTrue(viewModel.state.value.actionStatus is LobbyActionStatus.ActionFailed)
        assertTrue((viewModel.state.value.actionStatus as LobbyActionStatus.ActionFailed).message.contains("Invalid restore destination"))
    }

    @Test
    fun testViewModel_SignOutFailure_RetainsAuthUser() {
        viewModel.simulateDevSignIn()
        viewModel.consumePendingNavigation { true }
        assertTrue(viewModel.state.value.isAuthenticated)

        viewModel.requestSignOut { callback ->
            callback(false)
        }

        assertTrue(viewModel.state.value.isAuthenticated)
        assertNotNull(viewModel.state.value.authUser)
        assertTrue(viewModel.state.value.actionStatus is LobbyActionStatus.ActionFailed)
    }

    @Test
    fun testViewModel_ContinueLocalGame_OnCompletedRun_WithNormalUid_DoesNotNavigateOrChangeRunId() = runBlocking {
        val dir = tempFolder.newFolder("continue_normal_test")

        val original = HistoricalRunFixtures.active()
        val terminal = original.currentFacts.copy(
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
            finalChoice = FinalChoice.RESET,
        )
        val ending = EndingRules.evaluate(terminal.endingInput()) as EndingResult.Determined
        val completedRun = CompletedRun(terminal, ending.score, ending.ending, 1000L)
        val completedProgress = RunProgress(
            owner = original.owner,
            current = CurrentRun.Completed(terminal.runId),
            completedRuns = mapOf(terminal.runId to completedRun)
        )

        val uid = "norm_uid_01"
        val slot = slotOf(uid)
        val accountFile = File(dir, "account_$slot.preferences_pb")
        val initJob = Job()
        val initStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + initJob),
            produceFile = { accountFile }
        )
        DataStoreProgressStorage(initStore).installIfEmpty(completedProgress)
        initJob.cancelAndJoin()

        val saves = AccountLocalSaves(dir)
        val fakeSession = FakeNormalAuthSession(uid)
        accountSaves = saves
        viewModel.connectLocalSaves(saves, fakeSession)

        viewModel.requestSignIn { complete ->
            complete(SignInResult.Success(fakeSession.user))
        }

        val ready = awaitReady(saves, uid)

        viewModel.consumePendingNavigation { true } // Clear sign-in "lobby" navigation

        // Simulate the lobby still showing the previous active-save status.
        viewModel.stateHolder.updateSaveCheckStatus(SaveCheckStatus.HasSave())
        assertTrue(viewModel.state.value.canContinue)
        viewModel.continueLocalGame(ready)
        assertTrue(viewModel.state.value.actionStatus is LobbyActionStatus.ActionFailed)

        // Verify: no navigation route, runId unchanged, current is still Completed
        assertNull(viewModel.state.value.pendingNavigationRoute)
        assertEquals(terminal.runId, ready.repository.runProgress.value!!.currentFacts.runId)
        assertTrue(ready.repository.runProgress.value!!.current is CurrentRun.Completed)

    }

    @Test
    fun testViewModel_StartLocalGame_OnCompletedRun_WithNormalUid_GatedWrite_NavigatesOnlyAfterSuccessAndPreservesHistory() = runBlocking {
        val dir = tempFolder.newFolder("start_gated_test")

        val original = HistoricalRunFixtures.active()
        val terminal = original.currentFacts.copy(
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
            finalChoice = FinalChoice.RESET,
        )
        val ending = EndingRules.evaluate(terminal.endingInput()) as EndingResult.Determined
        val completedRun = CompletedRun(terminal, ending.score, ending.ending, 1000L)
        val completedProgress = RunProgress(
            owner = original.owner,
            current = CurrentRun.Completed(terminal.runId),
            completedRuns = mapOf(terminal.runId to completedRun)
        )

        val uid = "norm_uid_02"
        val slot = slotOf(uid)
        val accountFile = File(dir, "account_$slot.preferences_pb")
        val initJob = Job()
        val initStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + initJob),
            produceFile = { accountFile }
        )
        DataStoreProgressStorage(initStore).installIfEmpty(completedProgress)
        initJob.cancelAndJoin()

        val controllableStores = mutableMapOf<String, ControllableDataStore>()

        val saves = AccountLocalSaves(dir, storageFactory = { file, scope ->
            val delegate = PreferenceDataStoreFactory.create(
                scope = scope
            ) { file }
            val cStore = ControllableDataStore(delegate)
            controllableStores[file.name] = cStore
            DataStoreProgressStorage(cStore)
        })

        val fakeSession = FakeNormalAuthSession(uid)
        accountSaves = saves
        viewModel.connectLocalSaves(saves, fakeSession)

        viewModel.requestSignIn { complete ->
            complete(SignInResult.Success(fakeSession.user))
        }

        val ready = awaitReady(saves, uid)

        viewModel.consumePendingNavigation { true }

        val targetStore = controllableStores["account_$slot.preferences_pb"]!!

        val gate = WriteGate()
        targetStore.writeGate = gate
        try {
            viewModel.startLocalGame(ready, overwriting = true)
            withTimeout(5000) { gate.entered.await() }
            assertTrue(viewModel.state.value.actionStatus is LobbyActionStatus.Resetting)
            assertNull(viewModel.state.value.pendingNavigationRoute)
        } finally {
            gate.release.complete(Unit)
        }

        // Await until navigation route is emitted
        val finalRoute = withTimeout(5000) {
            viewModel.state.map { it.pendingNavigationRoute }.first { it != null }
        }

        // Verify AFTER write succeeds: navigates to INTRO, current is Active, completed history preserved
        assertEquals(Routes.INTRO, finalRoute)
        val newRunProgress = ready.repository.runProgress.value
        assertNotNull(newRunProgress)
        assertTrue(newRunProgress!!.current is CurrentRun.Active)
        assertEquals(1, newRunProgress.completedRuns.size)
        assertTrue(newRunProgress.completedRuns.containsKey(terminal.runId))

    }

    @Test
    fun testViewModel_StartLocalGame_OnCompletedRun_WithNormalUid_WriteFailure_DoesNotNavigateAndPreservesHistory() = runBlocking {
        val dir = tempFolder.newFolder("start_fail_test")

        val original = HistoricalRunFixtures.active()
        val terminal = original.currentFacts.copy(
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
            finalChoice = FinalChoice.RESET,
        )
        val ending = EndingRules.evaluate(terminal.endingInput()) as EndingResult.Determined
        val completedRun = CompletedRun(terminal, ending.score, ending.ending, 1000L)
        val completedProgress = RunProgress(
            owner = original.owner,
            current = CurrentRun.Completed(terminal.runId),
            completedRuns = mapOf(terminal.runId to completedRun)
        )

        val uid = "norm_uid_03"
        val slot = slotOf(uid)
        val accountFile = File(dir, "account_$slot.preferences_pb")
        val initJob = Job()
        val initStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + initJob),
            produceFile = { accountFile }
        )
        DataStoreProgressStorage(initStore).installIfEmpty(completedProgress)
        initJob.cancelAndJoin()

        val controllableStores = mutableMapOf<String, ControllableDataStore>()

        val saves = AccountLocalSaves(dir, storageFactory = { file, scope ->
            val delegate = PreferenceDataStoreFactory.create(
                scope = scope
            ) { file }
            val cStore = ControllableDataStore(delegate)
            controllableStores[file.name] = cStore
            DataStoreProgressStorage(cStore)
        })

        val fakeSession = FakeNormalAuthSession(uid)
        accountSaves = saves
        viewModel.connectLocalSaves(saves, fakeSession)

        viewModel.requestSignIn { complete ->
            complete(SignInResult.Success(fakeSession.user))
        }

        val ready = awaitReady(saves, uid)

        viewModel.consumePendingNavigation { true }

        val targetStore = controllableStores["account_$slot.preferences_pb"]!!

        // Configure write failure
        val writeFailure = IOException("Disk write failure test")
        targetStore.failWrite = writeFailure

        // Invoke startLocalGame
        viewModel.startLocalGame(ready, overwriting = true)

        // Await until actionStatus transitions to ActionFailed
        withTimeout(5000) {
            viewModel.state.map { it.actionStatus }.first { it is LobbyActionStatus.ActionFailed }
        }

        // Verify: route is NULL, actionStatus is ActionFailed, and disk/memory completion history is intact
        assertNull(viewModel.state.value.pendingNavigationRoute)
        assertTrue(viewModel.state.value.actionStatus is LobbyActionStatus.ActionFailed)
        assertTrue(ready.repository.runProgress.value!!.current is CurrentRun.Completed)
        assertEquals(1, ready.repository.runProgress.value!!.completedRuns.size)
        assertEquals(LobbyActionStatus.ActionFailed(writeFailure.message!!), viewModel.state.value.actionStatus)
        val persisted = withTimeout(5000) { DataStoreProgressStorage(targetStore).readCurrent() }
        assertArrayEquals(RunProgressCodec.encode(completedProgress), RunProgressCodec.encode(persisted))

    }

    private suspend fun awaitReady(saves: AccountLocalSaves, uid: String): AccountSaveState.Ready =
        withTimeout(5000) {
            saves.state.combine(viewModel.state) { save, lobby ->
                (save as? AccountSaveState.Ready)?.takeIf {
                    it.session == SaveSession(uid, development = false) &&
                        lobby.canUseLocalSave && viewModel.isCurrent(it)
                }
            }.first { it != null }!!
        }

    private class WriteGate {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
    }

    private class FakeNormalAuthSession(uid: String) : GoogleAuthSession {
        val user = AuthUser(uid, "Operator $uid")
        override fun currentUser(): AuthUser = user
        override suspend fun signIn(idToken: String): AuthUser = user
        override suspend fun signOut(): Boolean = true
    }

    private class ControllableDataStore(
        private val delegate: DataStore<Preferences>
    ) : DataStore<Preferences> {
        var writeGate: WriteGate? = null
        var failWrite: Throwable? = null

        override val data: Flow<Preferences>
            get() = delegate.data

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            failWrite?.let {
                failWrite = null
                throw it
            }
            writeGate?.let { gate ->
                writeGate = null
                gate.entered.complete(Unit)
                withTimeout(5000) { gate.release.await() }
            }
            return delegate.updateData(transform)
        }
    }

    private class FakeProgressStorage : ProgressStorage {
        var data: ProgressData? = null
        var disk: RunProgress? = null
        var readError: Throwable? = null
        var writeError: Throwable? = null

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
            check(disk!!.revision == expectedRevision)
            disk = data
            this.data = ProgressData.fromSnapshot(data.currentFacts.wip)
        }
    }
}
