package com.example.containment.save

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.story.InitializationState
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.SaveStatus

/** Keeps an account-bound request with the judge that owns its success event and retries. */
class AccountOptionalTaskEventSink private constructor(
    private val saves: AccountLocalSaves,
    private val request: OptionalRunTaskRequest,
    private val isEntryCurrent: () -> Boolean,
) : OptionalTaskEventSink {
    override suspend fun deliver(event: OptionalTaskEvent): OptionalTaskDelivery {
        val eventTask = when (event) {
            OptionalTaskEvent.LocationClueCompleted -> OptionalRunTask.LOCATION
            OptionalTaskEvent.WeatherClueUnlocked -> OptionalRunTask.WEATHER
            is OptionalTaskEvent.ExternalRecordLinked -> OptionalRunTask.EXTERNAL_RECORD
        }
        if (eventTask != request.task) {
            return OptionalTaskDelivery.Rejected(RunCommandRejection.INVALID_REQUEST.name)
        }

        fun isCurrent() = isEntryCurrent() && saves.isOptionalTaskCurrent(request)
        if (!isCurrent()) return expired()
        val result = if (event is OptionalTaskEvent.ExternalRecordLinked) {
            saves.confirmVerifiedExternalRecord(request, event, ::isCurrent)
        } else {
            saves.confirmOptionalTask(request, ::isCurrent)
        }
        if (!isCurrent()) return expired()
        return when (result) {
            is RunCommandResult.Committed -> OptionalTaskDelivery.Delivered(result.duplicate)
            is RunCommandResult.Rejected -> if (result.reason == RunCommandRejection.PENDING_SAVE) {
                OptionalTaskDelivery.Failed(result.reason.name)
            } else {
                OptionalTaskDelivery.Rejected(result.reason.name)
            }
            is RunCommandResult.SaveFailed ->
                OptionalTaskDelivery.Failed(result.cause.localizedMessage ?: "Optional task save failed.")
            is RunCommandResult.ValidationFailed ->
                OptionalTaskDelivery.Failed(result.cause.localizedMessage ?: "Optional task validation failed.")
        }
    }

    private fun expired() = OptionalTaskDelivery.Rejected("Optional task session or screen is no longer active.")

    companion object {
        /**
         * Opens a sink before starting the location, weather, or external-record check.
         * The entry guard must also be safe to read on the repository worker.
         */
        suspend fun begin(
            saves: AccountLocalSaves,
            ready: AccountSaveState.Ready,
            runId: String,
            task: OptionalRunTask,
            isEntryCurrent: () -> Boolean,
        ): AccountOptionalTaskEventSink? {
            val repository = ready.repository
            fun canBegin() = isEntryCurrent() &&
                repository.initializationState.value is InitializationState.Ready &&
                repository.pendingSave.value == null && repository.saveStatus.value is SaveStatus.Saved

            if (!canBegin()) return null
            val request = saves.beginOptionalTask(ready, task) ?: return null
            if (request.runId != runId || !canBegin() || !saves.isOptionalTaskCurrent(request)) return null
            return AccountOptionalTaskEventSink(saves, request, isEntryCurrent)
        }
    }
}
