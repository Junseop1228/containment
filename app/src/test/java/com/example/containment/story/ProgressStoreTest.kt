package com.example.containment.story

import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class ProgressStoreTest {
    private val tutorial = ProgressEvent.TutorialCompleted
    private val p1 = ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT)
    private val record = ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD)
    private val message = MessageId.FIRST_UNKNOWN_MESSAGE

    @Test
    fun initialStateHasNoProgressOrPendingMessages() {
        val store = ProgressStore()
        assertEquals(ProgressState(), store.state.value.progress)
        assertTrue(store.state.value.pendingMessages.isEmpty())
        assertFalse(store.state is MutableStateFlow<*>)
    }

    @Test
    fun normalSequenceUpdatesFactsAndQueuesMessageOnlyOnRecordConfirmation() {
        val store = ProgressStore()
        assertEquals(ProgressEventResult.Applied, store.dispatch(tutorial))
        assertEquals(ProgressState(tutorialCompleted = true), store.state.value.progress)
        assertTrue(store.state.value.pendingMessages.isEmpty())

        assertEquals(ProgressEventResult.Applied, store.dispatch(p1))
        assertEquals(
            ProgressState(tutorialCompleted = true, p1Completed = true),
            store.state.value.progress,
        )
        assertTrue(store.state.value.pendingMessages.isEmpty())
        assertFalse(WipAccessRules.canAccessMessage(store.state.value.progress, message))

        assertEquals(ProgressEventResult.Applied, store.dispatch(record))
        assertEquals(ProgressState(true, true, true), store.state.value.progress)
        assertEquals(listOf(message), store.state.value.pendingMessages)
        assertTrue(WipAccessRules.canAccessMessage(store.state.value.progress, message))
    }

    @Test
    fun repeatingEachAppliedEventKeepsTheSameSnapshot() {
        val store = ProgressStore()
        for (event in listOf(tutorial, p1, record)) {
            assertEquals(ProgressEventResult.Applied, store.dispatch(event))
            val before = store.state.value
            repeat(3) {
                assertEquals(ProgressEventResult.IgnoredDuplicate, store.dispatch(event))
                assertSame(before, store.state.value)
            }
        }
        assertEquals(listOf(message), store.state.value.pendingMessages)
    }

    @Test
    fun earlyP1IsRejectedAndNeverAutomaticallyApplied() {
        val store = ProgressStore()
        val before = store.state.value
        assertEquals(
            ProgressEventResult.Rejected(
                ProgressEventResult.Prerequisite.TUTORIAL_COMPLETED,
            ),
            store.dispatch(p1),
        )
        assertSame(before, store.state.value)
        store.dispatch(tutorial)
        assertFalse(store.state.value.progress.p1Completed)
        assertEquals(ProgressEventResult.Applied, store.dispatch(p1))
    }

    @Test
    fun earlyRecordIsRejectedAtBothMissingPrerequisitesAndNotReplayed() {
        val store = ProgressStore()
        val initial = store.state.value
        assertEquals(
            ProgressEventResult.Rejected(
                ProgressEventResult.Prerequisite.TUTORIAL_COMPLETED,
            ),
            store.dispatch(record),
        )
        assertSame(initial, store.state.value)
        store.dispatch(tutorial)
        val beforeP1 = store.state.value
        assertEquals(
            ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.P1_COMPLETED),
            store.dispatch(record),
        )
        assertSame(beforeP1, store.state.value)
        store.dispatch(p1)
        assertFalse(store.state.value.progress.firstRecordViewed)
        assertTrue(store.state.value.pendingMessages.isEmpty())
        assertEquals(ProgressEventResult.Applied, store.dispatch(record))
    }

    @Test
    fun acknowledgementClearsQueueButKeepsUnlockAndDoesNotRequeueDuplicates() {
        val store = completedStore()
        val queuedSnapshot = store.state.value
        val progress = queuedSnapshot.progress
        assertTrue(store.acknowledgeMessage(message))
        assertSame(progress, store.state.value.progress)
        assertTrue(store.state.value.pendingMessages.isEmpty())
        assertTrue(WipAccessRules.canAccessMessage(progress, message))
        assertEquals(listOf(message), queuedSnapshot.pendingMessages)

        val acknowledged = store.state.value
        assertFalse(store.acknowledgeMessage(message))
        for (event in listOf(tutorial, p1, record)) {
            assertEquals(ProgressEventResult.IgnoredDuplicate, store.dispatch(event))
        }
        assertSame(acknowledged, store.state.value)
    }

    @Test
    fun acknowledgementBeforeUnlockHasNoEffect() {
        val store = ProgressStore()
        val before = store.state.value
        assertFalse(store.acknowledgeMessage(message))
        assertSame(before, store.state.value)
        assertFalse(WipAccessRules.canAccessMessage(before.progress, message))
    }

    @Test
    fun snapshotsDefensivelyCopyAndRejectExternalQueueMutation() {
        val source = arrayListOf(message)
        val snapshot = ProgressSnapshot(pendingMessages = source)
        source.clear()
        assertEquals(listOf(message), snapshot.pendingMessages)
        assertThrows(UnsupportedOperationException::class.java) {
            (snapshot.pendingMessages as MutableList<MessageId>).clear()
        }

        val store = completedStore()
        assertThrows(UnsupportedOperationException::class.java) {
            (store.state.value.pendingMessages as MutableList<MessageId>).add(message)
        }
        assertEquals(listOf(message), store.state.value.pendingMessages)
    }

    @Test
    fun simultaneousDuplicatesApplyExactlyOnceAtEveryStage() {
        val store = ProgressStore()
        for (event in listOf(tutorial, p1, record)) {
            val results = simultaneously(24) { store.dispatch(event) }
            assertEquals(1, results.count { it == ProgressEventResult.Applied })
            assertEquals(23, results.count { it == ProgressEventResult.IgnoredDuplicate })
        }
        assertEquals(ProgressState(true, true, true), store.state.value.progress)
        assertEquals(listOf(message), store.state.value.pendingMessages)
    }

    @Test
    fun simultaneousAcknowledgementsAndDuplicateRecordsCannotRequeueMessage() {
        val store = completedStore()
        val results = simultaneously(24) {
            store.dispatch(record)
            store.acknowledgeMessage(message)
        }
        assertEquals(1, results.count { it })
        assertTrue(store.state.value.pendingMessages.isEmpty())
        assertTrue(WipAccessRules.canAccessMessage(store.state.value.progress, message))
    }

    @Test
    fun stateFlowObserverReceivesCoherentProgressAndAcknowledgementSnapshots() = runBlocking {
        withTimeout(5_000) {
            val store = ProgressStore()
            val observed = Channel<ProgressSnapshot>(Channel.UNLIMITED)
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                store.state.collect { observed.send(it) }
            }
            try {
                assertEquals(ProgressState(), observed.receive().progress)
                store.dispatch(tutorial)
                assertEquals(ProgressState(tutorialCompleted = true), observed.receive().progress)
                store.dispatch(p1)
                assertEquals(ProgressState(true, true, false), observed.receive().progress)
                store.dispatch(record)
                val unlocked = observed.receive()
                assertEquals(ProgressState(true, true, true), unlocked.progress)
                assertEquals(listOf(message), unlocked.pendingMessages)
                store.acknowledgeMessage(message)
                val acknowledged = observed.receive()
                assertEquals(unlocked.progress, acknowledged.progress)
                assertTrue(acknowledged.pendingMessages.isEmpty())
            } finally {
                collector.cancel()
                observed.cancel()
            }
        }
    }

    private fun completedStore(): ProgressStore = ProgressStore().also {
        it.dispatch(tutorial)
        it.dispatch(p1)
        it.dispatch(record)
    }

    private fun <T> simultaneously(count: Int, action: () -> T): List<T> {
        val executor = Executors.newFixedThreadPool(count)
        val ready = CountDownLatch(count)
        val start = CountDownLatch(1)
        try {
            val futures = (1..count).map {
                executor.submit(Callable {
                    ready.countDown()
                    check(start.await(5, TimeUnit.SECONDS))
                    action()
                })
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            return futures.map { it.get(5, TimeUnit.SECONDS) }
        } finally {
            start.countDown()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        }
    }
}
