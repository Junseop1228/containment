package com.example.containment.save

import com.example.containment.story.ProgressEvent
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class AutomaticGameBackupTest {
    @get:Rule
    val files = TemporaryFolder()

    @get:Rule
    val testTimeout: Timeout = Timeout.seconds(30)

    @Test
    fun retriesSameRequestAndDrainsNewSaveMadeDuringTransmission() = runBlocking {
        val requests = Channel<GameBackupRequest>(Channel.UNLIMITED)
        val release = CompletableDeferred<Unit>()
        var attempts = 0
        val fixture = Fixture(files.newFolder(), GameBackupRemote { request, _ ->
            requests.send(request)
            when (++attempts) {
                1 -> throw IOException("Connection lost")
                2 -> release.await()
            }
            request.confirm()
        })
        try {
            val ready = fixture.select("A")
            val first = requests.next()
            assertNull(withTimeoutOrNull(100) { requests.receive() })
            val retried = requests.next()
            assertEquals(first.requestId, retried.requestId)
            assertEquals(first.digest, retried.digest)

            val runId = ready.repository.restoreCommittedRun().currentFacts.runId
            ready.repository.dispatch(runId, ProgressEvent.TutorialCompleted)
            assertEquals(true, ready.repository.restoreCommittedRun().currentFacts.wip.progress.tutorialCompleted)
            release.complete(Unit)

            val updated = requests.next()
            assertEquals(1L, updated.baseServerVersion)
            assertEquals(runId, updated.current["current_run_id"])
            assertEquals(true, (updated.current["active_facts"] as Map<*, *>)["tutorial_completed"])
        } finally {
            fixture.close()
        }
    }

    @Test
    fun switchingCancelsOldSendAndOnlyResumesItForItsAccount() = runBlocking {
        val requests = Channel<GameBackupRequest>(Channel.UNLIMITED)
        val cancelled = CompletableDeferred<Unit>()
        var firstSend = true
        val fixture = Fixture(files.newFolder(), GameBackupRemote { request, _ ->
            requests.send(request)
            if (firstSend) {
                firstSend = false
                try {
                    awaitCancellation()
                } finally {
                    cancelled.complete(Unit)
                }
            }
            request.confirm()
        })
        try {
            fixture.select("A")
            val pending = requests.next()
            fixture.logout()
            withTimeout(5000) { cancelled.await() }
            fixture.select("B")
            assertEquals("B", requests.next().source.userId)
            fixture.select("A")
            val replay = requests.next()
            assertEquals(pending.source, replay.source)
            assertEquals(pending.requestId, replay.requestId)
            assertEquals(pending.digest, replay.digest)
            fixture.select("dev", development = true)
            assertNull(withTimeoutOrNull(150) { requests.receive() })
        } finally {
            fixture.close()
        }
    }

    @Test
    fun permissionDeniedAndConflictStopAutomaticAttemptsForTheReadySession() = runBlocking {
        val requests = Channel<GameBackupRequest>(Channel.UNLIMITED)
        val fixture = Fixture(files.newFolder(), GameBackupRemote { request, _ ->
            requests.send(request)
            if (request.source.userId == "denied") {
                throw SecurityException("Permission denied")
            }
            BackupReply.Conflict
        })
        try {
            for (uid in listOf("denied", "conflict")) {
                val ready = fixture.select(uid)
                assertEquals(uid, requests.next().source.userId)
                val runId = ready.repository.restoreCommittedRun().currentFacts.runId
                ready.repository.dispatch(runId, ProgressEvent.TutorialCompleted)
                assertNull(withTimeoutOrNull(1300) { requests.receive() })
            }
        } finally {
            fixture.close()
        }
    }

    private suspend fun Channel<GameBackupRequest>.next() = withTimeout(8000) { receive() }

    private class Fixture(directory: File, remote: GameBackupRemote) {
        @Volatile private var uid: String? = null
        private val saves = AccountLocalSaves(directory, { uid }, remote)

        suspend fun select(uid: String, development: Boolean = false): AccountSaveState.Ready {
            this.uid = uid
            saves.select(SaveSession(uid, development))
            return saves.state.value as AccountSaveState.Ready
        }

        suspend fun logout() {
            uid = null
            saves.select(null)
        }

        suspend fun close() {
            uid = null
            saves.close()
        }
    }
}

private fun GameBackupRequest.confirm() =
    BackupReply.Confirmed(requestId, digest, (baseServerVersion ?: 0) + 1L)
