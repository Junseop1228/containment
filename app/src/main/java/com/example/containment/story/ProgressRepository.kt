package com.example.containment.story

import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class PendingOperation { WIP, MESSAGE_ACK, RUN_COMMAND }
data class PendingSaveState(
    val runId: String, val baseRevision: Long, val targetRevision: Long,
    val operation: PendingOperation, val memoryApplied: Boolean,
)

/**
 * Sole live progress owner. The singleton's worker survives a screen cancelling its await.
 * All reads/commands/retries share one Mutex; no UI callback executes in that lock.
 */
class ProgressRepository(
    private val storage: ProgressStorage,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val canAcknowledgeMessage: (ProgressRepository) -> Boolean = { true },
) {
    private val workerJob = SupervisorJob()
    private val workerScope = CoroutineScope(workerJob + dispatcher)
    private val mutex = Mutex()
    private val initialRunId = newId()
    private val initialOwnerId = newId()

    private val mutableRun = MutableStateFlow<RunProgress?>(null)
    val runProgress: StateFlow<RunProgress?> = mutableRun.asStateFlow()
    private val emptyWip = ProgressSnapshot()
    // A synchronous derived view, not a second mutable operating store.
    @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
    val snapshot: StateFlow<ProgressSnapshot> = object : StateFlow<ProgressSnapshot> {
        override val value get() = mutableRun.value?.currentFacts?.wip ?: emptyWip
        override val replayCache get() = listOf(value)
        override suspend fun collect(collector: FlowCollector<ProgressSnapshot>): Nothing {
            var previous: ProgressSnapshot? = null
            mutableRun.collect {
                val next = it?.currentFacts?.wip ?: emptyWip
                if (next != previous) {
                    previous = next
                    collector.emit(next)
                }
            }
        }
    }

    private val mutableInitialization = MutableStateFlow<InitializationState>(InitializationState.Loading)
    val initializationState = mutableInitialization.asStateFlow()
    private val mutableSaveStatus = MutableStateFlow<SaveStatus>(SaveStatus.Idle)
    val saveStatus = mutableSaveStatus.asStateFlow()
    private val mutablePending = MutableStateFlow<PendingSaveState?>(null)
    val pendingSave = mutablePending.asStateFlow()

    private val mutableCommittedRevision = MutableStateFlow<Long?>(null)
    internal val committedRevision = mutableCommittedRevision.asStateFlow()

    private data class WipRequest(val runId: String, val event: ProgressEvent)
    private data class AckRequest(val runId: String, val messageId: MessageId)
    private data class Pending(
        val key: Any, val candidate: RunProgress, val baseRevision: Long,
        val memoryApplied: Boolean, val operation: PendingOperation,
    )
    private var pending: Pending? = null
    private var needsReconciliation = false
    private var compatibilityStart: RunCommand.Start? = null

    private suspend fun <T> serial(block: suspend () -> T): T =
        workerScope.async { mutex.withLock { block() } }.await()

    /** Tests/owners must finish the worker before recreating its storage scope. */
    suspend fun close() { workerJob.cancelAndJoin() }

    suspend fun loadInitialData(): InitializationState = serial {
        if ((needsReconciliation || !ready()) && mutableRun.value != null) {
            needsReconciliation = true
            reconcile()
            return@serial mutableInitialization.value
        }
        if (ready()) return@serial mutableInitialization.value
        mutableInitialization.value = InitializationState.Loading
        try {
            val data = storage.loadOrMigrate(initialRunId, initialOwnerId)
            publish(data)
            mutableCommittedRevision.value = data.revision
            mutableInitialization.value = InitializationState.Ready(data.currentFacts.wip)
            mutableSaveStatus.value = SaveStatus.Saved
            needsReconciliation = false
        } catch (error: CancellationException) {
            needsReconciliation = true
            mutableSaveStatus.value = SaveStatus.ReconciliationRequired
            throw error
        } catch (error: Exception) {
            mutableInitialization.value = InitializationState.Error(error)
            mutableSaveStatus.value = if (error is IOException) SaveStatus.SaveFailed(error)
                else SaveStatus.ValidationFailed(error)
        }
        mutableInitialization.value
    }

    private fun ready() = mutableRun.value != null && mutableInitialization.value is InitializationState.Ready

    private fun publish(data: RunProgress) {
        mutableRun.value = data
        mutableInitialization.value = InitializationState.Ready(data.currentFacts.wip)
    }

    private fun clearPending() {
        pending = null
        mutablePending.value = null
    }

    private fun same(a: RunProgress, b: RunProgress) =
        RunProgressCodec.encode(a).contentEquals(RunProgressCodec.encode(b))

    private suspend fun reconcile(): Boolean {
        if (!needsReconciliation) return ready()
        try {
            // No-change edit is serialized after any earlier cancelled DataStore transaction.
            val disk = storage.readCurrent()
            val saved = pending
            when {
                saved != null && same(disk, saved.candidate) -> {
                    publish(disk)
                    clearPending()
                    mutableSaveStatus.value = SaveStatus.Saved
                }
                saved != null && disk.revision == saved.baseRevision &&
                    disk.owner == saved.candidate.owner -> {
                    // Original candidate remains retryable; an optimistic WIP view is preserved.
                    if (!saved.memoryApplied) publish(disk)
                    mutableSaveStatus.value = SaveStatus.SaveFailed(IOException("Cancelled write was not committed"))
                }
                saved == null -> {
                    publish(disk)
                    mutableSaveStatus.value = SaveStatus.Saved
                }
                else -> throw ProgressStorageConflictException()
            }
            needsReconciliation = false
            mutableCommittedRevision.value = disk.revision
            mutableInitialization.value = InitializationState.Ready(mutableRun.value!!.currentFacts.wip)
            return true
        } catch (error: CancellationException) {
            mutableSaveStatus.value = SaveStatus.ReconciliationRequired
            throw error
        } catch (error: Exception) {
            mutableInitialization.value = InitializationState.Error(error)
            mutableSaveStatus.value = if (error is IOException) SaveStatus.SaveFailed(error)
                else SaveStatus.ValidationFailed(error)
            return false
        }
    }

    private fun revised(
        before: RunProgress, current: CurrentRun = before.current,
        archive: Map<String, CompletedRun> = before.completedRuns,
        receipt: RunStartReceipt? = before.lastStart,
        accountEvidence: AccountEndingConditions = before.accountEvidence,
    ): RunProgress {
        require(before.revision < Long.MAX_VALUE)
        return RunProgress(before.owner, current, archive, before.revision + 1, receipt, accountEvidence)
    }

    private suspend fun begin(
        key: Any, candidate: RunProgress, operation: PendingOperation,
        memoryApplied: Boolean = false,
    ): RunCommandResult {
        try {
            RunProgressCodec.encode(candidate)
        } catch (error: IllegalArgumentException) {
            mutableSaveStatus.value = SaveStatus.ValidationFailed(error)
            return RunCommandResult.ValidationFailed(error)
        }
        val before = mutableRun.value!!
        // A different validated mutation ends the compatibility request's retry lifetime.
        // Retire it before publishing or suspending in storage, including cancelled writes.
        // The same Start retains its IDs/candidate through failure, retry, and duplicate calls.
        if (key != compatibilityStart) compatibilityStart = null
        pending = Pending(key, candidate, before.revision, memoryApplied, operation)
        mutablePending.value = PendingSaveState(
            candidate.currentFacts.runId, before.revision, candidate.revision, operation, memoryApplied,
        )
        if (memoryApplied) publish(candidate)
        return savePending()
    }

    private suspend fun savePending(): RunCommandResult {
        val saved = pending ?: return RunCommandResult.Rejected(RunCommandRejection.INVALID_REQUEST)
        val live = mutableRun.value!!
        if (live.revision != saved.baseRevision + if (saved.memoryApplied) 1 else 0) {
            return RunCommandResult.Rejected(RunCommandRejection.CONFLICT)
        }
        mutableSaveStatus.value = SaveStatus.Saving
        try {
            storage.writeData(saved.candidate, saved.baseRevision)
            publish(saved.candidate)
            clearPending()
            mutableSaveStatus.value = SaveStatus.Saved
            mutableCommittedRevision.value = saved.candidate.revision
            return RunCommandResult.Committed(saved.candidate)
        } catch (error: CancellationException) {
            needsReconciliation = true
            mutableSaveStatus.value = SaveStatus.ReconciliationRequired
            throw error
        } catch (error: IOException) {
            mutableSaveStatus.value = SaveStatus.SaveFailed(error)
            return RunCommandResult.SaveFailed(error)
        } catch (error: Exception) {
            // An externally changed/invalid file cannot be repaired by blind write retries.
            mutableInitialization.value = InitializationState.Error(error)
            mutableSaveStatus.value = SaveStatus.ValidationFailed(error)
            return RunCommandResult.ValidationFailed(error)
        }
    }

    suspend fun retryLastSave(): Boolean = serial {
        val hadWork = pending != null || needsReconciliation
        if (!reconcile() || !ready()) return@serial false
        if (pending == null) return@serial hadWork && mutableSaveStatus.value is SaveStatus.Saved
        savePending() is RunCommandResult.Committed
    }

    /**
     * Confirms that this run's event fact is durably present at this serialized check.
     * This is not a receipt for a new write: an already saved duplicate also returns true.
     * Never applies an event or retries a failed write. Unknown cancelled outcomes are read first.
     */
    suspend fun isWipEventSaved(expectedRunId: String, event: ProgressEvent): Boolean = serial {
        if (!reconcile() || !ready() || pending != null || mutableSaveStatus.value !is SaveStatus.Saved) {
            return@serial false
        }
        val facts = (mutableRun.value!!.current as? CurrentRun.Active)?.facts ?: return@serial false
        if (facts.runId != expectedRunId) return@serial false
        val progress = facts.wip.progress
        when (event) {
            ProgressEvent.TutorialCompleted -> progress.tutorialCompleted
            is ProgressEvent.PuzzleSucceeded -> when (event.puzzleId) {
                PuzzleId.P1_TILT -> progress.p1Completed
                PuzzleId.P2_MORSE -> progress.p2Completed
                PuzzleId.P3_DARKROOM -> progress.p3Completed
                PuzzleId.P4_VOICE -> progress.p4Completed
            }
            is ProgressEvent.RecordViewed -> when (event.recordId) {
                RecordId.FIRST_WORKSHOP_RECORD -> progress.firstRecordViewed
                RecordId.SECOND_WORKSHOP_RECORD -> progress.secondRecordViewed
                RecordId.THIRD_WORKSHOP_RECORD -> progress.thirdRecordViewed
            }
            ProgressEvent.P4ResultViewed -> progress.p4ResultViewed
        }
    }

    /** Legacy callers bind at invocation; a callback invoked after a reset cannot be identified. */
    suspend fun dispatch(event: ProgressEvent): ProgressEventResult {
        val captured = mutableRun.value?.currentFacts?.runId
        return dispatch(captured ?: "", event)
    }

    suspend fun dispatch(expectedRunId: String, event: ProgressEvent): ProgressEventResult =
        dispatchForCurrentRun(expectedRunId, event) { true }

    internal suspend fun dispatchForCurrentRun(
        expectedRunId: String, event: ProgressEvent, isCurrent: () -> Boolean,
    ): ProgressEventResult = serial {
        fun rejected(reason: ProgressEventResult.Prerequisite) = ProgressEventResult.Rejected(reason)
        if (!isCurrent() || !reconcile() || !ready() || !isCurrent())
            return@serial rejected(ProgressEventResult.Prerequisite.NOT_INITIALIZED)
        val before = mutableRun.value!!
        if (before.currentFacts.runId != expectedRunId) return@serial rejected(ProgressEventResult.Prerequisite.WRONG_RUN)
        val request = WipRequest(expectedRunId, event)
        pending?.let {
            if (it.key == request && it.operation == PendingOperation.WIP) {
                savePending()
                return@serial ProgressEventResult.IgnoredDuplicate
            }
            return@serial rejected(ProgressEventResult.Prerequisite.PENDING_SAVE)
        }
        val facts = (before.current as? CurrentRun.Active)?.facts
            ?: return@serial rejected(ProgressEventResult.Prerequisite.RUN_COMPLETED)
        if (event == ProgressEvent.P4ResultViewed && DialogueId.D4 !in facts.record.choices) {
            return@serial rejected(ProgressEventResult.Prerequisite.D4_CONFIRMED)
        }
        // Ephemeral transition calculation only; no ProgressStore is retained as an operating owner.
        val transition = ProgressStore(facts.wip)
        val result = transition.dispatch(event)
        if (result is ProgressEventResult.Applied) {
            val saved = begin(request, revised(before, CurrentRun.Active(facts.copy(wip = transition.state.value))),
                PendingOperation.WIP, memoryApplied = true)
            if (saved is RunCommandResult.ValidationFailed) {
                return@serial rejected(ProgressEventResult.Prerequisite.STORAGE_VALIDATION)
            }
        }
        result
    }

    suspend fun acknowledgeMessage(messageId: MessageId): Boolean {
        val captured = mutableRun.value?.currentFacts?.runId ?: ""
        return acknowledgeMessage(captured, messageId)
    }

    suspend fun acknowledgeMessage(expectedRunId: String, messageId: MessageId): Boolean = serial {
        if (!canAcknowledgeMessage(this) || !reconcile() || !ready() ||
            !canAcknowledgeMessage(this)
        ) return@serial false
        val before = mutableRun.value!!
        if (before.currentFacts.runId != expectedRunId) return@serial false
        val key = AckRequest(expectedRunId, messageId)
        pending?.let {
            if (it.key == key) savePending()
            return@serial false
        }
        val result = saveAcknowledgement(before, key) ?: return@serial false
        result !is RunCommandResult.ValidationFailed
    }

    /** A receipt for the exact displayed queue head, or an already committed duplicate. */
    internal suspend fun confirmMessageAcknowledgement(
        expectedRunId: String,
        messageId: MessageId,
        isCurrent: () -> Boolean,
    ): RunCommandResult = serial {
        fun rejected(reason: RunCommandRejection) = RunCommandResult.Rejected(reason)
        fun isAllowed() = canAcknowledgeMessage(this) && isCurrent()
        if (!isAllowed() || !reconcile() || !ready() || !isAllowed()) {
            return@serial rejected(RunCommandRejection.NOT_INITIALIZED)
        }
        val before = mutableRun.value!!
        if (before.currentFacts.runId != expectedRunId) return@serial rejected(RunCommandRejection.WRONG_RUN)
        val active = before.current as? CurrentRun.Active ?: return@serial rejected(RunCommandRejection.COMPLETED)
        val key = AckRequest(expectedRunId, messageId)
        pending?.let {
            return@serial if (it.key == key) savePending() else rejected(RunCommandRejection.PENDING_SAVE)
        }
        val wip = active.facts.wip
        if (messageId !in wip.pendingMessages && mutableSaveStatus.value is SaveStatus.Saved &&
            WipAccessRules.canAccessMessage(wip.progress, messageId)
        ) return@serial RunCommandResult.Committed(before, duplicate = true)
        saveAcknowledgement(before, key) ?: rejected(RunCommandRejection.PREREQUISITES)
    }

    private suspend fun saveAcknowledgement(before: RunProgress, key: AckRequest): RunCommandResult? {
        val facts = (before.current as? CurrentRun.Active)?.facts ?: return null
        val transition = ProgressStore(facts.wip)
        if (!transition.acknowledgeMessage(key.messageId)) return null
        return begin(key, revised(before, CurrentRun.Active(facts.copy(wip = transition.state.value))),
            PendingOperation.MESSAGE_ACK, memoryApplied = true)
    }

    suspend fun execute(command: RunCommand): RunCommandResult = serial { executeLocked(command) }

    internal suspend fun committedFinalChoice(runId: String): FinalChoice? = serial {
        if (!reconcile() || pending != null || mutableSaveStatus.value !is SaveStatus.Saved) return@serial null
        val progress = mutableRun.value ?: return@serial null
        val facts = progress.currentFacts
        if (facts.runId != runId || !facts.evidence.requiredProgressCompleted ||
            FinalProgressRules.status(progress) != FinalProgressAccess.Available
        ) return@serial null
        facts.finalChoice
    }

    /** Recheck scope after queued work and before a stale result can touch a pending save. */
    internal suspend fun executeForCurrentRun(
        command: RunCommand,
        isCurrent: () -> Boolean,
    ): RunCommandResult = serial {
        if (!isCurrent()) return@serial RunCommandResult.Rejected(RunCommandRejection.NOT_INITIALIZED)
        if (mutableRun.value?.currentFacts?.runId != command.expectedRunId) {
            return@serial RunCommandResult.Rejected(RunCommandRejection.WRONG_RUN)
        }
        executeLocked(command, isCurrent)
    }

    private suspend fun executeLocked(
        command: RunCommand,
        isCurrent: () -> Boolean = { true },
    ): RunCommandResult {
        fun reject(reason: RunCommandRejection) = RunCommandResult.Rejected(reason)
        if (!reconcile() || !ready() || !isCurrent()) return reject(RunCommandRejection.NOT_INITIALIZED)
        pending?.let {
            if (it.key == command) return savePending()
            // Flush an unsaved WIP first; if it fails, the new command is not evaluated.
            if (it.operation == PendingOperation.WIP || it.operation == PendingOperation.MESSAGE_ACK) {
                val result = savePending()
                if (result !is RunCommandResult.Committed) return result
            } else return reject(RunCommandRejection.PENDING_SAVE)
        }
        if (!isCurrent()) return reject(RunCommandRejection.NOT_INITIALIZED)
        val before = mutableRun.value!!
        if (command is RunCommand.Start && before.lastStart?.requestId == command.requestId) {
            return if (before.lastStart == RunStartReceipt(command.requestId, command.expectedRunId, command.newRunId)) {
                RunCommandResult.Committed(before, duplicate = true)
            } else reject(RunCommandRejection.CONFLICT)
        }
        if (before.currentFacts.runId != command.expectedRunId) return reject(RunCommandRejection.WRONG_RUN)
        if (command is RunCommand.Complete) {
            before.completedRuns[command.expectedRunId]?.let {
                return if (it.facts.finalChoice == command.choice && it.completedAtMillis == command.completedAtMillis) {
                    RunCommandResult.Committed(before, duplicate = true)
                } else reject(RunCommandRejection.CONFLICT)
            }
        }
        val facts = before.currentFacts
        if (command is RunCommand.Start) {
            if (command.newRunId == facts.runId || command.newRunId in before.completedRuns ||
                command.requestId.isBlank() || command.newRunId.isBlank()
            ) return reject(RunCommandRejection.INVALID_REQUEST)
            val next = RunFacts(
                command.newRunId,
                runStartHistory = RunStartHistory(before.completedRuns.values.map { it.ending }.toSet()),
                evidence = RunEvidence(
                    weatherClue = before.accountEvidence.weatherClueOwned,
                    otherRecordLinked = before.accountEvidence.otherRecordLinked,
                ),
            )
            val receipt = RunStartReceipt(command.requestId, command.expectedRunId, command.newRunId)
            return begin(command, revised(before, CurrentRun.Active(next), receipt = receipt), PendingOperation.RUN_COMMAND)
        }
        if (before.current is CurrentRun.Completed) return reject(RunCommandRejection.COMPLETED)
        var next = facts
        when (command) {
            is ConfirmP4Completion -> {
                val progress = facts.wip.progress
                if (!WipAccessRules.canAccessP4(facts)) {
                    return reject(RunCommandRejection.PREREQUISITES)
                }
                if (progress.p4Completed) return RunCommandResult.Committed(before, duplicate = true)
                next = facts.copy(wip = ProgressSnapshot(progress.copy(p4Completed = true), facts.wip.pendingMessages))
            }
            is RunCommand.ConfirmIntroMessageRead -> {
                if (!facts.wip.progress.tutorialCompleted) return reject(RunCommandRejection.PREREQUISITES)
                if (facts.introMessageRead) return RunCommandResult.Committed(before, true)
                next = facts.copy(introMessageRead = true)
            }
            is RunCommand.NotificationShown -> {
                if (!WipAccessRules.canAccessMessage(facts.wip.progress, command.messageId)) {
                    return reject(RunCommandRejection.PREREQUISITES)
                }
                val bit = 1 shl command.messageId.ordinal
                if (facts.notificationMask and bit != 0) return RunCommandResult.Committed(before, true)
                next = facts.copy(notificationMask = facts.notificationMask or bit)
            }
            is RunCommand.Choose -> {
                when (val access = DialogueAccessRules.status(before, command.dialogue)) {
                    is DialogueAccess.Locked -> return RunCommandResult.Rejected(
                        RunCommandRejection.DIALOGUE_LOCKED, access.reason,
                    )
                    is DialogueAccess.Confirmed -> return if (access.choice == command.choice) {
                        RunCommandResult.Committed(before, true)
                    } else reject(RunCommandRejection.CONFLICT)
                    DialogueAccess.Available -> {
                        val result = facts.record.confirm(command.dialogue, command.choice)
                        check(result is ChatChoiceResult.Applied)
                        next = facts.copy(record = result.record)
                    }
                }
            }
            is RunCommand.Special -> {
                // Previously confirmed legacy choices remain valid, with their original run facts.
                if (command.choice in facts.record.specialChoices) return RunCommandResult.Committed(before, true)
                when (val result = facts.record.confirmSpecial(command.choice, before.specialChoiceConditions())) {
                    is ChatChoiceResult.Applied -> next = facts.copy(record = result.record)
                    ChatChoiceResult.IgnoredDuplicate -> return RunCommandResult.Committed(before, true)
                    is ChatChoiceResult.Rejected -> return reject(RunCommandRejection.PREREQUISITES)
                }
            }
            is ConfirmAccountEvidence -> {
                val previous = before.accountEvidence
                val accountEvidence = when (command.condition) {
                    VerifiedRunCondition.WEATHER_CLUE -> previous.copy(weatherClueOwned = true)
                    VerifiedRunCondition.OTHER_RECORD_LINKED -> previous.copy(otherRecordLinked = true)
                    else -> return reject(RunCommandRejection.INVALID_REQUEST)
                }
                if (accountEvidence == previous) return RunCommandResult.Committed(before, true)
                val evidence = facts.evidence.copy(
                    weatherClue = accountEvidence.weatherClueOwned || facts.evidence.weatherClue,
                    otherRecordLinked = accountEvidence.otherRecordLinked || facts.evidence.otherRecordLinked,
                )
                val current = CurrentRun.Active(facts.copy(evidence = evidence))
                return begin(command, revised(before, current, accountEvidence = accountEvidence), PendingOperation.RUN_COMMAND)
            }
            is RunCommand.ConfirmCondition -> {
                if (command.condition == VerifiedRunCondition.REQUIRED_PROGRESS &&
                    FinalProgressRules.status(before) != FinalProgressAccess.Available
                ) {
                    return reject(RunCommandRejection.PREREQUISITES)
                }
                val e = facts.evidence
                val evidence = when (command.condition) {
                    VerifiedRunCondition.WEATHER_CLUE -> e.copy(weatherClue = true)
                    VerifiedRunCondition.OTHER_RECORD_LINKED -> e.copy(otherRecordLinked = true)
                    VerifiedRunCondition.LOCATION_TASK -> e.copy(locationTaskCompleted = true)
                    VerifiedRunCondition.REQUIRED_PROGRESS -> e.copy(requiredProgressCompleted = true)
                }
                if (evidence == e) return RunCommandResult.Committed(before, true)
                next = facts.copy(evidence = evidence)
            }
            is RunCommand.SelectFinal -> {
                if (facts.finalChoice == command.choice) return RunCommandResult.Committed(before, true)
                if (facts.finalChoice != null) return reject(RunCommandRejection.CONFLICT)
                if (FinalProgressRules.status(before) != FinalProgressAccess.Available) {
                    return reject(RunCommandRejection.PREREQUISITES)
                }
                next = facts.copy(finalChoice = command.choice)
            }
            is RunCommand.Complete -> {
                if (facts.finalChoice != command.choice || command.completedAtMillis < 0) {
                    return reject(RunCommandRejection.INVALID_REQUEST)
                }
                if (FinalProgressRules.status(before) != FinalProgressAccess.Available) {
                    return reject(RunCommandRejection.PREREQUISITES)
                }
                val terminal = facts.copy(evidence = facts.evidence.copy(finalOperationCompleted = true))
                val result = EndingRules.evaluate(terminal.endingInput())
                if (result !is EndingResult.Determined) return reject(RunCommandRejection.PREREQUISITES)
                val completed = CompletedRun(terminal, result.score, result.ending, command.completedAtMillis)
                return begin(command, revised(before, CurrentRun.Completed(facts.runId),
                    before.completedRuns + (facts.runId to completed)), PendingOperation.RUN_COMMAND)
            }
            is RunCommand.Start -> error("Start was handled above")
        }
        return begin(command, revised(before, CurrentRun.Active(next)), PendingOperation.RUN_COMMAND)
    }

    /** Only used during account preparation, before the repository is exposed as Ready. */
    internal suspend fun installRecoveredBackup(
        merged: RunProgress,
        isCurrent: () -> Boolean,
    ): RunProgress = serial {
        val before = mutableRun.value ?: throw ProgressStorageConflictException()
        if (!isCurrent() || !ready() || pending != null ||
            merged.owner != before.owner || merged.revision != before.revision
        ) throw ProgressStorageConflictException()
        if (same(before, merged)) return@serial before
        val recovered = revised(before, merged.current, merged.completedRuns, merged.lastStart, merged.accountEvidence)
        if (!isCurrent()) throw ProgressStorageConflictException()
        storage.writeData(recovered, before.revision)
        if (isCurrent()) {
            publish(recovered)
            mutableSaveStatus.value = SaveStatus.Saved
            mutableCommittedRevision.value = recovered.revision
        }
        recovered
    }

    /** Reads the last durable snapshot even when a newer in-memory candidate is pending. */
    internal suspend fun readBackupSnapshot(): RunProgress = serial { storage.readCurrent() }

    suspend fun restoreCommittedRun(): RunProgress = serial {
        check(reconcile() && ready() && pending == null && mutableSaveStatus.value is SaveStatus.Saved)
        val disk = storage.readCurrent()
        if (!same(disk, checkNotNull(mutableRun.value))) throw ProgressStorageConflictException()
        disk
    }

    /** Compatibility path, not a destructive recovery operation. */
    suspend fun resetNewGame(expectedRunId: String? = null): ProgressResetResult = serial {
        if (!reconcile() || !ready()) return@serial ProgressResetResult.NotInitialized
        if (expectedRunId != null && mutableRun.value?.currentFacts?.runId != expectedRunId) {
            return@serial ProgressResetResult.Rejected(RunCommandRejection.WRONG_RUN)
        }
        val command = compatibilityStart?.takeIf { expectedRunId == null || it.expectedRunId == expectedRunId }
            ?: (pending?.key as? RunCommand.Start)
            ?: RunCommand.Start(newId(), mutableRun.value!!.currentFacts.runId, newId())
        compatibilityStart = command
        when (val result = executeLocked(command)) {
            is RunCommandResult.Committed -> ProgressResetResult.Success
            is RunCommandResult.SaveFailed -> ProgressResetResult.DiskFailed(result.cause)
            is RunCommandResult.ValidationFailed -> ProgressResetResult.DiskFailed(result.cause)
            is RunCommandResult.Rejected -> ProgressResetResult.Rejected(result.reason)
        }
    }
}
