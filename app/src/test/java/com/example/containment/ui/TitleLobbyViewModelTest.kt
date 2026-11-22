package com.example.containment.ui

import com.example.containment.navigation.Routes
import com.example.containment.story.ProgressData
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.ProgressStorage
import com.example.containment.ui.screens.LobbyActionStatus
import com.example.containment.ui.screens.SignInResult
import com.example.containment.ui.screens.SignInStatus
import com.example.containment.ui.screens.TitleLobbyViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

class TitleLobbyViewModelTest {

    private lateinit var fakeStorage: FakeProgressStorage
    private lateinit var repository: ProgressRepository
    private lateinit var viewModel: TitleLobbyViewModel
    private lateinit var testScope: CoroutineScope

    @After
    fun tearDown() = runBlocking { repository.close() }

    @Before
    fun setUp() {
        fakeStorage = FakeProgressStorage()
        repository = ProgressRepository(fakeStorage, dispatcher = Dispatchers.Unconfined)
        testScope = CoroutineScope(Dispatchers.Unconfined)
        viewModel = TitleLobbyViewModel(externalScope = testScope)
    }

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

        delay(100.milliseconds)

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

    private class FakeProgressStorage : ProgressStorage {
        var data: ProgressData? = null
        private var disk: RunProgress? = null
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
