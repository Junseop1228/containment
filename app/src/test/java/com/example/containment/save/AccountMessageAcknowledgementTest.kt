package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.MessageId
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class AccountMessageAcknowledgementTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    private val session = SaveSession("message-ack-account", development = false)
    private val firstMessage = MessageId.FIRST_UNKNOWN_MESSAGE

    @Test fun existingAcknowledgementCannotConsumeAfterUidChangesWhileQueued() = runBlocking {
        val uid = AtomicReference<String?>(session.uid)
        val waitForRelease = AtomicBoolean()
        val writerEntered = CompletableDeferred<Unit>()
        val releaseWriter = CompletableDeferred<Unit>()
        val saves = AccountLocalSaves(folder.newFolder(), authenticatedUid = uid::get) { file, scope ->
            val real = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by real {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (waitForRelease.getAndSet(false)) {
                        writerEntered.complete(Unit)
                        releaseWriter.await()
                    }
                    return real.updateData(transform)
                }
            })
        }

        try {
            saves.select(session)
            val repo = (saves.state.value as AccountSaveState.Ready).repository
            val runId = queueFirstMessage(repo)
            waitForRelease.set(true)
            val writer = async {
                repo.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE))
            }
            writerEntered.await()
            val ack = async(start = CoroutineStart.UNDISPATCHED) { repo.acknowledgeMessage(runId, firstMessage) }
            uid.set(null)
            releaseWriter.complete(Unit)
            writer.await()

            assertFalse(ack.await())
            assertEquals(listOf(firstMessage), repo.restoreCommittedRun().currentFacts.wip.pendingMessages)
        } finally {
            releaseWriter.complete(Unit)
            saves.close()
        }
    }

    @Test fun receiptCommitsQueueHeadAndDuplicatesDoNotAdvanceTheRevision() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            saves.select(session)
            val ready = saves.state.value as AccountSaveState.Ready
            val repo = ready.repository
            val runId = queueFirstMessage(repo)
            val before = repo.restoreCommittedRun()
            val visible = MutableStateFlow(false)
            assertEquals(
                RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED),
                saves.confirmDisplayedMessage(ready, runId, firstMessage, visible),
            )
            visible.value = true
            val saved = saves.confirmDisplayedMessage(ready, runId, firstMessage, visible) as RunCommandResult.Committed
            assertFalse(saved.duplicate)
            assertEquals(before.revision + 1, saved.progress.revision)
            assertTrue(repo.restoreCommittedRun().currentFacts.wip.pendingMessages.isEmpty())

            val repeat = saves.confirmDisplayedMessage(ready, runId, firstMessage, visible) as RunCommandResult.Committed
            assertTrue(repeat.duplicate)
            assertEquals(saved.progress.revision, repo.restoreCommittedRun().revision)
            repo.dispatch(runId, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
            assertTrue(repo.restoreCommittedRun().currentFacts.wip.pendingMessages.isEmpty())
        } finally {
            saves.close()
        }
    }

    @Test fun wrongHeadAndUnrelatedPendingWritesCannotBeRetriedByAcknowledgement() = runBlocking {
        val failNext = AtomicBoolean()
        val saves = AccountLocalSaves(folder.newFolder()) { file, scope ->
            val real = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by real {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext.getAndSet(false)) throw IOException("Fixture write failed")
                    return real.updateData(transform)
                }
            })
        }
        try {
            saves.select(session)
            val ready = saves.state.value as AccountSaveState.Ready
            val repo = ready.repository
            val runId = queueFirstMessage(repo)
            repo.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE))
            repo.dispatch(runId, ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD))
            val before = repo.restoreCommittedRun()
            val visible = MutableStateFlow(true)
            val second = MessageId.SECOND_UNKNOWN_MESSAGE
            assertEquals(
                RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES),
                saves.confirmDisplayedMessage(ready, runId, second, visible),
            )

            failNext.set(true)
            assertTrue(saves.confirmDisplayedMessage(ready, runId, firstMessage, visible) is RunCommandResult.SaveFailed)
            assertEquals(before.revision, repo.committedRevision.value)
            val pending = repo.pendingSave.value
            assertEquals(
                RunCommandResult.Rejected(RunCommandRejection.PENDING_SAVE),
                saves.confirmDisplayedMessage(ready, runId, second, visible),
            )
            assertEquals(pending, repo.pendingSave.value)
            assertTrue(saves.confirmDisplayedMessage(ready, runId, firstMessage, visible) is RunCommandResult.Committed)
            val afterAck = repo.restoreCommittedRun()
            assertEquals(listOf(second), afterAck.currentFacts.wip.pendingMessages)

            failNext.set(true)
            repo.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))
            val unrelated = repo.pendingSave.value
            assertEquals(
                RunCommandResult.Rejected(RunCommandRejection.PENDING_SAVE),
                saves.confirmDisplayedMessage(ready, runId, second, visible),
            )
            assertEquals(unrelated, repo.pendingSave.value)
            assertEquals(afterAck.revision, repo.committedRevision.value)
        } finally {
            saves.close()
        }
    }

    @Test fun sameUidReloginAndNewRunRejectOldAcknowledgements() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            saves.select(session)
            val previous = saves.state.value as AccountSaveState.Ready
            val runId = queueFirstMessage(previous.repository)
            saves.select(null)
            saves.select(session)
            val ready = saves.state.value as AccountSaveState.Ready
            val visible = MutableStateFlow(true)
            assertEquals(
                RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED),
                saves.confirmDisplayedMessage(previous, runId, firstMessage, visible),
            )
            assertTrue(ready.repository.execute(RunCommand.Start("next", runId, "next-run")) is RunCommandResult.Committed)
            assertEquals(
                RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN),
                saves.confirmDisplayedMessage(ready, runId, firstMessage, visible),
            )
            assertEquals("next-run", ready.repository.restoreCommittedRun().currentFacts.runId)
        } finally {
            saves.close()
        }
    }

    private suspend fun queueFirstMessage(repo: ProgressRepository): String {
        val runId = repo.restoreCommittedRun().currentFacts.runId
        repo.dispatch(runId, ProgressEvent.TutorialCompleted)
        repo.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
        repo.dispatch(runId, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
        assertEquals(listOf(firstMessage), repo.restoreCommittedRun().currentFacts.wip.pendingMessages)
        return runId
    }
}
