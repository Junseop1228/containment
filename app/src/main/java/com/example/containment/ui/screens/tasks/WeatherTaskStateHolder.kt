package com.example.containment.ui.screens.tasks

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.judge.WeatherTaskEvaluation
import com.example.containment.judge.WeatherTaskJudge
import com.example.containment.judge.WeatherTaskOutcome
import com.example.containment.weather.WeatherFetchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * UI State representation for Weather Task screen.
 */
sealed interface WeatherTaskUiState {
    data class Idle(val targetC: Int) : WeatherTaskUiState
    data object Checking : WeatherTaskUiState
    data object Recording : WeatherTaskUiState
    data object Completed : WeatherTaskUiState
    data class Mismatch(val targetC: Int, val roundedCurrentC: Int) : WeatherTaskUiState
    data object NoNetwork : WeatherTaskUiState
    data object Timeout : WeatherTaskUiState
    data class HttpError(val statusCode: Int) : WeatherTaskUiState
    data object ParseError : WeatherTaskUiState
    data object Unavailable : WeatherTaskUiState
    data object InvalidInput : WeatherTaskUiState
    data class RecordFailed(val message: String) : WeatherTaskUiState
    data class NotAccepted(val reason: String) : WeatherTaskUiState
}

/**
 * State holder managing weather task state transitions and event delivery.
 *
 * @property fetchTemperature Function supplying current weather fetch result.
 * @property judge Pure Kotlin judge evaluating current temperature against today's target.
 * @property sink Sink delivering completed optional task events to progress repository.
 * @property alreadyCompleted Whether the task was already completed in the current run progress.
 * @property scope Coroutine scope for running async operations.
 */
class WeatherTaskStateHolder(
    private val fetchTemperature: suspend () -> WeatherFetchResult,
    private val judge: WeatherTaskJudge = WeatherTaskJudge(),
    private val sink: OptionalTaskEventSink,
    alreadyCompleted: Boolean,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<WeatherTaskUiState>(
        if (alreadyCompleted) WeatherTaskUiState.Completed else WeatherTaskUiState.Idle(judge.todayTarget())
    )
    val state: StateFlow<WeatherTaskUiState> = _state.asStateFlow()

    private var pendingEvent: OptionalTaskEvent? = null
    private var deliverySucceeded: Boolean = alreadyCompleted

    /**
     * Trigger temperature check on user button click.
     * Ignored if state is [WeatherTaskUiState.Completed], [WeatherTaskUiState.NotAccepted],
     * [WeatherTaskUiState.Checking], or [WeatherTaskUiState.Recording].
     */
    fun check() {
        val currentState = _state.value
        if (currentState is WeatherTaskUiState.Completed ||
            currentState is WeatherTaskUiState.NotAccepted ||
            currentState is WeatherTaskUiState.Checking ||
            currentState is WeatherTaskUiState.Recording
        ) {
            return
        }

        _state.value = WeatherTaskUiState.Checking
        scope.launch {
            try {
                val fetchResult = fetchTemperature()
                handleFetchResult(fetchResult)
            } catch (e: CancellationException) {
                _state.value = WeatherTaskUiState.Idle(judge.todayTarget())
                throw e
            } catch (e: Exception) {
                _state.value = WeatherTaskUiState.Unavailable
            }
        }
    }

    private suspend fun handleFetchResult(result: WeatherFetchResult) {
        when (result) {
            is WeatherFetchResult.NoNetwork -> {
                _state.value = WeatherTaskUiState.NoNetwork
            }
            is WeatherFetchResult.Timeout -> {
                _state.value = WeatherTaskUiState.Timeout
            }
            is WeatherFetchResult.HttpError -> {
                _state.value = WeatherTaskUiState.HttpError(result.statusCode)
            }
            is WeatherFetchResult.ParseError -> {
                _state.value = WeatherTaskUiState.ParseError
            }
            is WeatherFetchResult.Success -> {
                val eval = judge.evaluate(result.temperatureC)
                if (eval.event != null) {
                    pendingEvent = eval.event
                }
                handleEvaluation(eval)
            }
        }
    }

    private suspend fun handleEvaluation(eval: WeatherTaskEvaluation) {
        when (val outcome = eval.outcome) {
            is WeatherTaskOutcome.InvalidInput -> {
                _state.value = WeatherTaskUiState.InvalidInput
            }
            is WeatherTaskOutcome.Mismatch -> {
                _state.value = WeatherTaskUiState.Mismatch(
                    targetC = outcome.targetC,
                    roundedCurrentC = outcome.roundedCurrentC
                )
            }
            is WeatherTaskOutcome.Match -> {
                if (deliverySucceeded) {
                    _state.value = WeatherTaskUiState.Completed
                } else {
                    val eventToDeliver = pendingEvent
                    if (eventToDeliver != null) {
                        deliverEvent(eventToDeliver)
                    } else {
                        _state.value = WeatherTaskUiState.Completed
                    }
                }
            }
        }
    }

    private suspend fun deliverEvent(event: OptionalTaskEvent) {
        _state.value = WeatherTaskUiState.Recording
        try {
            when (val delivery = sink.deliver(event)) {
                is OptionalTaskDelivery.Delivered -> {
                    deliverySucceeded = true
                    _state.value = WeatherTaskUiState.Completed
                }
                is OptionalTaskDelivery.Rejected -> {
                    _state.value = WeatherTaskUiState.NotAccepted(delivery.reason)
                }
                is OptionalTaskDelivery.Failed -> {
                    _state.value = WeatherTaskUiState.RecordFailed(delivery.cause)
                }
                is OptionalTaskDelivery.NotConnected -> {
                    _state.value = WeatherTaskUiState.RecordFailed("Not connected")
                }
            }
        } catch (e: CancellationException) {
            _state.value = WeatherTaskUiState.RecordFailed("Cancelled")
            throw e
        } catch (e: Exception) {
            _state.value = WeatherTaskUiState.RecordFailed(e.localizedMessage ?: "Delivery error")
        }
    }

    /**
     * Retries delivery of stored pending event without fetching weather again.
     */
    fun retryRecord() {
        val currentState = _state.value
        if (currentState is WeatherTaskUiState.Completed ||
            currentState is WeatherTaskUiState.NotAccepted ||
            currentState is WeatherTaskUiState.Checking ||
            currentState is WeatherTaskUiState.Recording
        ) {
            return
        }

        if (deliverySucceeded) {
            _state.value = WeatherTaskUiState.Completed
            return
        }

        val eventToDeliver = pendingEvent ?: return
        scope.launch {
            try {
                deliverEvent(eventToDeliver)
            } catch (e: CancellationException) {
                _state.value = WeatherTaskUiState.RecordFailed("Cancelled")
                throw e
            } catch (e: Exception) {
                _state.value = WeatherTaskUiState.RecordFailed(e.localizedMessage ?: "Delivery error")
            }
        }
    }
}
