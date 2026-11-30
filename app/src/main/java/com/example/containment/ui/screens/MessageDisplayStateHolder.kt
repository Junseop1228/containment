package com.example.containment.ui.screens

import com.example.containment.story.CurrentRun
import com.example.containment.story.MessageId
import com.example.containment.story.PendingOperation
import com.example.containment.story.ProgressRepository
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.SaveStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Called only after the matching body is visible; introduction and queue receipt are separate. */
class MessageDisplayStateHolder(
    private val repository: ProgressRepository,
    private val runId: String,
    private val isSessionCurrent: () -> Boolean = { true },
    private val canConfirm: () -> Boolean = { true },
) {
    private fun isCurrentRun(): Boolean = isSessionCurrent() && repository.runProgress.value?.let {
        it.current is CurrentRun.Active && it.currentFacts.runId == runId
    } == true
    private data class DisplayedBody(val messageId: MessageId?)
    private var lastAttempt: DisplayedBody? = null
    private val mutableStatus = MutableStateFlow<ProgressActionStatus>(ProgressActionStatus.Idle)
    val status = mutableStatus.asStateFlow()

    suspend fun retry() { lastAttempt?.let { confirm(it.messageId) } }

    suspend fun confirm(messageId: MessageId?) {
        if (!canConfirm()) return
        val before = mutableStatus.value
        val body = DisplayedBody(messageId)
        if (before is ProgressActionStatus.Saving ||
            before is ProgressActionStatus.Failed && lastAttempt != body) return
        val retrying = before is ProgressActionStatus.Failed && lastAttempt == body
        if (!mutableStatus.compareAndSet(before, ProgressActionStatus.Saving)) return
        lastAttempt = body
        try {
            if (!isCurrentRun()) {
                mutableStatus.value = ProgressActionStatus.Failed("This game session is no longer active.")
                return
            }
            val saved = if (messageId == null) {
                repository.executeForCurrentRun(RunCommand.ConfirmIntroMessageRead(runId)) {
                    isCurrentRun() && canConfirm()
                } is RunCommandResult.Committed
            } else {
                val pendingAck = repository.pendingSave.value?.let {
                    it.runId == runId && it.operation == PendingOperation.MESSAGE_ACK
                } == true
                if (!retrying && savedProgressSnapshot(repository)?.pendingMessages?.firstOrNull() != messageId && !pendingAck) {
                    mutableStatus.value = ProgressActionStatus.Idle
                    return
                }
                if (!isCurrentRun() || !canConfirm()) {
                    mutableStatus.value = before
                    return
                }
                repository.acknowledgeMessage(runId, messageId)
                repository.pendingSave.value == null && repository.saveStatus.value is SaveStatus.Saved &&
                    messageId !in repository.snapshot.value.pendingMessages
            }
            mutableStatus.value = when {
                !isCurrentRun() -> ProgressActionStatus.Idle
                saved -> ProgressActionStatus.Saved
                !canConfirm() -> before
                else -> ProgressActionStatus.Failed("Message confirmation could not be saved. Please retry.")
            }
        } catch (error: CancellationException) {
            mutableStatus.value = ProgressActionStatus.Idle
            throw error
        } catch (error: Exception) {
            mutableStatus.value = if (isCurrentRun() && canConfirm()) {
                ProgressActionStatus.Failed(error.localizedMessage ?: "Unable to confirm message.")
            } else before
        }
    }
}
