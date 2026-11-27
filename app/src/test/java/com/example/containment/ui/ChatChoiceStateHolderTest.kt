package com.example.containment.ui

import com.example.containment.story.ChoiceId
import com.example.containment.story.DialogueAccess
import com.example.containment.story.DialogueAccessRules
import com.example.containment.story.DialogueId
import com.example.containment.story.DialogueLockReason
import com.example.containment.story.InitializationState
import com.example.containment.story.ProgressData
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressStorage
import com.example.containment.story.RunCommand
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressMapping
import com.example.containment.ui.screens.ChatChoiceStateHolder
import com.example.containment.ui.screens.ProgressActionStatus
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatChoiceStateHolderTest {
    private val repositories = mutableListOf<ProgressRepository>()

    private class TestStorage : ProgressStorage {
        lateinit var disk: RunProgress
        var fail = false

        override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress {
            if (!::disk.isInitialized) {
                disk = RunProgressMapping.fromV1(
                    ProgressData(
                        tutorialCompleted = true,
                        p1Completed = false,
                        firstRecordViewed = false
                    ),
                    runId,
                    localOwnerId
                )
            }
            return disk
        }

        override suspend fun readCurrent() = disk

        override suspend fun writeData(data: RunProgress, expectedRevision: Long) {
            if (fail) throw IOException("Disk failure simulated")
            check(disk.revision == expectedRevision)
            disk = data
        }
    }

    private suspend fun readyRepository(storage: TestStorage = TestStorage()): ProgressRepository {
        return ProgressRepository(storage, dispatcher = Dispatchers.Unconfined).also {
            repositories += it
            assertTrue(it.loadInitialData() is InitializationState.Ready)
        }
    }

    @After
    fun tearDown() = runBlocking {
        repositories.forEach { it.close() }
    }

    @Test
    fun successfulChoiceSelectionSavesAndClearsPendingState() = runBlocking {
        val storage = TestStorage()
        val repository = readyRepository(storage)
        val runId = repository.runProgress.value!!.currentFacts.runId

        // Confirm intro read so D1 becomes Available
        repository.execute(RunCommand.ConfirmIntroMessageRead(runId))
        assertEquals(DialogueAccess.Available, DialogueAccessRules.status(repository.runProgress.value!!, DialogueId.D1))

        val stateHolder = ChatChoiceStateHolder(repository, runId)
        assertNull(stateHolder.pendingChoice.value)

        stateHolder.selectChoice(DialogueId.D1, ChoiceId.A)

        // Choice saved and confirmed on disk
        assertNull(stateHolder.pendingChoice.value)
        assertEquals(ChoiceId.A, storage.disk.currentFacts.record.choices[DialogueId.D1])
        assertEquals(
            DialogueAccess.Confirmed(ChoiceId.A),
            DialogueAccessRules.status(repository.runProgress.value!!, DialogueId.D1)
        )
    }

    @Test
    fun failedStoragePreservesPendingStateAndAllowsSameChoiceRetry() = runBlocking {
        val storage = TestStorage()
        val repository = readyRepository(storage)
        val runId = repository.runProgress.value!!.currentFacts.runId

        repository.execute(RunCommand.ConfirmIntroMessageRead(runId))

        val stateHolder = ChatChoiceStateHolder(repository, runId)
        storage.fail = true

        stateHolder.selectChoice(DialogueId.D1, ChoiceId.B)

        val pending = stateHolder.pendingChoice.value
        assertTrue(pending != null && pending.status is ProgressActionStatus.Failed)
        assertEquals(DialogueId.D1, pending?.dialogueId)
        assertEquals(ChoiceId.B, pending?.choiceId)
        assertNull(storage.disk.currentFacts.record.choices[DialogueId.D1])

        // Retry with storage recovered
        storage.fail = false
        stateHolder.retry()

        assertNull(stateHolder.pendingChoice.value)
        assertEquals(ChoiceId.B, storage.disk.currentFacts.record.choices[DialogueId.D1])
        assertEquals(
            DialogueAccess.Confirmed(ChoiceId.B),
            DialogueAccessRules.status(repository.runProgress.value!!, DialogueId.D1)
        )
    }

    @Test
    fun lockedDialogueChoiceIsRejected() = runBlocking {
        val storage = TestStorage()
        val repository = readyRepository(storage)
        val runId = repository.runProgress.value!!.currentFacts.runId

        // D2 is locked because D1 is not confirmed
        assertEquals(
            DialogueAccess.Locked(DialogueLockReason.D1_UNCONFIRMED),
            DialogueAccessRules.status(repository.runProgress.value!!, DialogueId.D2)
        )

        val stateHolder = ChatChoiceStateHolder(repository, runId)
        stateHolder.selectChoice(DialogueId.D2, ChoiceId.C)

        val pending = stateHolder.pendingChoice.value
        assertTrue(pending != null && pending.status is ProgressActionStatus.Failed)
        assertNull(storage.disk.currentFacts.record.choices[DialogueId.D2])
    }
}
