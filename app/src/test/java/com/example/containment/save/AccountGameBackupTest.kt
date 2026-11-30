package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.story.ChatScore
import com.example.containment.story.CompletedRun
import com.example.containment.story.CurrentRun
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.EndingId
import com.example.containment.story.EndingResult
import com.example.containment.story.EndingRules
import com.example.containment.story.FinalChoice
import com.example.containment.story.HistoricalRunFixtures
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunEvidence
import com.example.containment.story.RunProgress
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class AccountGameBackupTest {
    @get:Rule
    val files = TemporaryFolder()

    @get:Rule
    val timeout: Timeout = Timeout.seconds(30)

    @Test
    fun restoresUnconfirmedCompletionBeforeBackingUpNewGame() = runBlocking {
        val directory = files.newFolder()
        val remote = FakeRemote()
        val first = Fixture(directory, remote)
        val lostRequest: GameBackupRequest
        try {
            val repository = first.select("A")
            val initial = repository.restoreCommittedRun()
            val originalId = initial.currentFacts.runId
            assertEquals(BackupSyncResult.CONFIRMED, first.backup.syncOnce())
            assertEquals("A", remote.current("A")["user_id"])
            assertEquals(initial.owner.id, remote.current("A")["local_owner_id"])
            assertEquals("active", remote.current("A")["current_state"])
            assertTrue(remote.current("A").containsKey("active_facts"))

            repository.playThroughRequiredRecordsAndChoices(originalId)
            repository.commit(RunCommand.ConfirmCondition(originalId, VerifiedRunCondition.REQUIRED_PROGRESS))
            repository.commit(RunCommand.SelectFinal(originalId, FinalChoice.RESET))
            repository.commit(RunCommand.Complete(originalId, FinalChoice.RESET, 1234L))
            remote.loseNextReply = true
            try {
                first.backup.syncOnce()
                fail("The committed reply should be lost")
            } catch (_: IOException) {
                // The request is still pending locally.
            }
            lostRequest = remote.calls.last()
            assertEquals(1L, lostRequest.baseServerVersion)
            assertEquals(2L, remote.version("A"))
            assertEquals("completed", lostRequest.current["current_state"])
            assertEquals(originalId, lostRequest.current["completed_run_id"])
            assertFalse(lostRequest.current.containsKey("active_facts"))
            val ending = repository.runProgress.value!!.completedRuns.getValue(originalId)
            val archived = lostRequest.history.getValue(originalId)
            assertEquals(ending.score.trust.toLong(), archived["trust_score"])
            assertEquals(ending.score.control.toLong(), archived["control_score"])
            assertEquals(ending.ending.name, archived["ending_id"])
            assertEquals(1234L, archived["completed_at_ms"])

            repository.commit(RunCommand.Start("new-game", originalId, "next-run"))
            repository.dispatch("next-run", ProgressEvent.TutorialCompleted)
        } finally {
            first.close()
        }

        val restarted = Fixture(directory, remote)
        try {
            restarted.select("B")
            assertEquals(BackupSyncResult.CONFIRMED, restarted.backup.syncOnce())
            assertEquals("B", remote.calls.last().source.userId)
            assertNotEquals(lostRequest.requestId, remote.calls.last().requestId)
            assertTrue(remote.history("B").isEmpty())

            val repository = restarted.select("A")
            assertEquals("next-run", repository.restoreCommittedRun().currentFacts.runId)
            assertEquals(BackupSyncResult.CONFIRMED, restarted.backup.syncOnce())
            val replay = remote.calls.last()
            assertEquals(lostRequest.source, replay.source)
            assertEquals(lostRequest.requestId, replay.requestId)
            assertEquals(lostRequest.baseServerVersion, replay.baseServerVersion)
            assertEquals(lostRequest.digest, replay.digest)
            assertEquals(lostRequest.current, replay.current)
            assertEquals(lostRequest.history, replay.history)
            assertEquals(2L, remote.version("A"))
            assertEquals(1, remote.history("A").size)

            assertEquals(BackupSyncResult.CONFIRMED, restarted.backup.syncOnce())
            assertEquals(3L, remote.version("A"))
            assertEquals("next-run", remote.current("A")["current_run_id"])
            assertEquals("active", remote.current("A")["current_state"])
            assertEquals(true, (remote.current("A")["active_facts"] as Map<*, *>)["tutorial_completed"])
            assertEquals("new-game", (remote.current("A")["last_start"] as Map<*, *>)["request_id"])
            assertTrue(remote.calls.last().history.isEmpty())
            assertEquals(lostRequest.history, remote.history("A"))
            assertEquals(BackupSyncResult.UP_TO_DATE, restarted.backup.syncOnce())
            assertEquals(3L, remote.version("A"))
        } finally {
            restarted.close()
        }
    }

    @Test
    fun recoversCompletionFromDiskWhenNoRequestWasQueuedBeforeRestart() = runBlocking {
        val directory = files.newFolder()
        val remote = FakeRemote()
        val first = Fixture(directory, remote)
        val completedId = "first-played-run"
        val ownerId: String
        try {
            val repository = first.select("A")
            val initial = repository.restoreCommittedRun()
            ownerId = initial.owner.id
            assertTrue(initial.completedRuns.isEmpty())
            repository.commit(RunCommand.Start("first-start", initial.currentFacts.runId, completedId))
            repository.playThroughRequiredRecordsAndChoices(completedId)
            repository.commit(RunCommand.ConfirmCondition(completedId, VerifiedRunCondition.REQUIRED_PROGRESS))
            repository.commit(RunCommand.SelectFinal(completedId, FinalChoice.RESET))
            assertTrue(repository.restoreCommittedRun().completedRuns.isEmpty())
            repository.commit(RunCommand.Complete(completedId, FinalChoice.RESET, 500L))
        } finally {
            first.close()
        }

        val reopened = Fixture(directory, remote)
        try {
            val repository = reopened.select("A")
            val completed = repository.restoreCommittedRun()
            assertEquals(ownerId, completed.owner.id)
            assertEquals(CurrentRun.Completed(completedId), completed.current)
            assertEquals(setOf(completedId), completed.completedRuns.keys)
            val archived = completed.completedRuns.getValue(completedId)
            assertEquals(completedId, archived.facts.runId)
            assertEquals(ChatScore(trust = 7, control = 10), archived.score)
            assertEquals(EndingId.LAST_WORDS, archived.ending)
            assertEquals(500L, archived.completedAtMillis)
            repository.commit(RunCommand.Start("offline-start", completedId, "offline-new"))
        } finally {
            reopened.close()
        }

        val restarted = Fixture(directory, remote)
        try {
            val repository = restarted.select("A")
            val active = repository.restoreCommittedRun()
            assertEquals("offline-new", active.currentFacts.runId)
            assertEquals(setOf(completedId), active.completedRuns.keys)
            assertTrue(remote.calls.isEmpty())
            assertEquals(BackupSyncResult.CONFIRMED, restarted.backup.syncOnce())
            assertEquals("offline-new", remote.current("A")["current_run_id"])
            assertEquals(setOf(completedId), remote.history("A").keys)
            assertEquals(1L, remote.version("A"))
        } finally {
            restarted.close()
        }
    }

    @Test
    fun backsUpDiskInsteadOfUnconfirmedMemoryProgress() = runBlocking {
        val remote = FakeRemote()
        val fixture = Fixture(files.newFolder(), remote)
        try {
            val repository = fixture.select("A")
            val committedRevision = repository.committedRevision.value
            fixture.rejectNextWrite = true
            repository.dispatch(ProgressEvent.TutorialCompleted)
            assertTrue(repository.runProgress.value!!.currentFacts.wip.progress.tutorialCompleted)
            assertEquals(committedRevision, repository.committedRevision.value)

            assertEquals(BackupSyncResult.CONFIRMED, fixture.backup.syncOnce())
            val before = remote.current("A")["active_facts"] as Map<*, *>
            assertEquals(false, before["tutorial_completed"])

            assertTrue(repository.retryLastSave())
            assertNotEquals(committedRevision, repository.committedRevision.value)
            assertEquals(BackupSyncResult.CONFIRMED, fixture.backup.syncOnce())
            val after = remote.current("A")["active_facts"] as Map<*, *>
            assertEquals(true, after["tutorial_completed"])
        } finally {
            fixture.close()
        }
    }

    @Test
    fun resumesLostMiddleChunkThenBacksUpRemainingHistoryAndNewCurrent() = runBlocking {
        val directory = files.newFolder()
        val ids = listOf("a-first", "b-second", "c-third", "d-last", "z-current")
        val initial = HistoricalRunFixtures.active()
        val completed = ids.mapIndexed { index, id ->
            val facts = initial.currentFacts.copy(
                runId = id,
                evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
                finalChoice = FinalChoice.RESET,
            )
            val ending = EndingRules.evaluate(facts.endingInput()) as EndingResult.Determined
            id to CompletedRun(facts, ending.score, ending.ending, 500L + index)
        }.toMap()
        val snapshot = RunProgress(initial.owner, CurrentRun.Completed("z-current"), completed, revision = 5L)
        seedAccount(directory, snapshot)
        val remote = FakeRemote()
        val first = Fixture(directory, remote, maxHistoryPerRequest = 2)
        val lost: GameBackupRequest
        try {
            val repository = first.select("A")
            assertEquals(BackupSyncResult.CONFIRMED, first.backup.syncOnce())
            assertEquals(1L, remote.version("A"))
            assertEquals("z-current", remote.current("A")["completed_run_id"])
            assertEquals(setOf("z-current", "a-first"), remote.history("A").keys)

            remote.loseNextReply = true
            try {
                first.backup.syncOnce()
                fail("Expected the committed chunk reply to be lost")
            } catch (_: IOException) {
                // Its exact request must survive the lost reply and the local reset.
            }
            lost = remote.calls.last()
            assertEquals(1L, lost.baseServerVersion)
            assertEquals(setOf("b-second", "c-third"), lost.history.keys)
            assertEquals(2L, remote.version("A"))
            assertEquals(4, remote.history("A").size)

            repository.commit(RunCommand.Start("start-after-loss", "z-current", "new-run"))
            repository.dispatch("new-run", ProgressEvent.TutorialCompleted)
        } finally {
            first.close()
        }

        // The new limit applies only after acknowledging the journaled two-entry request.
        val restarted = Fixture(directory, remote, maxHistoryPerRequest = 1)
        try {
            val latest = restarted.select("A").restoreCommittedRun()
            assertEquals(BackupSyncResult.CONFIRMED, restarted.backup.syncOnce())
            val replay = remote.calls.last()
            assertEquals(lost.requestId, replay.requestId)
            assertEquals(lost.baseServerVersion, replay.baseServerVersion)
            assertEquals(lost.digest, replay.digest)
            assertEquals(lost.current, replay.current)
            assertEquals(lost.history, replay.history)
            assertEquals(2L, remote.version("A"))
            assertEquals(4, remote.history("A").size)

            assertEquals(BackupSyncResult.CONFIRMED, restarted.backup.syncOnce())
            val last = remote.calls.last()
            assertEquals(2L, last.baseServerVersion)
            assertEquals(setOf("d-last"), last.history.keys)
            assertEquals(3L, remote.version("A"))
            val expected = GameBackupPayload(lost.source, latest)
            assertEquals(expected.history, remote.history("A"))
            assertEquals(expected.current, remote.current("A"))
            assertEquals("new-run", remote.current("A")["current_run_id"])
            assertEquals(true, (remote.current("A")["active_facts"] as Map<*, *>)["tutorial_completed"])
            assertEquals(BackupSyncResult.UP_TO_DATE, restarted.backup.syncOnce())
            assertEquals(4, remote.calls.size)
        } finally {
            restarted.close()
        }
    }

    private suspend fun seedAccount(directory: File, initial: RunProgress) {
        val slot = MessageDigest.getInstance("SHA-256").digest("A".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val seedJob = Job()
        try {
            val seed = PreferenceDataStoreFactory.create(scope = CoroutineScope(seedJob + Dispatchers.IO)) {
                File(directory, "account_$slot.preferences_pb")
            }
            DataStoreProgressStorage(seed).installIfEmpty(initial)
        } finally {
            seedJob.cancelAndJoin()
        }
    }

    private suspend fun ProgressRepository.commit(command: RunCommand) {
        val result = execute(command)
        assertTrue("$command returned $result", result is RunCommandResult.Committed)
    }

    private class Fixture(
        directory: File,
        remote: FakeRemote,
        maxHistoryPerRequest: Int = MAX_BACKUP_HISTORY_PER_REQUEST,
    ) {
        private val journalJob = Job()
        private var uid: String? = null
        @Volatile var rejectNextWrite = false
        private val saves = AccountLocalSaves(directory) { file, scope ->
            val delegate = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by delegate {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (rejectNextWrite) {
                        rejectNextWrite = false
                        throw IOException("Local write failed")
                    }
                    return delegate.updateData(transform)
                }
            })
        }
        val backup = AccountGameBackup(
            directory, CoroutineScope(journalJob + Dispatchers.IO), saves, { uid }, remote, maxHistoryPerRequest,
        )

        suspend fun select(nextUid: String): ProgressRepository {
            uid = nextUid
            saves.select(SaveSession(nextUid, development = false))
            return (saves.state.value as AccountSaveState.Ready).repository
        }

        suspend fun close() {
            uid = null
            try {
                saves.close()
            } finally {
                journalJob.cancelAndJoin()
            }
        }
    }

    private class FakeRemote : GameBackupRemote {
        private data class Saved(
            val source: BackupSource,
            val current: Map<String, Any?>,
            val history: Map<String, Map<String, Any?>>,
            val receipt: BackupReply.Confirmed,
        )

        private val saved = mutableMapOf<String, Saved>()
        val calls = mutableListOf<GameBackupRequest>()
        var loseNextReply = false

        fun version(uid: String) = saved.getValue(uid).receipt.serverVersion
        fun history(uid: String) = saved.getValue(uid).history
        fun current(uid: String) = saved.getValue(uid).current

        override suspend fun submit(request: GameBackupRequest, isCurrent: () -> Boolean): BackupReply {
            check(isCurrent())
            calls += request
            val uid = request.source.userId
            val previous = saved[uid]
            if (previous?.source == request.source && previous.receipt.requestId == request.requestId &&
                previous.receipt.digest == request.digest && request.history.all { (id, facts) ->
                    previous.history[id] == facts
                }
            ) return previous.receipt
            if (previous?.receipt?.serverVersion != request.baseServerVersion ||
                (previous != null && previous.source != request.source)
            ) return BackupReply.Conflict
            val history = previous?.history.orEmpty()
            if (request.history.any { (id, facts) -> id in history && history[id] != facts }) {
                return BackupReply.Conflict
            }
            val combined = history + request.history
            val reference = request.current["completed_run_id"]
            check(reference == null || reference in combined.keys)
            val receipt = BackupReply.Confirmed(
                request.requestId, request.digest, (request.baseServerVersion ?: 0L) + 1L
            )
            saved[uid] = Saved(request.source, request.current, combined, receipt)
            if (loseNextReply) {
                loseNextReply = false
                throw IOException("Server committed before response was lost")
            }
            return receipt
        }
    }
}
