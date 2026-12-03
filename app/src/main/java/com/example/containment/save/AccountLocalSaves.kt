package com.example.containment.save

import androidx.datastore.core.CorruptionException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.P4AnswerJudge
import com.example.containment.judge.P4AnswerResult
import com.example.containment.story.AccountEndingConditions
import com.example.containment.story.ConfirmAccountEvidence
import com.example.containment.story.ConfirmP4Completion
import com.example.containment.story.CurrentRun
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.DialogueAccess
import com.example.containment.story.DialogueAccessRules
import com.example.containment.story.DialogueId
import com.example.containment.story.EndingRules
import com.example.containment.story.FinalChoice
import com.example.containment.story.InitializationState
import com.example.containment.story.LocalRunOwner
import com.example.containment.story.MessageId
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressEventResult
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressStorageConflictException
import com.example.containment.story.PuzzleId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunProgressCodec
import com.example.containment.story.SaveStatus
import com.example.containment.story.SpecialChoice
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.WipAccessRules
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SaveSession(val uid: String, val development: Boolean)

data class SpecialChoiceAvailability(
    val available: Set<SpecialChoice>,
    val confirmed: Set<SpecialChoice>,
)

enum class OptionalRunTask(internal val condition: VerifiedRunCondition) {
    LOCATION(VerifiedRunCondition.LOCATION_TASK),
    WEATHER(VerifiedRunCondition.WEATHER_CLUE),
    EXTERNAL_RECORD(VerifiedRunCondition.OTHER_RECORD_LINKED),
}

/** Captured before asking C to verify the selected task. Keep it with that request. */
class OptionalRunTaskRequest internal constructor(
    internal val ready: AccountSaveState.Ready,
    internal val runId: String,
    internal val task: OptionalRunTask,
)

/** One listening attempt's account, run, and independently invalidated screen token. */
class P4CompletionRequest internal constructor(
    internal val ready: AccountSaveState.Ready,
    internal val runId: String,
    internal val entryActive: StateFlow<Boolean>,
)

/** Retain this request with the physical operation and any retry. */
class FinalOperationRequest internal constructor(
    internal val ready: AccountSaveState.Ready,
    val runId: String,
    val choice: FinalChoice,
) {
    internal var completion: RunCommand.Complete? = null
}

sealed interface AccountSaveState {
    data object Preparing : AccountSaveState
    data object Inactive : AccountSaveState
    data class ConsentRequired(val session: SaveSession, val requestId: String) : AccountSaveState
    data class Ready(
        val session: SaveSession,
        val owner: LocalRunOwner,
        val repository: ProgressRepository,
        internal val recoveryPending: Boolean = false,
    ) : AccountSaveState
    data object Conflict : AccountSaveState
    data object Error : AccountSaveState
}

/** Single process owner for the registry and the currently selected repository. */
class AccountLocalSaves(
    private val directory: File,
    private val authenticatedUid: (() -> String?)? = null,
    private val storageFactory: (File, CoroutineScope) -> DataStoreProgressStorage = { file, scope ->
        DataStoreProgressStorage(
            PreferenceDataStoreFactory.create(scope = scope) { file }
        )
    }
) {
    private val mutex = Mutex()
    private val registryJob = SupervisorJob()
    private val scope = CoroutineScope(registryJob + Dispatchers.IO)
    private val registry = PreferenceDataStoreFactory.create(scope = scope) {
        File(directory, "account_bindings.preferences_pb")
    }
    private val guestUid = stringPreferencesKey("guest_uid")
    private val transfer = byteArrayPreferencesKey("transfer")
    private val mutableState = MutableStateFlow<AccountSaveState>(AccountSaveState.Inactive)
    val state = mutableState.asStateFlow()
    private var opened: OpenSave? = null
    private var backupJob: kotlinx.coroutines.Job? = null
    private var accountBackup: AccountGameBackup? = null
    private val selections = AtomicLong()

    internal constructor(
        directory: File,
        authenticatedUid: () -> String?,
        remote: GameBackupRemote,
        maxHistoryPerRequest: Int = MAX_BACKUP_HISTORY_PER_REQUEST,
    ) : this(directory, authenticatedUid) {
        val backup = AccountGameBackup(directory, scope, this, authenticatedUid, remote, maxHistoryPerRequest)
        accountBackup = backup
        backupJob = backup.startAutomatic(scope, state)
    }

    private class OpenSave(
        file: File,
        storageFactory: (File, CoroutineScope) -> DataStoreProgressStorage,
        canAcknowledgeMessage: (ProgressRepository) -> Boolean,
    ) {
        private val job = SupervisorJob()
        private val scope = CoroutineScope(job + Dispatchers.IO)
        val storage = storageFactory(file, scope)
        val repository = ProgressRepository(storage, canAcknowledgeMessage = canAcknowledgeMessage)

        suspend fun close() {
            repository.close()
            job.cancelAndJoin()
        }
    }

    private fun open(name: String) = OpenSave(File(directory, "$name.preferences_pb"), storageFactory) { repository ->
        val ready = state.value as? AccountSaveState.Ready
        ready != null && ready.repository === repository && isCurrent(ready)
    }

    suspend fun close() = mutex.withLock {
        mutableState.value = AccountSaveState.Inactive
        backupJob?.cancelAndJoin()
        opened?.close()
        opened = null
        registryJob.cancelAndJoin()
    }

    suspend fun select(
        session: SaveSession?,
        consentRequest: AccountSaveState.ConsentRequired? = null,
    ) = selectLocked(session, consentRequest, state.value as? AccountSaveState.Ready, selections.incrementAndGet())

    private suspend fun selectLocked(
        session: SaveSession?,
        consentRequest: AccountSaveState.ConsentRequired?,
        expectedReady: AccountSaveState.Ready?,
        selection: Long,
    ) = mutex.withLock {
        if (consentRequest != null &&
            (consentRequest.session != session || mutableState.value !== consentRequest)
        ) {
            return@withLock
        }
        val ready = state.value as? AccountSaveState.Ready
        if (ready != null && ready.session == session && !ready.recoveryPending) {
            if (ready === expectedReady) retryReadyRead(ready)
            return@withLock
        }
        mutableState.value = AccountSaveState.Preparing
        try {
            opened?.close()
            opened = null
            mutableState.value = if (session == null) AccountSaveState.Inactive
                else prepare(session, consentRequest != null, selection)
        } catch (error: CancellationException) {
            throw error
        } catch (_: ProgressStorageConflictException) {
            mutableState.value = AccountSaveState.Conflict
        } catch (_: Exception) {
            mutableState.value = AccountSaveState.Error
        }
    }

    /** Retries an I/O initialization failure without reopening or replacing the captured save. */
    suspend fun retryLocalSave(ready: AccountSaveState.Ready): Boolean = mutex.withLock {
        retryReadyRead(ready)
    }

    private suspend fun retryReadyRead(ready: AccountSaveState.Ready): Boolean {
        if (!isCurrent(ready)) return false
        val failure = ready.repository.initializationState.value as? InitializationState.Error ?: return false
        if (failure.cause !is IOException || failure.cause is CorruptionException) return false
        val result = ready.repository.loadInitialData()
        return isCurrent(ready) && result is InitializationState.Ready
    }

    /** Call after the exact body is visible. Publish screen validity to the flow from the UI thread. */
    suspend fun confirmDisplayedMessage(
        ready: AccountSaveState.Ready,
        runId: String,
        messageId: MessageId,
        entryActive: StateFlow<Boolean>,
    ): RunCommandResult = mutex.withLock {
        fun isCurrentEntry() = isCurrent(ready) && entryActive.value
        val inactive = RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
        if (!isCurrentEntry()) return@withLock inactive
        val result = ready.repository.confirmMessageAcknowledgement(runId, messageId, ::isCurrentEntry)
        if (isCurrentEntry()) result else inactive
    }

    /** Called only after a record body is rendered in the captured resumed entry. */
    suspend fun confirmDisplayedRecord(
        ready: AccountSaveState.Ready,
        runId: String,
        event: ProgressEvent,
        entryActive: StateFlow<Boolean>,
    ): ProgressEventResult = mutex.withLock {
        fun current() = isCurrent(ready) && entryActive.value
        if (!current()) return@withLock ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.NOT_INITIALIZED)
        if (event !is ProgressEvent.RecordViewed &&
            event != ProgressEvent.P4ResultViewed) {
            return@withLock ProgressEventResult.Rejected(
                ProgressEventResult.Prerequisite.STORAGE_VALIDATION)
        }
        ready.repository.dispatchForCurrentRun(runId, event, ::current)
    }

    suspend fun confirmNotificationShown(
        ready: AccountSaveState.Ready, runId: String, messageId: MessageId,
        entryActive: StateFlow<Boolean>,
    ): RunCommandResult = mutex.withLock {
        executeForCurrentRun(ready, RunCommand.NotificationShown(runId, messageId)) { entryActive.value }
    }

    /** Returns null when the conversation screen's session or run is no longer current. */
    fun dialogueStatus(ready: AccountSaveState.Ready, runId: String, dialogue: DialogueId): DialogueAccess? {
        if (!isCurrent(ready)) return null
        val progress = ready.repository.runProgress.value ?: return null
        if (progress.currentFacts.runId != runId) return null
        return DialogueAccessRules.status(progress, dialogue)
    }

    /** Submit with the screen's original Ready and run ID; retry with the same command. */
    suspend fun submitDialogueChoice(
        ready: AccountSaveState.Ready,
        command: RunCommand.Choose,
    ): RunCommandResult = mutex.withLock {
        executeForCurrentRun(ready, command)
    }

    /** Reads the active run's committed special choices and currently available options. */
    fun specialChoices(ready: AccountSaveState.Ready, runId: String): SpecialChoiceAvailability? {
        if (!isCurrent(ready) || ready.repository.initializationState.value !is InitializationState.Ready) return null
        val progress = ready.repository.runProgress.value ?: return null
        val facts = (progress.current as? CurrentRun.Active)?.facts ?: return null
        if (facts.runId != runId) return null
        val confirmed = facts.record.specialChoices
        val conditions = progress.specialChoiceConditions()
        val available = SpecialChoice.entries.filterTo(mutableSetOf()) {
            it !in confirmed && EndingRules.specialAllowed(it, facts.record, conditions)
        }
        return SpecialChoiceAvailability(available, confirmed)
    }

    suspend fun submitSpecialChoice(
        ready: AccountSaveState.Ready,
        command: RunCommand.Special,
    ): RunCommandResult = mutex.withLock {
        executeForCurrentRun(ready, command)
    }

    /** Bind before listening, using an entry token which is permanently false after exit or pause. */
    fun beginP4Completion(
        ready: AccountSaveState.Ready,
        runId: String,
        entryActive: StateFlow<Boolean>,
    ): P4CompletionRequest? {
        if (!entryActive.value || !isCurrent(ready)) return null
        val repository = ready.repository
        val facts = (repository.runProgress.value?.current as? CurrentRun.Active)?.facts ?: return null
        if (facts.runId != runId || repository.initializationState.value !is InitializationState.Ready ||
            repository.pendingSave.value != null || repository.saveStatus.value !is SaveStatus.Saved ||
            !WipAccessRules.canAccessP4(facts)
        ) return null
        return P4CompletionRequest(ready, runId, entryActive)
    }

    /** No transcript is persisted. Retry a failed write with the same request and match. */
    suspend fun confirmP4Completion(
        request: P4CompletionRequest,
        result: P4AnswerResult,
    ): RunCommandResult = mutex.withLock {
        val inactive = RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
        fun entryIsCurrent() = request.entryActive.value && isCurrent(request.ready)
        if (!entryIsCurrent()) return@withLock inactive
        if (result !is P4AnswerResult.Match ||
            P4AnswerJudge().evaluate(listOf(result.hypothesis)) !is P4AnswerResult.Match
        ) return@withLock RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST)
        val committed = executeForCurrentRun(request.ready, ConfirmP4Completion(request.runId), ::entryIsCurrent)
        if (entryIsCurrent()) committed else inactive
    }

    /** Binds an optional task to the exact Ready session and active run that started it. */
    suspend fun beginOptionalTask(
        ready: AccountSaveState.Ready,
        task: OptionalRunTask,
    ): OptionalRunTaskRequest? = mutex.withLock {
        if (!isCurrent(ready) || (ready.session.development && task == OptionalRunTask.EXTERNAL_RECORD)) {
            return@withLock null
        }
        val current = ready.repository.runProgress.value?.current as? CurrentRun.Active ?: return@withLock null
        OptionalRunTaskRequest(ready, current.facts.runId, task)
    }

    /** Submit only a verified success. Retry a failed save with the same request. */
    suspend fun confirmOptionalTask(request: OptionalRunTaskRequest): RunCommandResult =
        confirmOptionalTask(request) { true }

    internal suspend fun confirmOptionalTask(
        request: OptionalRunTaskRequest,
        isEntryCurrent: () -> Boolean,
    ): RunCommandResult {
        if (request.task == OptionalRunTask.EXTERNAL_RECORD) {
            return RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST)
        }
        return commitOptionalTask(request, isEntryCurrent)
    }

    /** Accepts only C's successful external-record event for the original request. */
    internal suspend fun confirmVerifiedExternalRecord(
        request: OptionalRunTaskRequest,
        event: OptionalTaskEvent.ExternalRecordLinked,
        isEntryCurrent: () -> Boolean,
    ): RunCommandResult {
        if (request.task != OptionalRunTask.EXTERNAL_RECORD || request.ready.session.development ||
            event.otherUid.isBlank() || event.otherUid == request.ready.session.uid
        ) return RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST)
        return commitOptionalTask(request, isEntryCurrent)
    }

    private suspend fun commitOptionalTask(
        request: OptionalRunTaskRequest,
        isEntryCurrent: () -> Boolean,
    ): RunCommandResult = mutex.withLock {
        val condition = request.task.condition
        val command = if (!request.ready.session.development && request.task != OptionalRunTask.LOCATION) {
            ConfirmAccountEvidence(request.runId, condition)
        } else {
            RunCommand.ConfirmCondition(request.runId, condition)
        }
        executeForCurrentRun(request.ready, command, isEntryCurrent)
    }

    internal fun isOptionalTaskCurrent(request: OptionalRunTaskRequest): Boolean =
        isCurrent(request.ready) &&
            (request.ready.repository.runProgress.value?.current as? CurrentRun.Active)
                ?.facts?.runId == request.runId

    /** Starts only after both the required progress and the selected direction are committed. */
    suspend fun beginFinalOperation(
        ready: AccountSaveState.Ready,
        runId: String,
        choice: FinalChoice,
    ): FinalOperationRequest? = mutex.withLock {
        if (!isCurrent(ready) || ready.repository.committedFinalChoice(runId) != choice || !isCurrent(ready)) {
            return@withLock null
        }
        FinalOperationRequest(ready, runId, choice)
    }

    /** Call on verified operation success; the first timestamp is reused across retries. */
    suspend fun confirmFinalOperation(
        request: FinalOperationRequest,
        completedAtMillis: Long,
    ): RunCommandResult = mutex.withLock {
        if (!isCurrent(request.ready)) return@withLock RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
        val command = request.completion ?: run {
            if (completedAtMillis < 0) return@withLock RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST)
            RunCommand.Complete(request.runId, request.choice, completedAtMillis).also { request.completion = it }
        }
        executeForCurrentRun(request.ready, command)
    }

    private suspend fun executeForCurrentRun(
        ready: AccountSaveState.Ready,
        command: RunCommand,
        isEntryCurrent: () -> Boolean = { true },
    ): RunCommandResult {
        if (!isCurrent(ready)) return RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
        return ready.repository.executeForCurrentRun(command) { isCurrent(ready) && isEntryCurrent() }
    }

    private fun isCurrent(ready: AccountSaveState.Ready): Boolean =
        mutableState.value === ready && (ready.session.development || authenticatedUid == null ||
            authenticatedUid.invoke() == ready.session.uid)

    private suspend fun prepare(session: SaveSession, consent: Boolean, selection: Long): AccountSaveState {
        val bindings = registry.data.first()
        val claimedBy = bindings[guestUid]
        if (session.development) {
            val name = if (claimedBy == null) "progress_data" else "development_progress"
            return load(session, open(name).also { opened = it })
        }
        val slot = MessageDigest.getInstance("SHA-256").digest(session.uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val ownerKey = stringPreferencesKey("owner_$slot")
        val account = open("account_$slot").also { opened = it }
        val existing = account.storage.inspect(newId(), newId())
        val expectedOwner = bindings[ownerKey]
        if (expectedOwner != null && existing?.owner?.id != expectedOwner) {
            throw ProgressStorageConflictException()
        }
        val pending = bindings[transfer]
        if (claimedBy == session.uid && pending != null) {
            val imported = RunProgressCodec.decode(pending)
            if (imported.accountEvidence != AccountEndingConditions()) throw ProgressStorageConflictException()
            account.storage.installIfEmpty(imported)
            finishTransfer(ownerKey, imported.owner.id)
        } else if (claimedBy == null && expectedOwner == null) {
            val guest = open("progress_data")
            val snapshot = try {
                guest.storage.inspect(newId(), newId())
            } finally {
                guest.close()
            }
            if (snapshot != null) {
                if (existing != null || snapshot.accountEvidence != AccountEndingConditions()) {
                    return AccountSaveState.Conflict
                }
                if (!consent) return AccountSaveState.ConsentRequired(session, newId())
                val payload = RunProgressCodec.encode(snapshot)
                // Reserve the guest for this UID before touching the destination.
                registry.edit {
                    if (it[guestUid] != null) throw ProgressStorageConflictException()
                    it[guestUid] = session.uid
                    it[transfer] = payload
                }
                account.storage.installIfEmpty(snapshot)
                finishTransfer(ownerKey, snapshot.owner.id)
            }
        }
        // A committed binding must always have a matching file. An unbound file can
        // also be left by interruption between initial creation and binding.
        val ready = load(session, account)
        registry.edit { it[ownerKey] = ready.owner.id }
        val backup = accountBackup ?: return ready
        fun isCurrentSelection() = selections.get() == selection && authenticatedUid?.invoke() == session.uid
        if (!isCurrentSelection()) return AccountSaveState.Inactive
        val recovered = try {
            backup.recoverBeforeReady(
                ready,
                allowLocalFallback = existing?.let { it.revision > 0 || it.completedRuns.isNotEmpty() } == true,
                isCurrent = ::isCurrentSelection,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (!isCurrentSelection()) return AccountSaveState.Inactive
            throw error
        }
        return if (isCurrentSelection()) ready.copy(recoveryPending = !recovered) else AccountSaveState.Inactive
    }

    private suspend fun finishTransfer(key: androidx.datastore.preferences.core.Preferences.Key<String>, owner: String) {
        registry.edit {
            it[key] = owner
            it.remove(transfer)
        }
    }

    private suspend fun load(session: SaveSession, save: OpenSave): AccountSaveState.Ready {
        when (val result = save.repository.loadInitialData()) {
            is InitializationState.Error -> throw result.cause
            is InitializationState.Ready -> Unit
            else -> error("Save was not initialized")
        }
        return AccountSaveState.Ready(session, checkNotNull(save.repository.runProgress.value).owner, save.repository)
    }

    private fun newId() = UUID.randomUUID().toString()
}
