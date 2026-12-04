package com.example.containment.save

import com.example.containment.story.CurrentRun
import com.example.containment.story.ProgressEvent
import com.example.containment.story.FinalChoice
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameBackupRecoveryTest {
    @get:Rule val folder = TemporaryFolder()
    private val account = SaveSession("recovery-alice", development = false)

    @Test
    fun confirmedJournalStillRestoresEndingsAddedAfterAnOlderInstallationSnapshot() = runBlocking {
        val remote = Server()
        val olderInstallation = folder.newFolder()
        withManualBackup(olderInstallation, remote) { _, _, backup ->
            assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
        }
        val ending = withAccount(folder.newFolder(), remote) { saves, ready ->
            finish(saves, ready, FinalChoice.RESET).also { remote.awaitHistory(account.uid, 1) }
        }
        val reads = remote.reads

        withAccount(olderInstallation, remote) { _, ready ->
            assertEquals(reads + 1, remote.reads)
            assertEquals(setOf(ending), ready.repository.restoreCommittedRun().completedRuns.keys)
        }
    }

    @Test
    fun confirmedSourceKeepsLocalProgressAheadOfItsLastServerBackup() = runBlocking {
        val remote = Server()
        val directory = folder.newFolder()
        val run = withManualBackup(directory, remote) { _, ready, backup ->
            assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
            val id = ready.repository.restoreCommittedRun().currentFacts.runId
            ready.repository.playThroughRequiredRecordsAndChoices(id)
            id
        }
        val reads = remote.reads
        withAccount(directory, remote) { _, ready ->
            assertEquals(reads + 1, remote.reads)
            val restored = ready.repository.restoreCommittedRun()
            assertEquals(run, restored.currentFacts.runId)
            assertTrue(restored.currentFacts.wip.progress.tutorialCompleted)
        }
    }

    @Test
    fun offlineKnownInstallationAllowsLocalPlayWithoutUploadingAndRetriesRecovery() = runBlocking {
        val remote = Server()
        val directory = folder.newFolder()
        withManualBackup(directory, remote) { _, _, backup ->
            assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
        }
        val serverBefore = remote.data.getValue(account.uid)
        remote.beforeRead = { throw IOException("offline") }
        withAccount(directory, remote) { saves, ready ->
            assertTrue(ready.recoveryPending)
            val run = ready.repository.restoreCommittedRun().currentFacts.runId
            ready.repository.dispatch(run, ProgressEvent.TutorialCompleted)
            assertTrue(ready.repository.restoreCommittedRun().currentFacts.wip.progress.tutorialCompleted)
            assertEquals(serverBefore, remote.data.getValue(account.uid))
            val reads = remote.reads
            remote.beforeRead = {}
            saves.select(account)
            val recovered = saves.state.value as AccountSaveState.Ready
            assertEquals(reads + 1, remote.reads)
            assertTrue(!recovered.recoveryPending)
            assertTrue(recovered.repository.restoreCommittedRun().currentFacts.wip.progress.tutorialCompleted)
        }
    }

    @Test
    fun offlineFallbackCannotSubmitEvenWhenCalledDirectly() = runBlocking {
        val remote = Server()
        val directory = folder.newFolder()
        withManualBackup(directory, remote) { _, _, backup ->
            assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
        }
        remote.beforeRead = { throw IOException("offline") }
        val job = SupervisorJob()
        withAccount(directory, remote) { saves, ready ->
            try {
                val backup = AccountGameBackup(folder.newFolder(), CoroutineScope(job + Dispatchers.IO),
                    saves, { account.uid }, remote)
                assertEquals(BackupSyncResult.INACTIVE, backup.syncOnce(ready))
            } finally {
                job.cancelAndJoin()
            }
        }
    }

    @Test
    fun knownJournalDoesNotMaskInvalidServerData() = runBlocking {
        val remote = Server()
        val directory = folder.newFolder()
        withManualBackup(directory, remote) { _, _, backup ->
            assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
        }
        val original = remote.data.getValue(account.uid)
        remote.beforeRead = { throw IllegalArgumentException("invalid server fixture") }
        val saves = AccountLocalSaves(directory, { account.uid }, remote)
        try {
            saves.select(account)
            assertEquals(AccountSaveState.Error, saves.state.value)
            assertEquals(original, remote.data.getValue(account.uid))
        } finally {
            saves.close()
        }
    }

    @Test
    fun repeatedLoginReadsAgainWithoutDuplicatingCompletedEndings() = runBlocking {
        val remote = Server()
        val directory = folder.newFolder()
        withAccount(directory, remote) { saves, ready ->
            finish(saves, ready, FinalChoice.RESET)
            remote.awaitHistory(account.uid, 1)
        }
        withAccount(directory, remote) { saves, ready ->
            val original = ready.repository.restoreCommittedRun()
            val reads = remote.reads
            saves.select(null)
            saves.select(account)
            val refreshed = (saves.state.value as AccountSaveState.Ready).repository.restoreCommittedRun()
            assertEquals(reads + 1, remote.reads)
            assertEquals(original.completedRuns.keys, refreshed.completedRuns.keys)
            assertEquals(original.revision, refreshed.revision)
        }
    }

    @Test
    fun reproducesLegacySourceConflictAndRecoversBothCompletedEndings() = runBlocking {
        val remote = Server()
        val original = folder.newFolder()
        val reinstall = folder.newFolder()
        val first = withAccount(original, remote) { saves, ready ->
            finish(saves, ready, FinalChoice.RESET).also { remote.awaitHistory(account.uid, 1) }
        }
        val identity = remote.data.getValue(account.uid).current["source_id"]

        // The old transport contract provided submit only. Reinstallation had no read path.
        val oldTransport = GameBackupRemote(remote::submit)
        val second = withAccount(reinstall, oldTransport) { saves, ready ->
            assertTrue(ready.repository.restoreCommittedRun().completedRuns.isEmpty())
            remote.conflict.await()
            finish(saves, ready, FinalChoice.RELEASE)
        }
        assertEquals(setOf(first), remote.data.getValue(account.uid).history.keys)

        // Upgrade an already affected installation without deleting either copy.
        withAccount(reinstall, remote) { _, ready ->
            assertEquals(setOf(first, second), ready.repository.restoreCommittedRun().completedRuns.keys)
            remote.awaitHistory(account.uid, 2)
        }
        assertEquals(identity, remote.data.getValue(account.uid).current["source_id"])
        withAccount(folder.newFolder(), remote) { _, ready ->
            assertEquals(setOf(first, second), ready.repository.restoreCommittedRun().completedRuns.keys)
        }
    }

    @Test
    fun firstReinstallRestoresThenBacksUpAnotherEndingAndSecondReinstallRestoresBoth() = runBlocking {
        val remote = Server()
        var originalOwner = ""
        val first = withAccount(folder.newFolder(), remote) { saves, ready ->
            originalOwner = ready.owner.id
            val weather = checkNotNull(saves.beginOptionalTask(ready, OptionalRunTask.WEATHER))
            assertTrue(saves.confirmOptionalTask(weather) is RunCommandResult.Committed)
            finish(saves, ready, FinalChoice.RESET).also { remote.awaitHistory(account.uid, 1) }
        }
        val original = remote.data.getValue(account.uid)
        val second = withAccount(folder.newFolder(), remote) { saves, ready ->
            assertNotEquals(originalOwner, ready.owner.id)
            val restored = ready.repository.restoreCommittedRun()
            assertEquals(CurrentRun.Completed(first), restored.current)
            assertTrue(restored.accountEvidence.weatherClueOwned)
            assertEquals(setOf(first), restored.completedRuns.keys)
            assertEquals(original, remote.data.getValue(account.uid))
            assertTrue(ready.repository.execute(RunCommand.Start("new", first, "second")) is RunCommandResult.Committed)
            finish(saves, ready, FinalChoice.RELEASE).also { remote.awaitHistory(account.uid, 2) }
        }
        val updated = remote.data.getValue(account.uid)
        assertEquals(original.current["local_owner_id"], updated.current["local_owner_id"])
        assertEquals(original.current["source_id"], updated.current["source_id"])
        assertEquals(original.history[first], updated.history[first])
        assertNotEquals(updated.history[first]?.get("ending_id"), updated.history[second]?.get("ending_id"))
        withAccount(folder.newFolder(), remote) { _, ready ->
            val restored = ready.repository.restoreCommittedRun()
            assertEquals(setOf(first, second), restored.completedRuns.keys)
            assertTrue(restored.accountEvidence.weatherClueOwned)
        }
    }

    @Test
    fun networkFailureAndAccountSwitchCannotUploadAnUnrecoveredSave() = runBlocking {
        val remote = Server()
        val first = withAccount(folder.newFolder(), remote) { saves, ready ->
            finish(saves, ready, FinalChoice.RESET).also { remote.awaitHistory(account.uid, 1) }
        }
        val original = remote.data.getValue(account.uid)
        val dir = folder.newFolder()
        var uid = account.uid
        val blockedRead = CompletableDeferred<Unit>()
        val releaseRead = CompletableDeferred<Unit>()
        remote.beforeRead = { throw IOException("fixture unavailable") }
        val saves = AccountLocalSaves(dir, { uid }, remote)
        try {
            saves.select(account)
            assertEquals(AccountSaveState.Error, saves.state.value)
            assertEquals(original, remote.data.getValue(account.uid))

            remote.beforeRead = {
                blockedRead.complete(Unit)
                releaseRead.await()
            }
            coroutineScope {
                val pending = async { saves.select(account) }
                withTimeout(5000) { blockedRead.await() }
                assertEquals(AccountSaveState.Preparing, saves.state.value)
                assertEquals(original, remote.data.getValue(account.uid))
                uid = "recovery-bob"
                releaseRead.complete(Unit)
                pending.await()
            }
            assertEquals(AccountSaveState.Inactive, saves.state.value)
            remote.beforeRead = {}
            saves.select(SaveSession(uid, development = false))
            val bob = saves.state.value as AccountSaveState.Ready
            assertTrue(bob.repository.restoreCommittedRun().completedRuns.isEmpty())
            assertEquals(original, remote.data.getValue(account.uid))

            uid = account.uid
            saves.select(account)
            val restored = saves.state.value as AccountSaveState.Ready
            assertEquals(setOf(first), restored.repository.restoreCommittedRun().completedRuns.keys)
        } finally {
            saves.close()
        }
    }

    @Test
    fun divergentActiveRunsArePreservedAndNeverRebasedWithoutPolicy() = runBlocking {
        val remote = Server()
        val local = folder.newFolder()
        withAccount(folder.newFolder(), remote) { _, _ -> remote.awaitCurrent(account.uid) }
        val original = remote.data.getValue(account.uid)
        val localRun = withAccount(local, GameBackupRemote(remote::submit)) { _, ready ->
            val id = ready.repository.restoreCommittedRun().currentFacts.runId
            ready.repository.playThroughRequiredRecordsAndChoices(id)
            remote.conflict.await()
            id
        }
        val saves = AccountLocalSaves(local, { account.uid }, remote)
        try {
            saves.select(account)
            assertEquals(AccountSaveState.Conflict, saves.state.value)
            assertEquals(original, remote.data.getValue(account.uid))
        } finally {
            saves.close()
        }
        withAccount(local, GameBackupRemote(remote::submit)) { _, ready ->
            assertEquals(localRun, ready.repository.restoreCommittedRun().currentFacts.runId)
        }
    }

    @Test
    fun restoreRejectsForeignIdentityWrongVersionAndMissingCompletedReference(): Unit = runBlocking {
        val remote = Server()
        withAccount(folder.newFolder(), remote) { saves, ready ->
            finish(saves, ready, FinalChoice.RESET)
            remote.awaitHistory(account.uid, 1)
        }
        val saved = remote.data.getValue(account.uid)
        val decoded = decodeGameBackup(account.uid, saved.current, saved.history)
        val deduplicated = mergeRecoveredBackup(decoded.snapshot, decoded.snapshot)
        assertEquals(saved.history, GameBackupPayload(decoded.source, deduplicated).history)
        assertThrows(IllegalArgumentException::class.java) {
            decodeGameBackup("recovery-bob", saved.current, saved.history)
        }
        assertThrows(IllegalArgumentException::class.java) {
            decodeGameBackup(account.uid, saved.current + ("local_schema_version" to 99L), saved.history)
        }
        assertThrows(IllegalArgumentException::class.java) {
            decodeGameBackup(account.uid, saved.current, emptyMap())
        }
    }

    @Test
    fun oldSnapshotAdvancesPastItsCompletedRunWithoutDuplicatingHistory() = runBlocking {
        for (startNext in listOf(false, true)) {
            val (stale, remote, completedId) = staleSnapshotWithLaterCompletion(startNext)
            val expected = remote.data.getValue(account.uid)
            withAccount(stale, remote) { saves, ready ->
                val restored = ready.repository.restoreCommittedRun()
                assertEquals(setOf(completedId), restored.completedRuns.keys)
                assertEquals(!startNext, restored.current is CurrentRun.Completed)
                if (startNext) assertTrue(restored.currentFacts.runId != completedId)
                val revision = restored.revision
                saves.select(account)
                assertEquals(revision, ready.repository.restoreCommittedRun().revision)
            }
            withAccount(stale, remote) { _, ready ->
                assertEquals(setOf(completedId), ready.repository.restoreCommittedRun().completedRuns.keys)
            }
            assertEquals(expected.history, remote.data.getValue(account.uid).history)
        }
    }

    @Test
    fun oldSnapshotWithConflictingChoiceCannotDiscardItsLocalBranch() = runBlocking {
        val (stale, remote, completedId) = staleSnapshotWithLaterCompletion(true)
        withManualBackup(stale, remote) { _, ready, _ ->
            val repo = ready.repository
            repo.dispatch(completedId, ProgressEvent.TutorialCompleted)
            repo.execute(RunCommand.ConfirmIntroMessageRead(completedId))
            assertTrue(repo.execute(RunCommand.Choose(completedId,
                com.example.containment.story.DialogueId.D1, com.example.containment.story.ChoiceId.C)) is RunCommandResult.Committed)
        }
        val before = remote.data.getValue(account.uid)
        val saves = AccountLocalSaves(stale, { account.uid }, remote)
        try {
            saves.select(account)
            assertEquals(AccountSaveState.Conflict, saves.state.value)
            assertEquals(before, remote.data.getValue(account.uid))
        } finally { saves.close() }
        withManualBackup(stale, remote) { _, ready, _ ->
            assertEquals(com.example.containment.story.ChoiceId.C,
                ready.repository.restoreCommittedRun().currentFacts.record.choices[com.example.containment.story.DialogueId.D1])
        }
    }

    private suspend fun staleSnapshotWithLaterCompletion(startNext: Boolean): Triple<File, Server, String> {
        val remote = Server()
        val directory = folder.newFolder()
        val stale = folder.newFolder()
        val runId = withManualBackup(directory, remote) { _, ready, backup ->
            val id = ready.repository.restoreCommittedRun().currentFacts.runId
            assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
            id
        }
        check(directory.copyRecursively(stale, overwrite = true))
        withManualBackup(stale, remote) { _, ready, _ ->
            assertEquals(com.example.containment.story.ProgressEventResult.Applied,
                ready.repository.dispatch(runId, ProgressEvent.TutorialCompleted))
        }
        withManualBackup(directory, remote) { saves, ready, backup ->
            assertEquals(runId, finish(saves, ready, FinalChoice.RESET))
            assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
            if (startNext) {
                assertTrue(ready.repository.execute(RunCommand.Start("after-completion", runId, "next-run")) is RunCommandResult.Committed)
                ready.repository.dispatch("next-run", ProgressEvent.TutorialCompleted)
                assertEquals(BackupSyncResult.CONFIRMED, backup.syncOnce())
            }
        }
        return Triple(stale, remote, runId)
    }

    private suspend fun finish(saves: AccountLocalSaves, ready: AccountSaveState.Ready, choice: FinalChoice): String {
        val repo = ready.repository
        val runId = repo.restoreCommittedRun().currentFacts.runId
        repo.playThroughRequiredRecordsAndChoices(runId)
        assertTrue(repo.execute(RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS))
            is RunCommandResult.Committed)
        assertTrue(repo.execute(RunCommand.SelectFinal(runId, choice)) is RunCommandResult.Committed)
        val request = checkNotNull(saves.beginFinalOperation(ready, runId, choice))
        assertTrue(saves.confirmFinalOperation(request, 100L) is RunCommandResult.Committed)
        return runId
    }

    private suspend fun <T> withAccount(
        directory: File,
        remote: GameBackupRemote,
        block: suspend (AccountLocalSaves, AccountSaveState.Ready) -> T,
    ): T {
        val saves = AccountLocalSaves(directory, { account.uid }, remote)
        try {
            saves.select(account)
            return block(saves, saves.state.value as AccountSaveState.Ready)
        } finally {
            saves.close()
        }
    }

    private suspend fun <T> withManualBackup(
        directory: File,
        remote: GameBackupRemote,
        block: suspend (AccountLocalSaves, AccountSaveState.Ready, AccountGameBackup) -> T,
    ): T {
        val job = SupervisorJob()
        val saves = AccountLocalSaves(directory, authenticatedUid = { account.uid })
        try {
            saves.select(account)
            val backup = AccountGameBackup(directory, CoroutineScope(job + Dispatchers.IO), saves,
                { account.uid }, remote)
            return block(saves, saves.state.value as AccountSaveState.Ready, backup)
        } finally {
            saves.close()
            job.cancelAndJoin()
        }
    }

    private data class ServerSave(
        val current: Map<String, Any?>,
        val history: Map<String, Map<String, Any?>>,
    )

    private class Server : GameBackupRemote, GameBackupRecoveryRemote {
        private val mutex = Mutex()
        @Volatile var data: Map<String, ServerSave> = emptyMap()
            private set
        var beforeRead: suspend () -> Unit = {}
        var reads = 0
            private set
        val conflict = CompletableDeferred<Unit>()

        override suspend fun readRecovery(uid: String, isCurrent: () -> Boolean): RecoveredGameBackup? {
            reads++
            beforeRead()
            return data[uid]?.let { decodeGameBackup(uid, it.current, it.history) }
        }

        override suspend fun submit(request: GameBackupRequest, isCurrent: () -> Boolean): BackupReply = mutex.withLock {
            val uid = request.source.userId
            if (!isCurrent()) return@withLock BackupReply.Conflict
            val previous = data[uid]
            val version = previous?.current?.get("server_version") as? Long
            if (previous != null && (previous.current["source_id"] != request.source.sourceId ||
                    previous.current["local_owner_id"] != request.source.localOwnerId ||
                    previous.current["local_revision"] as Long > request.current["local_revision"] as Long ||
                    version != request.baseServerVersion)
            ) {
                conflict.complete(Unit)
                return@withLock BackupReply.Conflict
            }
            val history = previous?.history.orEmpty()
            check(request.history.all { (id, value) -> history[id]?.let { it == value } ?: true })
            val next = (version ?: 0L) + 1L
            val current = request.current + mapOf(
                "server_version" to next, "last_backup_request_id" to request.requestId,
                "request_digest" to request.digest,
            )
            data = data + (uid to ServerSave(current, history + request.history))
            BackupReply.Confirmed(request.requestId, request.digest, next)
        }

        suspend fun awaitCurrent(uid: String) = withTimeout(10_000) {
            while (data[uid] == null) delay(10)
        }

        suspend fun awaitHistory(uid: String, count: Int) = withTimeout(10_000) {
            while (data[uid]?.history?.size != count) delay(10)
        }
    }
}
