package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.judge.P4AnswerJudge
import com.example.containment.story.*
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecordMessageFlowTest {
    @get:Rule val folder = TemporaryFolder()
    private val session = SaveSession("record-flow-account", false)

    private suspend fun AccountLocalSaves.ready(): AccountSaveState.Ready {
        select(session)
        return state.value as AccountSaveState.Ready
    }

    @Test fun d4ThenVerifiedP4ThenVisibleResultAreRequiredForNewD5() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = saves.ready()
            val repo = ready.repository
            val id = repo.restoreCommittedRun().currentFacts.runId
            repo.dispatch(id, ProgressEvent.TutorialCompleted)
            repo.execute(RunCommand.ConfirmIntroMessageRead(id))
            repo.execute(RunCommand.Choose(id, DialogueId.D1, ChoiceId.A))
            for ((puzzle, record, dialogue) in listOf(
                Triple(PuzzleId.P1_TILT, RecordId.FIRST_WORKSHOP_RECORD, DialogueId.D2),
                Triple(PuzzleId.P2_MORSE, RecordId.SECOND_WORKSHOP_RECORD, DialogueId.D3),
                Triple(PuzzleId.P3_DARKROOM, RecordId.THIRD_WORKSHOP_RECORD, DialogueId.D4),
            )) {
                repo.dispatch(id, ProgressEvent.PuzzleSucceeded(puzzle))
                repo.dispatch(id, ProgressEvent.RecordViewed(record))
                if (dialogue != DialogueId.D4) repo.execute(RunCommand.Choose(id, dialogue, ChoiceId.A))
            }
            val visible = MutableStateFlow(true)
            assertNull(saves.beginP4Completion(ready, id, visible))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES), repo.execute(ConfirmP4Completion(id)))
            assertTrue(repo.execute(RunCommand.Choose(id, DialogueId.D4, ChoiceId.A)) is RunCommandResult.Committed)
            assertEquals(DialogueAccess.Locked(DialogueLockReason.P4_INCOMPLETE), saves.dialogueStatus(ready, id, DialogueId.D5))
            val request = checkNotNull(saves.beginP4Completion(ready, id, visible))
            val judge = P4AnswerJudge()
            assertTrue(saves.confirmP4Completion(request, judge.evaluate(listOf(judge.config.answerPhrase))) is RunCommandResult.Committed)
            assertEquals(DialogueAccess.Locked(DialogueLockReason.P4_RESULT_UNCONFIRMED), saves.dialogueStatus(ready, id, DialogueId.D5))
            assertTrue(FinalProgressRules.status(repo.restoreCommittedRun()) is FinalProgressAccess.Locked)
            visible.value = false
            assertTrue(saves.confirmDisplayedRecord(ready, id, ProgressEvent.P4ResultViewed, visible) is ProgressEventResult.Rejected)
            assertFalse(repo.restoreCommittedRun().currentFacts.wip.progress.p4ResultViewed)
            visible.value = true
            assertEquals(ProgressEventResult.Applied, saves.confirmDisplayedRecord(ready, id, ProgressEvent.P4ResultViewed, visible))
            val saved = repo.restoreCommittedRun()
            assertEquals(1, saved.currentFacts.wip.pendingMessages.count { it == MessageId.FOURTH_UNKNOWN_MESSAGE })
            assertEquals(DialogueAccess.Available, saves.dialogueStatus(ready, id, DialogueId.D5))
            assertEquals(ProgressEventResult.IgnoredDuplicate, saves.confirmDisplayedRecord(ready, id, ProgressEvent.P4ResultViewed, visible))
            assertEquals(saved.revision, repo.restoreCommittedRun().revision)
            assertTrue(saves.submitDialogueChoice(ready, RunCommand.Choose(id, DialogueId.D5, ChoiceId.A)) is RunCommandResult.Committed)
            assertEquals(FinalProgressAccess.Available, FinalProgressRules.status(repo.restoreCommittedRun()))
        } finally { saves.close() }
    }

    @Test fun notificationReceiptDoesNotReadBodyAndSurvivesRestartAndBackupRoundTrip() = runBlocking {
        val dir = folder.newFolder()
        var id = ""
        val saves = AccountLocalSaves(dir)
        try {
            val ready = saves.ready()
            val repo = ready.repository
            id = repo.restoreCommittedRun().currentFacts.runId
            repo.playThroughRequiredRecordsAndChoices(id)
            val queue = repo.restoreCommittedRun().currentFacts.wip.pendingMessages
            for (message in queue) {
                val before = repo.restoreCommittedRun()
                assertEquals(message, MessageNotificationRules.next(before.currentFacts))
                val shown = saves.confirmNotificationShown(ready, id, message, MutableStateFlow(true)) as RunCommandResult.Committed
                assertFalse(shown.duplicate)
                assertEquals(queue, shown.progress.currentFacts.wip.pendingMessages)
                assertTrue((saves.confirmNotificationShown(ready, id, message, MutableStateFlow(true)) as RunCommandResult.Committed).duplicate)
                assertEquals(shown.progress.revision, repo.restoreCommittedRun().revision)
            }
            val run = repo.restoreCommittedRun()
            assertNull(MessageNotificationRules.next(run.currentFacts))
            val payload = GameBackupPayload(BackupSource(session.uid, ready.owner.id, "test-source"), run)
            val restored = decodeGameBackup(session.uid, payload.current + mapOf(
                "server_version" to 1L, "last_backup_request_id" to "test-request", "request_digest" to "a".repeat(64)
            ), payload.history).snapshot
            assertEquals(RunProgressMapping.store(run), RunProgressMapping.store(restored))
            assertEquals(queue, restored.currentFacts.wip.pendingMessages)
        } finally { saves.close() }
        val reopened = AccountLocalSaves(dir)
        try {
            val facts = reopened.ready().repository.restoreCommittedRun().currentFacts
            assertEquals(id, facts.runId)
            assertTrue(facts.wip.progress.p4ResultViewed)
            assertEquals(MessageId.entries.toList(), facts.wip.pendingMessages)
            assertNull(MessageNotificationRules.next(facts))
        } finally { reopened.close() }
    }

    @Test fun failedRecordWriteCannotPresentBannerUntilSameEventIsDurable() = runBlocking {
        val failNext = AtomicBoolean(false)
        val saves = AccountLocalSaves(folder.newFolder()) { file, scope ->
            val disk = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by disk {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext.compareAndSet(true, false)) throw IOException("record write failure")
                    return disk.updateData(transform)
                }
            })
        }
        try {
            val ready = saves.ready()
            val repo = ready.repository
            val id = repo.restoreCommittedRun().currentFacts.runId
            repo.dispatch(id, ProgressEvent.TutorialCompleted)
            repo.dispatch(id, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
            val event = ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD)
            val visible = MutableStateFlow(true)
            val revision = repo.committedRevision.value
            failNext.set(true)
            saves.confirmDisplayedRecord(ready, id, event, visible)
            assertEquals(revision, repo.committedRevision.value)
            assertFalse(repo.isWipEventSaved(id, event))
            saves.confirmDisplayedRecord(ready, id, event, visible)
            val saved = repo.restoreCommittedRun()
            assertEquals(MessageId.FIRST_UNKNOWN_MESSAGE, MessageNotificationRules.next(saved.currentFacts))
            assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), saved.currentFacts.wip.pendingMessages)
        } finally { saves.close() }
    }

    @Test fun resumedScreenCannotReactivateAnOldDisplayedRecordRequest() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = saves.ready()
            val repo = ready.repository
            val id = repo.restoreCommittedRun().currentFacts.runId
            repo.dispatch(id, ProgressEvent.TutorialCompleted)
            repo.dispatch(id, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
            val entry = com.example.containment.ui.screens.RecordEntryState()
            val oldToken = entry.resume()
            entry.pause()
            val resumedToken = entry.resume()
            assertNotSame(oldToken, resumedToken)
            assertFalse(oldToken.value)
            val event = ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD)
            assertTrue(saves.confirmDisplayedRecord(ready, id, event, oldToken) is ProgressEventResult.Rejected)
            assertFalse(repo.restoreCommittedRun().currentFacts.wip.progress.firstRecordViewed)
            assertEquals(ProgressEventResult.Applied, saves.confirmDisplayedRecord(ready, id, event, resumedToken))
        } finally { saves.close() }
    }

    @Test fun legacyV8D5StaysConfirmedWithoutInventingVoiceOrNotificationFacts() {
        val original = HistoricalRunFixtures.active()
        val bytes = RunProgressCodec.encode(original)
        // The v9 result-view and notification lists are empty; retain the existing v8 P4 tail.
        val v8 = bytes.copyOf(bytes.size - 8).also { it[7] = 8 }
        val restored = RunProgressCodec.decode(v8)
        assertEquals(RunProgressMapping.store(original), RunProgressMapping.store(restored))
        assertEquals(DialogueAccess.Confirmed(ChoiceId.A), DialogueAccessRules.status(restored, DialogueId.D5))
        assertFalse(restored.currentFacts.wip.progress.p4Completed)
        assertFalse(restored.currentFacts.wip.progress.p4ResultViewed)
        assertEquals(0, restored.currentFacts.notificationMask)
    }

    @Test fun pausedNewRunAndPreviousAccountCannotConfirmRecordsOrNotifications() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = saves.ready()
            val repo = ready.repository
            val id = repo.restoreCommittedRun().currentFacts.runId
            repo.dispatch(id, ProgressEvent.TutorialCompleted)
            repo.dispatch(id, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
            val event = ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD)
            assertTrue(saves.confirmDisplayedRecord(ready, id, event, MutableStateFlow(false)) is ProgressEventResult.Rejected)
            assertFalse(repo.restoreCommittedRun().currentFacts.wip.progress.firstRecordViewed)
            assertEquals(ProgressEventResult.Applied, saves.confirmDisplayedRecord(ready, id, event, MutableStateFlow(true)))
            assertTrue(saves.confirmNotificationShown(ready, id, MessageId.FIRST_UNKNOWN_MESSAGE, MutableStateFlow(false)) is RunCommandResult.Rejected)
            repo.execute(RunCommand.Start("next", id, "new-run"))
            assertTrue(saves.confirmDisplayedRecord(ready, id, event, MutableStateFlow(true)) is ProgressEventResult.Rejected)
            assertTrue(saves.confirmNotificationShown(ready, id, MessageId.FIRST_UNKNOWN_MESSAGE, MutableStateFlow(true)) is RunCommandResult.Rejected)
            saves.select(SaveSession("other-account", false))
            assertTrue(saves.confirmDisplayedRecord(ready, "new-run", event, MutableStateFlow(true)) is ProgressEventResult.Rejected)
            assertTrue(saves.confirmNotificationShown(ready, "new-run", MessageId.FIRST_UNKNOWN_MESSAGE, MutableStateFlow(true)) is RunCommandResult.Rejected)
        } finally { saves.close() }
    }
}
