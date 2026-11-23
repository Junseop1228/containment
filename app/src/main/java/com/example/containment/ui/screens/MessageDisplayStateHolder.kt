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
class MessageDisplayStateHolder(private val repository: ProgressRepository, private val runId: String) {
    private data class DisplayedBody(val messageId: MessageId?)
    private var lastAttempt: DisplayedBody? = null
    private val mutableStatus = MutableStateFlow<ProgressActionStatus>(ProgressActionStatus.Idle)
    val status = mutableStatus.asStateFlow()

    suspend fun retry() { lastAttempt?.let { confirm(it.messageId) } }

    suspend fun confirm(messageId: MessageId?) {
        val before = mutableStatus.value
        val body = DisplayedBody(messageId)
        if (before is ProgressActionStatus.Saving ||
            before is ProgressActionStatus.Failed && lastAttempt != body) return
        val retrying = before is ProgressActionStatus.Failed && lastAttempt == body
        if (!mutableStatus.compareAndSet(before, ProgressActionStatus.Saving)) return
        lastAttempt = body
        try {
            val run = repository.runProgress.value
            if (run?.currentFacts?.runId != runId || run.current !is CurrentRun.Active) {
                mutableStatus.value = ProgressActionStatus.Failed("This game session is no longer active.")
                return
            }
            val saved = if (messageId == null) {
                repository.execute(RunCommand.ConfirmIntroMessageRead(runId)) is RunCommandResult.Committed
            } else {
                val pendingAck = repository.pendingSave.value?.let {
                    it.runId == runId && it.operation == PendingOperation.MESSAGE_ACK
                } == true
                if (!retrying && savedProgressSnapshot(repository)?.pendingMessages?.firstOrNull() != messageId && !pendingAck) {
                    mutableStatus.value = ProgressActionStatus.Idle
                    return
                }
                repository.acknowledgeMessage(runId, messageId)
                repository.pendingSave.value == null && repository.saveStatus.value is SaveStatus.Saved &&
                    messageId !in repository.snapshot.value.pendingMessages
            }
            mutableStatus.value = if (saved && repository.runProgress.value?.currentFacts?.runId == runId) {
                ProgressActionStatus.Saved
            } else ProgressActionStatus.Failed("Message confirmation could not be saved. Please retry.")
        } catch (error: CancellationException) {
            mutableStatus.value = ProgressActionStatus.Idle
            throw error
        } catch (error: Exception) {
            mutableStatus.value = ProgressActionStatus.Failed(error.localizedMessage ?: "Unable to confirm message.")
        }
    }
}
