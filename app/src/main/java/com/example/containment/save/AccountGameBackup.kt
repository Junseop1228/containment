package com.example.containment.save

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.containment.story.ProgressStorageConflictException
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressCodec
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

internal class GameBackupRequest(
    val source: BackupSource,
    val requestId: String,
    val baseServerVersion: Long?,
    private val snapshot: RunProgress,
    historyIds: Set<String>,
) {
    val historyIds = historyIds.toSet()
    private val payload = GameBackupPayload(source, snapshot)

    // Return independent wire values so a transport cannot mutate the durable request.
    val current get() = GameBackupPayload(source, snapshot).current
    val history get() = GameBackupPayload(source, snapshot).history.filterKeys(historyIds::contains)
    val digest = backupDigest(listOf(baseServerVersion, payload.current, payload.history.filterKeys(historyIds::contains)))

    fun completedReference(): Map<String, Any?>? =
        (current["completed_run_id"] as? String)?.let { GameBackupPayload(source, snapshot).history.getValue(it) }

    fun encodeSnapshot(): ByteArray = RunProgressCodec.encode(snapshot)
}

internal sealed interface BackupReply {
    data class Confirmed(val requestId: String, val digest: String, val serverVersion: Long) : BackupReply
    data object Conflict : BackupReply
}

internal fun interface GameBackupRemote {
    /**
     * Bind document paths to request.source.userId. Recheck isCurrent before each attempt,
     * including transaction retries. Replays must return the prior receipt without writing.
     */
    suspend fun submit(request: GameBackupRequest, isCurrent: () -> Boolean): BackupReply
}

internal enum class BackupSyncResult { INACTIVE, UP_TO_DATE, CONFIRMED, CONFLICT }

// Five creates use at most 15 rule document accesses, plus one for a completed current reference.
internal const val MAX_BACKUP_HISTORY_PER_REQUEST = 5

/** Single owner per directory. Keep its DataStore scope alive until all calls have stopped. */
internal class AccountGameBackup(
    directory: File,
    scope: CoroutineScope,
    private val saves: AccountLocalSaves,
    private val authenticatedUid: () -> String?,
    private val remote: GameBackupRemote,
    private val maxHistoryPerRequest: Int = MAX_BACKUP_HISTORY_PER_REQUEST,
) {
    init {
        require(maxHistoryPerRequest in 1..MAX_BACKUP_HISTORY_PER_REQUEST)
    }

    private val journal: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = scope) {
        File(directory, "game_backup.preferences_pb")
    }
    private val mutex = Mutex()

    /** Refresh the archive on account selection; false permits local play without uploads. */
    suspend fun recoverBeforeReady(
        ready: AccountSaveState.Ready,
        allowLocalFallback: Boolean = false,
        isCurrent: () -> Boolean,
    ): Boolean = mutex.withLock {
        val recovery = remote as? GameBackupRecoveryRemote ?: return@withLock true
        val uid = ready.session.uid
        fun checkCurrent() {
            if (!isCurrent() || authenticatedUid() != uid) throw IOException("Backup session changed.")
        }
        checkCurrent()
        val identity = backupDigest(listOf(uid, ready.owner.id))
        val sourceKey = stringPreferencesKey("source_$identity")
        val wireOwnerKey = stringPreferencesKey("wire_owner_$identity")
        val before = journal.data.first()
        val previousSource = before[sourceKey]
        val previousKeys = previousSource?.let { BackupKeys(backupDigest(listOf(uid, ready.owner.id, it))) }
        val confirmedVersion = previousKeys?.let { before[it.serverVersion] }
        val server = try {
            val response = withTimeoutOrNull(15_000) { Result.success(recovery.readRecovery(uid, isCurrent)) }
                ?: throw IOException("Backup recovery timed out.")
            response.getOrThrow()
        } catch (error: Exception) {
            checkCurrent()
            if ((allowLocalFallback || confirmedVersion != null) && error.isTransientBackupFailure()) {
                return@withLock false
            }
            throw error
        }
        checkCurrent()
        if (server == null) {
            if (confirmedVersion != null) throw ProgressStorageConflictException()
            return@withLock true
        }
        require(server.source.userId == uid)
        val sameSource = previousSource == server.source.sourceId &&
            (before[wireOwnerKey] ?: ready.owner.id) == server.source.localOwnerId
        if (previousKeys != null && sameSource &&
            before[previousKeys.requestId] == server.requestId && before[previousKeys.requestDigest] == server.digest
        ) return@withLock true // Replay the durable request to acknowledge its prior commit.

        if (sameSource && confirmedVersion != null && server.serverVersion < confirmedVersion) {
            throw ProgressStorageConflictException()
        }

        val local = ready.repository.readBackupSnapshot()
        val merged = mergeRecoveredBackup(
            local,
            server.snapshot,
            retainLocalCurrent = sameSource && confirmedVersion != null,
        )
        checkCurrent()
        val restored = ready.repository.installRecoveredBackup(merged, isCurrent)
        checkCurrent()
        val offset = maxOf(0L, server.snapshot.revision - restored.revision)
        val keys = BackupKeys(backupDigest(listOf(uid, ready.owner.id, server.source.sourceId)))
        val payload = GameBackupPayload(server.source, server.snapshot)
        journal.edit {
            checkCurrent()
            previousKeys?.clearPending(it)
            it[sourceKey] = server.source.sourceId
            it[wireOwnerKey] = server.source.localOwnerId
            it[keys.revisionOffset] = offset
            it[keys.serverVersion] = server.serverVersion
            it[keys.confirmedCurrent] = backupDigest(payload.current)
            it[keys.confirmedHistory] = payload.history.values.map(::backupDigest).toSet()
        }
        true
    }

    /** Submit at most one request. A subsequent call scans the latest disk state after confirmation. */
    suspend fun syncOnce(expectedReady: AccountSaveState.Ready? = null): BackupSyncResult = mutex.withLock {
        val ready = saves.state.value as? AccountSaveState.Ready
            ?: return@withLock BackupSyncResult.INACTIVE
        if (ready.recoveryPending) return@withLock BackupSyncResult.INACTIVE
        if (expectedReady != null && ready !== expectedReady) return@withLock BackupSyncResult.INACTIVE
        val uid = ready.session.uid
        val ownerId = ready.owner.id
        fun isCurrent() = !ready.session.development && saves.state.value === ready && authenticatedUid() == uid
        if (!isCurrent()) return@withLock BackupSyncResult.INACTIVE

        val identity = backupDigest(listOf(uid, ownerId))
        val sourceKey = stringPreferencesKey("source_$identity")
        val journalBefore = journal.data.first()
        val sourceId = journalBefore[sourceKey] ?: UUID.randomUUID().toString()
        val source = BackupSource(uid, journalBefore[stringPreferencesKey("wire_owner_$identity")] ?: ownerId, sourceId)
        val keys = BackupKeys(backupDigest(listOf(uid, ownerId, sourceId)))

        val request = if (journalBefore[keys.requestId] != null) {
            check(journalBefore[keys.schemaVersion] == BACKUP_SCHEMA_VERSION)
            GameBackupRequest(
                source,
                checkNotNull(journalBefore[keys.requestId]),
                journalBefore[keys.serverVersion],
                RunProgressCodec.decode(checkNotNull(journalBefore[keys.snapshot])),
                checkNotNull(journalBefore[keys.historyIds]),
            ).also { check(it.digest == journalBefore[keys.requestDigest]) }
        } else {
            val local = ready.repository.readBackupSnapshot()
            val snapshot = local.backupSnapshot(source.localOwnerId,
                Math.addExact(local.revision, journalBefore[keys.revisionOffset] ?: 0L))
            if (!isCurrent()) return@withLock BackupSyncResult.INACTIVE
            val payload = GameBackupPayload(source, snapshot)
            val confirmedHistory = journalBefore[keys.confirmedHistory].orEmpty()
            val missing = payload.history.filterValues { backupDigest(it) !in confirmedHistory }
            if (missing.isEmpty() && backupDigest(payload.current) == journalBefore[keys.confirmedCurrent]) {
                return@withLock BackupSyncResult.UP_TO_DATE
            }
            val currentReference = payload.current["completed_run_id"] as? String
            val priority = currentReference?.takeIf(missing::containsKey)
            val historyIds = (listOfNotNull(priority) + missing.keys.filterNot { it == priority }.sorted())
                .take(maxHistoryPerRequest).toSet()
            GameBackupRequest(source, UUID.randomUUID().toString(), journalBefore[keys.serverVersion], snapshot, historyIds)
                .also { pending ->
                    journal.edit {
                        it[sourceKey] = sourceId
                        it[keys.schemaVersion] = BACKUP_SCHEMA_VERSION
                        it[keys.requestId] = pending.requestId
                        it[keys.requestDigest] = pending.digest
                        it[keys.snapshot] = pending.encodeSnapshot()
                        it[keys.historyIds] = pending.historyIds
                    }
                }
        }

        if (!isCurrent()) return@withLock BackupSyncResult.INACTIVE
        val reply = remote.submit(request, ::isCurrent)
        if (!isCurrent()) return@withLock BackupSyncResult.INACTIVE
        when (reply) {
            BackupReply.Conflict -> BackupSyncResult.CONFLICT
            is BackupReply.Confirmed -> {
                check(reply.requestId == request.requestId && reply.digest == request.digest)
                check(reply.serverVersion == Math.addExact(request.baseServerVersion ?: 0L, 1L))
                journal.edit {
                    if (!isCurrent()) return@edit
                    it[keys.serverVersion] = reply.serverVersion
                    it[keys.confirmedCurrent] = backupDigest(request.current)
                    it[keys.confirmedHistory] =
                        it[keys.confirmedHistory].orEmpty() + request.history.values.map(::backupDigest)
                    keys.clearPending(it)
                }
                if (isCurrent()) BackupSyncResult.CONFIRMED else BackupSyncResult.INACTIVE
            }
        }
    }

    private class BackupKeys(namespace: String) {
        val serverVersion = longPreferencesKey("server_version_$namespace")
        val revisionOffset = longPreferencesKey("wire_revision_offset_$namespace")
        val schemaVersion = longPreferencesKey("pending_schema_$namespace")
        val requestId = stringPreferencesKey("pending_id_$namespace")
        val requestDigest = stringPreferencesKey("pending_digest_$namespace")
        val snapshot = byteArrayPreferencesKey("pending_snapshot_$namespace")
        val historyIds = stringSetPreferencesKey("pending_history_$namespace")
        val confirmedCurrent = stringPreferencesKey("confirmed_current_$namespace")
        val confirmedHistory = stringSetPreferencesKey("confirmed_history_$namespace")

        fun clearPending(prefs: MutablePreferences) {
            prefs.remove(requestId)
            prefs.remove(requestDigest)
            prefs.remove(snapshot)
            prefs.remove(historyIds)
            prefs.remove(schemaVersion)
        }
    }
}
