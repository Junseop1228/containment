package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.story.AccountEndingConditions
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.EndingRules
import com.example.containment.story.ProgressEvent
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunEvidence
import com.example.containment.story.SpecialChoice
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class OptionalRunTaskSaveTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    private suspend fun AccountLocalSaves.confirmTestTask(request: OptionalRunTaskRequest): RunCommandResult =
        if (request.task == OptionalRunTask.EXTERNAL_RECORD) {
            confirmVerifiedExternalRecord(request, OptionalTaskEvent.ExternalRecordLinked("verified-peer")) { true }
        } else confirmOptionalTask(request)

    private val accountA = SaveSession("test-A", development = false)
    private val accountB = SaveSession("test-B", development = false)

    @Test fun eachSuccessIsDurableAndDuplicateDoesNotWriteOrEnqueue() = runBlocking {
        for (task in OptionalRunTask.entries) {
            val directory = folder.newFolder()
            val saves = AccountLocalSaves(directory)
            try {
                val ready = saves.ready(accountA)
                val repository = ready.repository
                val runId = repository.restoreCommittedRun().currentFacts.runId
                repository.dispatch(runId, ProgressEvent.TutorialCompleted)
                repository.dispatch(runId, ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
                repository.dispatch(runId, ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
                val before = repository.restoreCommittedRun()
                val request = checkNotNull(saves.beginOptionalTask(ready, task))
                val first = saves.confirmTestTask(request) as RunCommandResult.Committed
                assertFalse(first.duplicate)
                assertEquals(before.revision + 1, first.progress.revision)
                assertEquals(evidence(task), first.progress.currentFacts.evidence)
                val messages = before.currentFacts.wip.pendingMessages
                assertEquals(1, messages.size)
                assertEquals(messages, first.progress.currentFacts.wip.pendingMessages)
                val duplicate = saves.confirmTestTask(request) as RunCommandResult.Committed
                assertTrue(duplicate.duplicate)
                assertEquals(first.progress.revision, duplicate.progress.revision)
                assertEquals(messages, duplicate.progress.currentFacts.wip.pendingMessages)
            } finally {
                saves.close()
            }

            val reopened = AccountLocalSaves(directory)
            try {
                val ready = reopened.ready(accountA)
                val before = ready.repository.restoreCommittedRun()
                assertEquals(evidence(task), before.currentFacts.evidence)
                val request = checkNotNull(reopened.beginOptionalTask(ready, task))
                val repeated = reopened.confirmTestTask(request) as RunCommandResult.Committed
                assertTrue(repeated.duplicate)
                assertEquals(before.revision, repeated.progress.revision)
            } finally {
                reopened.close()
            }
        }
    }

    @Test fun resultsCannotCrossNewGameAccountSwitchOrSameUidRelogin() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val first = saves.ready(accountA)
            val requests = OptionalRunTask.entries.map { checkNotNull(saves.beginOptionalTask(first, it)) }
            val previous = first.repository.restoreCommittedRun()
            assertTrue(first.repository.execute(RunCommand.Start("start", previous.currentFacts.runId, "next-run"))
                is RunCommandResult.Committed)
            val next = first.repository.restoreCommittedRun()
            for (request in requests) assertEquals(
                RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN), saves.confirmTestTask(request),
            )
            assertEquals(next.revision, first.repository.restoreCommittedRun().revision)
            val pending = OptionalRunTask.entries.map { checkNotNull(saves.beginOptionalTask(first, it)) }

            saves.select(null)
            val inactive = RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
            for (request in pending) assertEquals(inactive, saves.confirmTestTask(request))
            val b = saves.ready(accountB)
            val bBefore = b.repository.restoreCommittedRun()
            for (request in pending) assertEquals(inactive, saves.confirmTestTask(request))
            assertEquals(bBefore.revision, b.repository.restoreCommittedRun().revision)
            assertEquals(RunEvidence(), b.repository.restoreCommittedRun().currentFacts.evidence)

            val a = saves.ready(accountA)
            for (request in pending) assertEquals(inactive, saves.confirmTestTask(request))
            val aAfter = a.repository.restoreCommittedRun()
            assertEquals(next.currentFacts.runId, aAfter.currentFacts.runId)
            assertEquals(next.revision, aAfter.revision)
            assertEquals(RunEvidence(), aAfter.currentFacts.evidence)
        } finally {
            saves.close()
        }
    }

    @Test fun authCanInvalidateReadyBeforeSelectionAndEachSaveCanRetry() = runBlocking {
        for (task in OptionalRunTask.entries) {
            var uid: String? = accountA.uid
            var failNext = false
            val saves = AccountLocalSaves(folder.newFolder(), authenticatedUid = { uid }) { file, scope ->
                val real = PreferenceDataStoreFactory.create(scope = scope) { file }
                DataStoreProgressStorage(object : DataStore<Preferences> by real {
                    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                        if (failNext) {
                            failNext = false
                            throw IOException("Optional condition write failed")
                        }
                        return real.updateData(transform)
                    }
                })
            }
            try {
                val ready = saves.ready(accountA)
                val before = ready.repository.restoreCommittedRun()
                val request = checkNotNull(saves.beginOptionalTask(ready, task))
                uid = null
                assertEquals(RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED),
                    saves.confirmTestTask(request))
                uid = accountA.uid
                assertEquals(before.revision, ready.repository.restoreCommittedRun().revision)
                failNext = true
                assertTrue(saves.confirmTestTask(request) is RunCommandResult.SaveFailed)
                assertEquals(before.revision, ready.repository.committedRevision.value)
                assertEquals(RunEvidence(), ready.repository.runProgress.value?.currentFacts?.evidence)
                assertEquals(AccountEndingConditions(), ready.repository.runProgress.value?.accountEvidence)
                val retry = saves.confirmTestTask(request) as RunCommandResult.Committed
                assertEquals(before.revision + 1, retry.progress.revision)
                assertEquals(evidence(task), ready.repository.restoreCommittedRun().currentFacts.evidence)
            } finally {
                saves.close()
            }
        }
    }

    @Test fun externalEvidenceChoiceRequiresSuccessfulLinkAndStaysAvailableAfterReopen() = runBlocking {
        val directory = folder.newFolder()
        val saves = AccountLocalSaves(directory)
        val choice = SpecialChoice.LEAVE_EXTERNAL_EVIDENCE
        val runId: String
        try {
            val ready = saves.ready(accountA)
            val repository = ready.repository
            runId = repository.restoreCommittedRun().currentFacts.runId
            repository.playThroughRequiredRecordsAndChoices(runId)
            val request = checkNotNull(saves.beginOptionalTask(ready, OptionalRunTask.EXTERNAL_RECORD))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES),
                repository.execute(RunCommand.Special(runId, choice)))

            val saved = saves.confirmTestTask(request) as RunCommandResult.Committed
            val facts = saved.progress.currentFacts
            assertTrue(facts.evidence.otherRecordLinked)
            assertTrue(EndingRules.specialAllowed(choice, facts.record, facts.endingConditions()))
        } finally {
            saves.close()
        }

        val reopened = AccountLocalSaves(directory)
        try {
            val repository = reopened.ready(accountA).repository
            val facts = repository.restoreCommittedRun().currentFacts
            assertEquals(runId, facts.runId)
            assertTrue(facts.evidence.otherRecordLinked)
            assertTrue(repository.execute(RunCommand.Special(runId, choice)) is RunCommandResult.Committed)
        } finally {
            reopened.close()
        }
    }

    private suspend fun AccountLocalSaves.ready(session: SaveSession): AccountSaveState.Ready {
        select(session)
        return state.value as AccountSaveState.Ready
    }

    private fun evidence(task: OptionalRunTask) = when (task) {
        OptionalRunTask.LOCATION -> RunEvidence(locationTaskCompleted = true)
        OptionalRunTask.WEATHER -> RunEvidence(weatherClue = true)
        OptionalRunTask.EXTERNAL_RECORD -> RunEvidence(otherRecordLinked = true)
    }
}
