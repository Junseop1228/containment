package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.judge.LocationReading
import com.example.containment.judge.LocationTaskConfig
import com.example.containment.judge.LocationTaskJudge
import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.WeatherTaskJudge
import com.example.containment.location.LocationFetchResult
import com.example.containment.story.AccountEndingConditions
import com.example.containment.story.ChatScoreRules
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.EndingRules
import com.example.containment.story.FinalChoice
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunEvidence
import com.example.containment.story.SpecialChoice
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import com.example.containment.ui.screens.tasks.LocationTaskStateHolder
import com.example.containment.ui.screens.tasks.LocationTaskUiState
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class AccountOptionalTaskEventSinkTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    private val accountA = SaveSession("account-a", development = false)
    private val accountB = SaveSession("account-b", development = false)
    private val testClock = Clock.fixed(Instant.parse("2026-11-28T03:00:00Z"), ZoneOffset.UTC)

    @Test fun judgedLocationCommitsOnceAndPreservesEndingRules() = runBlocking {
        withReady { saves, ready ->
            val repo = ready.repository
            val runId = repo.restoreCommittedRun().currentFacts.runId
            repo.playThroughRequiredRecordsAndChoices(runId)
            val before = repo.restoreCommittedRun()
            val beforeFacts = before.currentFacts
            val choice = SpecialChoice.AGREE_MUTUAL_TERMS
            assertFalse(EndingRules.specialAllowed(choice, beforeFacts.record, beforeFacts.endingConditions()))

            val sink = saves.sink(ready, OptionalRunTask.LOCATION)
            val event = locationSuccess()
            assertEquals(OptionalTaskDelivery.Delivered(false), sink.deliver(event))
            val committed = repo.restoreCommittedRun()
            val facts = committed.currentFacts
            assertEquals(before.revision + 1, committed.revision)
            assertEquals(RunEvidence(locationTaskCompleted = true), facts.evidence)
            assertEquals(beforeFacts.wip.pendingMessages, facts.wip.pendingMessages)
            assertEquals(ChatScoreRules.calculate(beforeFacts.record), ChatScoreRules.calculate(facts.record))
            assertTrue(EndingRules.specialAllowed(choice, facts.record, facts.endingConditions()))

            assertEquals(OptionalTaskDelivery.Delivered(true), sink.deliver(event))
            assertEquals(committed.revision, repo.restoreCommittedRun().revision)
        }
    }

    @Test fun judgedWeatherCommitsAccountAndRunEvidenceTogether() = runBlocking {
        withReady { saves, ready ->
            val repo = ready.repository
            val before = repo.restoreCommittedRun()
            val sink = saves.sink(ready, OptionalRunTask.WEATHER)
            assertEquals(OptionalTaskDelivery.Delivered(false), sink.deliver(weatherSuccess()))
            val committed = repo.restoreCommittedRun()
            assertEquals(before.revision + 1, committed.revision)
            assertEquals(RunEvidence(weatherClue = true), committed.currentFacts.evidence)
            assertEquals(AccountEndingConditions(weatherClueOwned = true), committed.accountEvidence)
            assertTrue(committed.currentFacts.endingConditions().account.weatherClueOwned)
            assertFalse(EndingRules.specialAllowed(
                SpecialChoice.LEAVE_TRACE, committed.currentFacts.record, committed.currentFacts.endingConditions(),
            ))
        }
    }

    @Test fun mismatchedSelfAndBlankExternalResultsCannotSaveEvidence() = runBlocking {
        withReady { saves, ready ->
            val repo = ready.repository
            val before = repo.restoreCommittedRun()
            val sink = saves.sink(ready, OptionalRunTask.LOCATION)

            assertEquals(
                OptionalTaskDelivery.Rejected(RunCommandRejection.INVALID_REQUEST.name),
                sink.deliver(weatherSuccess()),
            )
            val rejected = OptionalTaskDelivery.Rejected(RunCommandRejection.INVALID_REQUEST.name)
            assertEquals(rejected, sink.deliver(OptionalTaskEvent.ExternalRecordLinked("fixture-peer")))
            val external = saves.sink(ready, OptionalRunTask.EXTERNAL_RECORD)
            assertEquals(rejected, external.deliver(OptionalTaskEvent.ExternalRecordLinked(ready.session.uid)))
            assertEquals(rejected, external.deliver(OptionalTaskEvent.ExternalRecordLinked(" ")))
            val request = checkNotNull(saves.beginOptionalTask(ready, OptionalRunTask.EXTERNAL_RECORD))
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST), saves.confirmOptionalTask(request))
            val after = repo.restoreCommittedRun()
            assertEquals(before.revision, after.revision)
            assertEquals(RunEvidence(), after.currentFacts.evidence)
        }
    }

    @Test fun staleReadyIsRejectedAfterLogoutAccountChangeAndSameUidRelogin() = runBlocking {
        val uid = AtomicReference<String?>(accountA.uid)
        val saves = AccountLocalSaves(folder.newFolder(), authenticatedUid = uid::get)
        try {
            val ready = saves.ready(accountA)
            val sink = saves.sink(ready, OptionalRunTask.LOCATION)
            val before = ready.repository.restoreCommittedRun()
            val event = locationSuccess()

            uid.set(null)
            assertTrue(sink.deliver(event) is OptionalTaskDelivery.Rejected)
            saves.select(null)
            assertTrue(sink.deliver(event) is OptionalTaskDelivery.Rejected)

            uid.set(accountB.uid)
            val other = saves.ready(accountB)
            val otherBefore = other.repository.restoreCommittedRun()
            assertTrue(sink.deliver(event) is OptionalTaskDelivery.Rejected)
            assertEquals(otherBefore.revision, other.repository.restoreCommittedRun().revision)
            assertEquals(RunEvidence(), other.repository.restoreCommittedRun().currentFacts.evidence)

            uid.set(accountA.uid)
            val relogged = saves.ready(accountA)
            assertTrue(sink.deliver(event) is OptionalTaskDelivery.Rejected)
            val after = relogged.repository.restoreCommittedRun()
            assertEquals(before.revision, after.revision)
            assertEquals(RunEvidence(), after.currentFacts.evidence)
        } finally {
            saves.close()
        }
    }

    @Test fun leavingEntryAfterAcceptanceIsRecheckedInTheRepositoryWorker() = runBlocking {
        withReady { saves, ready ->
            val repo = ready.repository
            val before = repo.restoreCommittedRun()
            val opening = AtomicBoolean(true)
            val entryChecks = AtomicInteger()
            val runId = before.currentFacts.runId
            assertNull(AccountOptionalTaskEventSink.begin(saves, ready, runId, OptionalRunTask.LOCATION) { false })
            val sink = saves.sink(ready, OptionalRunTask.LOCATION) {
                opening.get() || entryChecks.incrementAndGet() == 1
            }
            opening.set(false)

            assertTrue(sink.deliver(locationSuccess()) is OptionalTaskDelivery.Rejected)
            assertTrue(entryChecks.get() >= 2)
            assertEquals(before.revision, repo.restoreCommittedRun().revision)
            assertEquals(RunEvidence(), repo.restoreCommittedRun().currentFacts.evidence)
        }
    }

    @Test fun previousRunAndCompletedRunCannotReceiveSuccess() = runBlocking {
        withReady { saves, ready ->
            val repo = ready.repository
            val oldRunId = repo.restoreCommittedRun().currentFacts.runId
            val oldSink = saves.sink(ready, OptionalRunTask.LOCATION)
            val newRunId = "new-test-run"
            assertTrue(repo.execute(RunCommand.Start("start", oldRunId, newRunId)) is RunCommandResult.Committed)
            val newRun = repo.restoreCommittedRun()
            assertTrue(oldSink.deliver(locationSuccess()) is OptionalTaskDelivery.Rejected)
            assertNull(AccountOptionalTaskEventSink.begin(saves, ready, oldRunId, OptionalRunTask.LOCATION) { true })
            assertEquals(newRun.revision, repo.restoreCommittedRun().revision)
            assertEquals(RunEvidence(), repo.restoreCommittedRun().currentFacts.evidence)

            repo.playThroughRequiredRecordsAndChoices(newRunId)
            val sink = saves.sink(ready, OptionalRunTask.WEATHER)
            assertTrue(repo.execute(RunCommand.ConfirmCondition(newRunId, VerifiedRunCondition.REQUIRED_PROGRESS))
                is RunCommandResult.Committed)
            assertTrue(repo.execute(RunCommand.SelectFinal(newRunId, FinalChoice.RESET)) is RunCommandResult.Committed)
            assertTrue(repo.execute(RunCommand.Complete(newRunId, FinalChoice.RESET, 1)) is RunCommandResult.Committed)
            val completed = repo.restoreCommittedRun()
            assertTrue(sink.deliver(weatherSuccess()) is OptionalTaskDelivery.Rejected)
            assertNull(AccountOptionalTaskEventSink.begin(saves, ready, newRunId, OptionalRunTask.WEATHER) { true })
            assertEquals(completed.revision, repo.restoreCommittedRun().revision)
            assertFalse(repo.restoreCommittedRun().currentFacts.evidence.weatherClue)
        }
    }

    @Test fun deniedOrOutsideLocationNeverRecordsEvidence() = runBlocking {
        withReady { saves, ready ->
            val repo = ready.repository
            val before = repo.restoreCommittedRun()
            var input: LocationFetchResult = LocationFetchResult.PermissionDenied
            val holder = LocationTaskStateHolder(
                fetchLocation = { input },
                sink = saves.sink(ready, OptionalRunTask.LOCATION),
                alreadyCompleted = false,
                scope = this,
            )
            holder.check()
            holder.state.first { it == LocationTaskUiState.PermissionDenied }

            input = LocationFetchResult.Success(LocationReading(0.0, 0.0, 1f))
            holder.check()
            holder.state.first { it is LocationTaskUiState.Outside }

            assertEquals(before.revision, repo.restoreCommittedRun().revision)
            assertEquals(RunEvidence(), repo.restoreCommittedRun().currentFacts.evidence)
        }
    }

    @Test fun failedSaveKeepsEvidenceUnconfirmedAndSameSinkCanRetry() = runBlocking {
        val failNext = AtomicBoolean()
        val saves = AccountLocalSaves(folder.newFolder()) { file, scope ->
            val real = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by real {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext.getAndSet(false)) throw IOException("Optional task write failed")
                    return real.updateData(transform)
                }
            })
        }
        try {
            val ready = saves.ready(accountA)
            val repo = ready.repository
            val before = repo.restoreCommittedRun()
            val sink = saves.sink(ready, OptionalRunTask.LOCATION)
            var fetches = 0
            val config = LocationTaskConfig()
            val holder = LocationTaskStateHolder(
                fetchLocation = {
                    fetches++
                    LocationFetchResult.Success(LocationReading(config.targetLatitude, config.targetLongitude, 1f))
                },
                judge = LocationTaskJudge(config),
                sink = sink,
                alreadyCompleted = false,
                scope = this,
            )
            failNext.set(true)
            holder.check()
            holder.state.first { it is LocationTaskUiState.RecordFailed }
            assertEquals(before.revision, repo.committedRevision.value)
            assertEquals(RunEvidence(), repo.runProgress.value?.currentFacts?.evidence)
            assertNull(AccountOptionalTaskEventSink.begin(
                saves, ready, before.currentFacts.runId, OptionalRunTask.LOCATION,
            ) { true })

            holder.retryRecord()
            holder.state.first { it == LocationTaskUiState.Completed }
            assertEquals(1, fetches)
            val saved = repo.restoreCommittedRun()
            assertEquals(before.revision + 1, saved.revision)
            assertEquals(RunEvidence(locationTaskCompleted = true), saved.currentFacts.evidence)
        } finally {
            saves.close()
        }
    }

    private suspend fun withReady(block: suspend (AccountLocalSaves, AccountSaveState.Ready) -> Unit) {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            block(saves, saves.ready(accountA))
        } finally {
            saves.close()
        }
    }

    private suspend fun AccountLocalSaves.ready(session: SaveSession): AccountSaveState.Ready {
        select(session)
        return state.value as AccountSaveState.Ready
    }

    private suspend fun AccountLocalSaves.sink(
        ready: AccountSaveState.Ready,
        task: OptionalRunTask,
        isEntryCurrent: () -> Boolean = { true },
    ): AccountOptionalTaskEventSink {
        val runId = ready.repository.restoreCommittedRun().currentFacts.runId
        return checkNotNull(AccountOptionalTaskEventSink.begin(this, ready, runId, task, isEntryCurrent))
    }

    private fun locationSuccess(): OptionalTaskEvent {
        val config = LocationTaskConfig()
        val reading = LocationReading(config.targetLatitude, config.targetLongitude, 1f)
        return checkNotNull(LocationTaskJudge(config).evaluate(reading).event)
    }

    private fun weatherSuccess(): OptionalTaskEvent {
        val judge = WeatherTaskJudge(clock = testClock)
        return checkNotNull(judge.evaluate(judge.todayTarget().toDouble()).event)
    }
}
