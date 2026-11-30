package com.example.containment.ui.screens.tasks

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.VerifiedRunCondition

/**
 * Delivers optional task events to game run progress via [RunCommand.ConfirmCondition].
 *
 * @property execute Function executing a [RunCommand] on progress repository.
 * @property runId Expected run ID to deliver events for.
 */
class RunProgressOptionalTaskSink(
    private val execute: suspend (RunCommand) -> RunCommandResult,
    private val runId: String
) : OptionalTaskEventSink {

    override suspend fun deliver(event: OptionalTaskEvent): OptionalTaskDelivery {
        return when (event) {
            is OptionalTaskEvent.LocationClueCompleted -> {
                val command = RunCommand.ConfirmCondition(
                    expectedRunId = runId,
                    condition = VerifiedRunCondition.LOCATION_TASK
                )
                mapResultToDelivery(execute(command))
            }
            is OptionalTaskEvent.WeatherClueUnlocked -> {
                val command = RunCommand.ConfirmCondition(
                    expectedRunId = runId,
                    condition = VerifiedRunCondition.WEATHER_CLUE
                )
                mapResultToDelivery(execute(command))
            }
            else -> OptionalTaskDelivery.NotConnected
        }
    }

    private fun mapResultToDelivery(result: RunCommandResult): OptionalTaskDelivery {
        return when (result) {
            is RunCommandResult.Committed -> {
                OptionalTaskDelivery.Delivered(duplicate = result.duplicate)
            }
            is RunCommandResult.Rejected -> {
                if (result.reason == RunCommandRejection.PENDING_SAVE ||
                    result.reason == RunCommandRejection.NOT_INITIALIZED
                ) {
                    OptionalTaskDelivery.Failed(result.reason.name)
                } else {
                    OptionalTaskDelivery.Rejected(result.reason.name)
                }
            }
            is RunCommandResult.SaveFailed -> {
                OptionalTaskDelivery.Failed(result.cause.localizedMessage ?: "Save failed")
            }
            is RunCommandResult.ValidationFailed -> {
                OptionalTaskDelivery.Failed(result.cause.localizedMessage ?: "Validation failed")
            }
        }
    }
}
