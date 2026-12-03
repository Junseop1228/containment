package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.story.ChatScore
import com.example.containment.story.ChatScoreRules
import com.example.containment.story.ChoiceId
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.DialogueAccess
import com.example.containment.story.DialogueId
import com.example.containment.story.DialogueLockReason
import com.example.containment.story.ProgressEvent
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class AccountDialogueChoiceTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    private val accountA = SaveSession("test-A", development = false)
    private val accountB = SaveSession("test-B", development = false)

    @Test fun allFiveAnswersCommitOnceAndSurviveReopen() = runBlocking {
        val directory = folder.newFolder()
        val saves = AccountLocalSaves(directory)
        val runId: String
        try {
            val ready = saves.open(accountA)
            val repository = ready.repository
            runId = repository.restoreCommittedRun().currentFacts.runId
            val d1 = RunCommand.Choose(runId, DialogueId.D1, ChoiceId.A)
            val locked = DialogueLockReason.TUTORIAL_INCOMPLETE
            assertEquals(DialogueAccess.Locked(locked), saves.dialogueStatus(ready, runId, d1.dialogue))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.DIALOGUE_LOCKED, locked),
                saves.submitDialogueChoice(ready, d1))
            unlockD1(ready, runId)
            val milestones = mapOf(
                DialogueId.D2 to (PuzzleId.P1_TILT to RecordId.FIRST_WORKSHOP_RECORD),
                DialogueId.D3 to (PuzzleId.P2_MORSE to RecordId.SECOND_WORKSHOP_RECORD),
                DialogueId.D4 to (PuzzleId.P3_DARKROOM to RecordId.THIRD_WORKSHOP_RECORD),
            )
            for (dialogue in DialogueId.entries) {
                milestones[dialogue]?.let { (puzzle, record) ->
                    assertTrue(saves.dialogueStatus(ready, runId, dialogue) is DialogueAccess.Locked)
                    repository.dispatch(runId, ProgressEvent.PuzzleSucceeded(puzzle))
                    repository.dispatch(runId, ProgressEvent.RecordViewed(record))
                }
                if (dialogue == DialogueId.D5) {
                    assertTrue(repository.execute(com.example.containment.story.ConfirmP4Completion(runId)) is RunCommandResult.Committed)
                    assertEquals(com.example.containment.story.ProgressEventResult.Applied,
                        repository.dispatch(runId, ProgressEvent.P4ResultViewed))
                }
                assertEquals(DialogueAccess.Available, saves.dialogueStatus(ready, runId, dialogue))
                val command = d1.copy(dialogue = dialogue)
                val before = repository.committedRevision.value!!
                val saved = saves.submitDialogueChoice(ready, command) as RunCommandResult.Committed
                assertFalse(saved.duplicate)
                assertEquals(before + 1, saved.progress.revision)
                assertEquals(DialogueAccess.Confirmed(ChoiceId.A), saves.dialogueStatus(ready, runId, dialogue))
                assertTrue((saves.submitDialogueChoice(ready, command) as RunCommandResult.Committed).duplicate)
                assertEquals(RunCommandResult.Rejected(RunCommandRejection.CONFLICT),
                    saves.submitDialogueChoice(ready, command.copy(choice = ChoiceId.B)))
                assertEquals(saved.progress.revision, repository.committedRevision.value)
            }
        } finally {
            saves.close()
        }
        val reopened = AccountLocalSaves(directory)
        try {
            val ready = reopened.open(accountA)
            val facts = ready.repository.restoreCommittedRun().currentFacts
            assertEquals(runId, facts.runId)
            assertEquals(DialogueId.entries.associateWith { ChoiceId.A }, facts.record.choices)
            assertEquals(ChatScore(7, 10), ChatScoreRules.calculate(facts.record))
        } finally {
            reopened.close()
        }
    }

    @Test fun staleScreenCannotSubmitAfterNewGameSwitchOrSameUidRelogin() = runBlocking {
        var uid: String? = accountA.uid
        val saves = AccountLocalSaves(folder.newFolder(), authenticatedUid = { uid })
        try {
            val old = saves.open(accountA)
            val id = old.repository.restoreCommittedRun().currentFacts.runId
            unlockD1(old, id)
            val original = RunCommand.Choose(id, DialogueId.D1, ChoiceId.A)
            assertTrue(old.repository.execute(RunCommand.Start("new-game", id, "new-run")) is RunCommandResult.Committed)
            val late = original.copy(expectedRunId = "new-run")
            unlockD1(old, late.expectedRunId)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN),
                saves.submitDialogueChoice(old, original))
            assertNull(saves.dialogueStatus(old, id, original.dialogue))

            val inactive = RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
            uid = accountB.uid
            assertEquals(inactive, saves.submitDialogueChoice(old, late))
            val other = saves.open(accountB)
            assertEquals(inactive, saves.submitDialogueChoice(old, late))
            assertTrue(other.repository.restoreCommittedRun().currentFacts.record.choices.isEmpty())
            saves.select(null)

            uid = accountA.uid
            val reopened = saves.open(accountA)
            assertEquals(DialogueAccess.Available, saves.dialogueStatus(reopened, late.expectedRunId, late.dialogue))
            assertEquals(inactive, saves.submitDialogueChoice(old, late))
            assertNull(saves.dialogueStatus(old, late.expectedRunId, late.dialogue))
            assertTrue(reopened.repository.restoreCommittedRun().currentFacts.record.choices.isEmpty())
        } finally {
            saves.close()
        }
    }

    @Test fun failedWriteDoesNotConfirmUntilTheSameAnswerRetries() = runBlocking {
        var failNext = false
        val saves = AccountLocalSaves(folder.newFolder()) { file, scope ->
            val real = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by real {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext) {
                        failNext = false
                        throw IOException("Answer write failed")
                    }
                    return real.updateData(transform)
                }
            })
        }
        try {
            val ready = saves.open(accountA)
            val id = ready.repository.restoreCommittedRun().currentFacts.runId
            unlockD1(ready, id)
            val answer = RunCommand.Choose(id, DialogueId.D1, ChoiceId.A)
            val revision = ready.repository.committedRevision.value!!
            failNext = true
            assertTrue(saves.submitDialogueChoice(ready, answer) is RunCommandResult.SaveFailed)
            assertEquals(DialogueAccess.Available, saves.dialogueStatus(ready, id, answer.dialogue))
            assertEquals(revision, ready.repository.committedRevision.value)
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PENDING_SAVE),
                saves.submitDialogueChoice(ready, answer.copy(choice = ChoiceId.B)))
            assertTrue(saves.submitDialogueChoice(ready, answer) is RunCommandResult.Committed)
            assertEquals(DialogueAccess.Confirmed(answer.choice), saves.dialogueStatus(ready, id, answer.dialogue))
            assertEquals(revision + 1, ready.repository.committedRevision.value)
        } finally {
            saves.close()
        }
    }

    private suspend fun unlockD1(ready: AccountSaveState.Ready, runId: String) {
        ready.repository.dispatch(runId, ProgressEvent.TutorialCompleted)
        assertTrue(ready.repository.execute(RunCommand.ConfirmIntroMessageRead(runId)) is RunCommandResult.Committed)
    }

    private suspend fun AccountLocalSaves.open(session: SaveSession): AccountSaveState.Ready {
        select(session)
        return state.value as AccountSaveState.Ready
    }
}
