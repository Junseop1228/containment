package com.example.containment.ui

import com.example.containment.save.FirestoreEndingStatsProvider
import com.example.containment.story.EndingId
import com.example.containment.story.EndingStatsFeedResult
import com.example.containment.ui.ending.EndingStatsState
import com.example.containment.ui.ending.EndingStatsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndingStatsViewModelTest {

    private fun testViewModel(
        providerFetcher: (suspend (FirestoreEndingStatsProvider) -> EndingStatsFeedResult)? = null
    ): EndingStatsViewModel {
        return EndingStatsViewModel(
            externalScope = CoroutineScope(Dispatchers.Unconfined),
            providerFetcher = providerFetcher
        )
    }

    @Test
    fun testUnconnected_whenDevSessionOrNoAccount() {
        val viewModel = testViewModel()
        val dummyProvider = FirestoreEndingStatsProvider { null }

        // Dev session -> Unconnected
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = true)
        assertEquals(EndingStatsState.Unconnected, viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = false))

        // Null UID -> Unconnected
        viewModel.loadStatsIfNeeded(dummyProvider, null, isDevSession = false)
        assertEquals(EndingStatsState.Unconnected, viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = false))
    }

    @Test
    fun testAvailable_calculatesStatsCorrectly() = runBlocking {
        var providerCallCount = 0
        val counts = mapOf(EndingId.CLEAN_SLATE to 10L, EndingId.TAKEOVER to 5L)
        val viewModel = testViewModel(providerFetcher = {
            providerCallCount++
            EndingStatsFeedResult.Available(counts)
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        assertEquals(1, providerCallCount)
        val state = viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true)
        assertTrue(state is EndingStatsState.Success)
        val success = state as EndingStatsState.Success
        assertEquals(10L, success.playerCount)
        assertEquals(15L, success.totalDiscoveries)
        assertEquals(66.6666, success.percentage, 0.01)

        // Deduplication: calling again does not re-fetch
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)
        assertEquals(1, providerCallCount)
    }

    @Test
    fun testNoDiscoveries_mapsToNoDiscoveriesState() = runBlocking {
        val viewModel = testViewModel(providerFetcher = {
            EndingStatsFeedResult.NoDiscoveries
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        val state = viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true)
        assertEquals(EndingStatsState.NoDiscoveries, state)
    }

    @Test
    fun testUnavailable_mapsToUnavailableState() = runBlocking {
        val viewModel = testViewModel(providerFetcher = {
            EndingStatsFeedResult.Unavailable
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        val state = viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true)
        assertEquals(EndingStatsState.Unavailable, state)
    }

    @Test
    fun testFailed_mapsToError_andRetrySucceeds() = runBlocking {
        var attempt = 0
        val viewModel = testViewModel(providerFetcher = {
            attempt++
            if (attempt == 1) {
                EndingStatsFeedResult.Failed
            } else {
                EndingStatsFeedResult.Available(mapOf(EndingId.CLEAN_SLATE to 5L))
            }
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        val failedState = viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true)
        assertTrue(failedState is EndingStatsState.Error)

        // Force retry
        viewModel.retryStats(dummyProvider, "user1", isDevSession = false)

        val successState = viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true)
        assertTrue(successState is EndingStatsState.Success)
        assertEquals(5L, (successState as EndingStatsState.Success).playerCount)
    }

    @Test
    fun testConcurrentRequests_debouncesLoading() = runBlocking {
        val deferred = CompletableDeferred<EndingStatsFeedResult>()
        var calls = 0
        val viewModel = testViewModel(providerFetcher = {
            calls++
            deferred.await()
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        assertTrue(viewModel.isLoading.value)
        assertEquals(1, calls)

        // Concurrent call while loading
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)
        viewModel.retryStats(dummyProvider, "user1", isDevSession = false)

        assertEquals(1, calls) // No extra calls made

        deferred.complete(EndingStatsFeedResult.NoDiscoveries)

        assertFalse(viewModel.isLoading.value)
        assertEquals(EndingStatsState.NoDiscoveries, viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true))
    }

    @Test
    fun testAccountChange_resetsCachedStateAndCancelsPendingFetch() = runBlocking {
        val deferred = CompletableDeferred<EndingStatsFeedResult>()
        var calls = 0
        val viewModel = testViewModel(providerFetcher = {
            calls++
            deferred.await()
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        assertEquals(1, calls)

        // Account changes to user2
        viewModel.updateAccountContext("user2", isDevSession = false)

        // Cached state cleared and loading reset
        assertEquals(EndingStatsState.Unconnected, viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true))
        assertFalse(viewModel.isLoading.value)

        // Late completion for user1 is ignored
        deferred.complete(EndingStatsFeedResult.Available(mapOf(EndingId.CLEAN_SLATE to 100L)))

        assertEquals(EndingStatsState.Unconnected, viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true))
    }

    @Test
    fun testScreenExit_cancelsActiveFetchAndIgnoresLateResponse() = runBlocking {
        val deferred = CompletableDeferred<EndingStatsFeedResult>()
        var calls = 0
        val viewModel = testViewModel(providerFetcher = {
            calls++
            deferred.await()
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        assertTrue(viewModel.isLoading.value)
        assertEquals(1, calls)

        // User exits screen (onDispose -> cancelActiveFetch)
        viewModel.cancelActiveFetch()

        assertFalse(viewModel.isLoading.value)

        // Late response arrives after exit
        deferred.complete(EndingStatsFeedResult.Available(mapOf(EndingId.CLEAN_SLATE to 50L)))

        // The late result was discarded because of generation bump and cancellation
        assertEquals(null, viewModel.feedResult.value)
        assertEquals(EndingStatsState.Unconnected, viewModel.statsStateFor(EndingId.CLEAN_SLATE, isConnected = true))
    }

    @Test
    fun testCancellationException_isNotMappedToFailed() = runBlocking {
        val viewModel = testViewModel(providerFetcher = {
            throw CancellationException("Cancelled")
        })

        val dummyProvider = FirestoreEndingStatsProvider { null }
        viewModel.loadStatsIfNeeded(dummyProvider, "user1", isDevSession = false)

        // Feed result was not set to Failed
        assertEquals(null, viewModel.feedResult.value)
    }
}
