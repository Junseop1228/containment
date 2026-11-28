package com.example.containment.ui

import com.example.containment.story.ChoiceId
import com.example.containment.story.DialogueAccess
import com.example.containment.story.DialogueAccessRules
import com.example.containment.story.DialogueId
import com.example.containment.story.DialogueLockReason
import com.example.containment.story.InitializationState
import com.example.containment.story.ProgressData
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressStorage
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressMapping
import com.example.containment.ui.screens.ChatChoiceStateHolder
import com.example.containment.ui.screens.DefaultDialogueUiSpecs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DialogueUiIntegrationTest {
    private val repositories = mutableListOf<ProgressRepository>()

    private class IntegrationStorage : ProgressStorage {
        lateinit var disk: RunProgress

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
            check(disk.revision == expectedRevision)
            disk = data
        }
    }

    private suspend fun readyRepository(storage: IntegrationStorage = IntegrationStorage()): ProgressRepository {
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
    fun d1ToD2SequentialUnlockingAndResponseFlow() = runBlocking {
        val storage = IntegrationStorage()
        val repository = readyRepository(storage)
        val runId = repository.runProgress.value!!.currentFacts.runId

        // 1. Initial State: D1 is locked prior to reading intro message
        assertEquals(
            DialogueAccess.Locked(DialogueLockReason.INTRO_MESSAGE_UNCONFIRMED),
            DialogueAccessRules.status(repository.runProgress.value!!, DialogueId.D1)
        )

        // 2. Read intro message -> D1 becomes Available
        repository.execute(RunCommand.ConfirmIntroMessageRead(runId))
        val runAfterIntro = repository.runProgress.value!!
        assertEquals(DialogueAccess.Available, DialogueAccessRules.status(runAfterIntro, DialogueId.D1))
        assertEquals(
            DialogueAccess.Locked(DialogueLockReason.D1_UNCONFIRMED),
            DialogueAccessRules.status(runAfterIntro, DialogueId.D2)
        )

        // 3. User selects Choice B for D1
        val stateHolder = ChatChoiceStateHolder(repository, runId)
        stateHolder.selectChoice(DialogueId.D1, ChoiceId.B)

        // D1 is confirmed on disk
        val runAfterD1 = repository.runProgress.value!!
        assertEquals(DialogueAccess.Confirmed(ChoiceId.B), DialogueAccessRules.status(runAfterD1, DialogueId.D1))
        
        // Check specs exist for D1
        val d1Spec = DefaultDialogueUiSpecs.specs[DialogueId.D1]
        assertNotNull(d1Spec)
        assertEquals("Explain what this device is first.", d1Spec?.choices?.get(ChoiceId.B))
        assertEquals(
            "I don't have the full picture either. The recovered files might tell us more.",
            d1Spec?.followUps?.get(ChoiceId.B)
        )

        // D2 is still locked because P1 and Record 1 are not completed
        assertEquals(
            DialogueAccess.Locked(DialogueLockReason.P1_INCOMPLETE),
            DialogueAccessRules.status(runAfterD1, DialogueId.D2)
        )

        // 4. Complete P1 & view Record 1
        repository.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
        repository.dispatch(runId, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))

        val runAfterP1AndRecord = repository.runProgress.value!!
        assertEquals(DialogueAccess.Available, DialogueAccessRules.status(runAfterP1AndRecord, DialogueId.D2))

        // 5. User selects Choice A for D2
        stateHolder.selectChoice(DialogueId.D2, ChoiceId.A)

        val runAfterD2 = repository.runProgress.value!!
        assertEquals(DialogueAccess.Confirmed(ChoiceId.A), DialogueAccessRules.status(runAfterD2, DialogueId.D2))

        val d2Spec = DefaultDialogueUiSpecs.specs[DialogueId.D2]
        assertNotNull(d2Spec)
        assertEquals("Analyze the memory logs immediately.", d2Spec?.choices?.get(ChoiceId.A))
        assertEquals(
            "Check the gaps too. I'd rather not guess at what's missing.",
            d2Spec?.followUps?.get(ChoiceId.A)
        )

        val remainingLocks = mapOf(
            DialogueId.D3 to DialogueLockReason.P2_INCOMPLETE,
            DialogueId.D4 to DialogueLockReason.D3_UNCONFIRMED,
            DialogueId.D5 to DialogueLockReason.D4_UNCONFIRMED
        )
        for ((dialogue, reason) in remainingLocks) {
            assertEquals(
                DialogueAccess.Locked(reason),
                DialogueAccessRules.status(runAfterD2, dialogue)
            )
        }
    }

    @Test
    fun allDialogueSpecsD1ToD5HaveValidPromptsChoicesAndFollowUps() {
        for (dialogueId in DialogueId.entries) {
            val spec = DefaultDialogueUiSpecs.specs[dialogueId]
            assertNotNull("Spec for ${dialogueId.name} should exist", spec)
            assertTrue("Prompt for ${dialogueId.name} should not be blank", spec!!.promptMessage.isNotBlank())
            assertEquals(3, spec.choices.size)
            assertEquals(3, spec.followUps.size)

            for (choiceId in ChoiceId.entries) {
                assertTrue("Choice ${choiceId.name} text for ${dialogueId.name} should not be blank", spec.choices[choiceId]?.isNotBlank() == true)
                assertTrue("Follow-up ${choiceId.name} text for ${dialogueId.name} should not be blank", spec.followUps[choiceId]?.isNotBlank() == true)
            }
        }
    }
}
