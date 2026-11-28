package com.example.containment.ui

import com.example.containment.story.CurrentRun
import com.example.containment.story.FinalChoice
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressStorage
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressData
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.StoredChatChoice
import com.example.containment.story.StoredRunFacts
import com.example.containment.ui.screens.FinalChoiceStateHolder
import com.example.containment.ui.screens.FinalChoiceUiStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinalChoiceStateHolderTest {

    private class FakeProgressStorage : ProgressStorage {
        var run: RunProgress? = null

        override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress {
            if (run == null) {
                val initialFacts = StoredRunFacts(
                    runId = runId,
                    tutorialCompleted = true,
                    p1Completed = true,
                    firstRecordViewed = true,
                    p2Completed = true,
                    secondRecordViewed = true,
                    p3Completed = true,
                    thirdRecordViewed = true,
                    introMessageRead = true,
                    choices = listOf(
                        StoredChatChoice("D1", "A"),
                        StoredChatChoice("D2", "A"),
                        StoredChatChoice("D3", "A"),
                        StoredChatChoice("D4", "A"),
                        StoredChatChoice("D5", "A"),
                    )
                )
                val data = RunProgressData(
                    localOwnerId = localOwnerId,
                    activeRun = initialFacts
                )
                run = RunProgressMapping.restore(data)
            }
            return run!!
        }

        override suspend fun readCurrent(): RunProgress {
            return checkNotNull(run)
        }

        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            check(run!!.revision == expectedRevision)
            run = data
        }
    }

    @Test
    fun testSelectTentativeChoiceDoesNotSaveAndCompleteOperationSavesAndCompletes() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)
        repository.loadInitialData()

        val activeFacts = repository.runProgress.value?.currentFacts
        assertTrue(activeFacts != null)
        val runId = activeFacts!!.runId

        val stateHolder = FinalChoiceStateHolder(repository, runId)

        // Step 1: Select tentative choice RESET (UI state only, no repository save)
        stateHolder.selectTentativeChoice(FinalChoice.RESET)
        assertEquals(FinalChoiceUiStatus.Selected(FinalChoice.RESET), stateHolder.status.value)
        // Verify persistent repository state has NOT saved finalChoice yet
        assertNull(repository.runProgress.value?.currentFacts?.finalChoice)

        // Step 2: Complete Choice Operation (Dispatches SelectFinal and Complete)
        val completeSuccess = stateHolder.completeChoiceOperation(FinalChoice.RESET, timestampMillis = 5000L)
        assertTrue(completeSuccess)
        assertEquals(FinalChoiceUiStatus.Completed, stateHolder.status.value)
        assertEquals(FinalChoice.RESET, repository.runProgress.value?.currentFacts?.finalChoice)
        assertTrue(repository.runProgress.value?.current is CurrentRun.Completed)

        repository.close()
    }

    @Test
    fun testTentativeChoiceSelectionAndCancellationDoesNotModifyStorage() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)
        repository.loadInitialData()

        val activeFacts = repository.runProgress.value?.currentFacts!!
        val stateHolder = FinalChoiceStateHolder(repository, activeFacts.runId)

        // Select RESET tentatively
        stateHolder.selectTentativeChoice(FinalChoice.RESET)
        assertEquals(FinalChoiceUiStatus.Selected(FinalChoice.RESET), stateHolder.status.value)
        assertNull(repository.runProgress.value?.currentFacts?.finalChoice)

        // Cancel / reset status and select RELEASE tentatively
        stateHolder.resetStatus()
        assertEquals(FinalChoiceUiStatus.Idle, stateHolder.status.value)

        stateHolder.selectTentativeChoice(FinalChoice.RELEASE)
        assertEquals(FinalChoiceUiStatus.Selected(FinalChoice.RELEASE), stateHolder.status.value)
        assertNull(repository.runProgress.value?.currentFacts?.finalChoice)

        repository.close()
    }

    @Test
    fun testIdempotencyWhenRunIsAlreadyCompleted() = runBlocking {
        val storage = FakeProgressStorage()
        val repository = ProgressRepository(storage)
        repository.loadInitialData()

        val activeFacts = repository.runProgress.value?.currentFacts!!
        val stateHolder = FinalChoiceStateHolder(repository, activeFacts.runId)

        // Complete choice operation once
        val firstResult = stateHolder.completeChoiceOperation(FinalChoice.SEAL, timestampMillis = 9000L)
        assertTrue(firstResult)
        assertEquals(FinalChoiceUiStatus.Completed, stateHolder.status.value)

        // Calling completeChoiceOperation again on the already-completed run returns true idempotently
        val secondHolder = FinalChoiceStateHolder(repository, activeFacts.runId)
        val secondResult = secondHolder.completeChoiceOperation(FinalChoice.SEAL, timestampMillis = 10000L)
        assertTrue(secondResult)
        assertEquals(FinalChoiceUiStatus.Completed, secondHolder.status.value)

        repository.close()
    }
}
