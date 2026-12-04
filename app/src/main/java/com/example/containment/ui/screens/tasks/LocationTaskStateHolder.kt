package com.example.containment.ui.screens.tasks

import com.example.containment.judge.JudgeConfig
import com.example.containment.judge.LocationReading
import com.example.containment.judge.LocationTaskEvaluation
import com.example.containment.judge.LocationTaskJudge
import com.example.containment.judge.LocationTaskOutcome
import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.location.LocationFetchResult
import com.example.containment.location.SettingsResolution
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Last successful one-shot location reading, for map display only. */
data class LocationMapReading(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val checkedAtMillis: Long,
    val distanceMeters: Double
)

/**
 * UI State representation for Location Task screen.
 */
sealed interface LocationTaskUiState {
    data object Idle : LocationTaskUiState
    data object Checking : LocationTaskUiState
    data object Completed : LocationTaskUiState
    data object PermissionDenied : LocationTaskUiState
    data object ApproximateOnly : LocationTaskUiState
    data object PermissionPermanentlyDenied : LocationTaskUiState
    data class LocationDisabled(val resolution: SettingsResolution?) : LocationTaskUiState
    data object PlayServicesUnavailable : LocationTaskUiState
    data object Timeout : LocationTaskUiState
    data object Unavailable : LocationTaskUiState
    data object MockLocationRejected : LocationTaskUiState
    data class AccuracyTooLow(val accuracyMeters: Float) : LocationTaskUiState
    data class Outside(val distanceMeters: Double) : LocationTaskUiState
    data object InvalidInput : LocationTaskUiState
    data object Recording : LocationTaskUiState
    data class RecordFailed(val message: String) : LocationTaskUiState
    data class NotAccepted(val reason: String) : LocationTaskUiState
}

/**
 * State holder managing location task state transitions and event delivery.
 *
 * @property fetchLocation Function supplying single location fetch result.
 * @property judge Pure Kotlin judge evaluating location readings against target.
 * @property sink Sink delivering completed optional task events to progress repository.
 * @property alreadyCompleted Whether the task was already completed in the current run progress.
 * @property scope Coroutine scope for running async operations.
 */
class LocationTaskStateHolder(
    private val fetchLocation: suspend () -> LocationFetchResult,
    private val judge: LocationTaskJudge = LocationTaskJudge(),
    private val sink: OptionalTaskEventSink,
    alreadyCompleted: Boolean,
    private val scope: CoroutineScope,
    private val currentTimeMillis: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow<LocationTaskUiState>(
        if (alreadyCompleted) LocationTaskUiState.Completed else LocationTaskUiState.Idle
    )
    val state: StateFlow<LocationTaskUiState> = _state.asStateFlow()

    private val _mapReading = MutableStateFlow<LocationMapReading?>(null)
    val mapReading: StateFlow<LocationMapReading?> = _mapReading.asStateFlow()

    private var pendingEvent: OptionalTaskEvent? = null
    private var deliverySucceeded: Boolean = alreadyCompleted

    /**
     * Trigger location check on user button click.
     * Ignored if state is [LocationTaskUiState.Completed], [LocationTaskUiState.NotAccepted],
     * [LocationTaskUiState.Checking], or [LocationTaskUiState.Recording].
     */
    fun check() {
        val currentState = _state.value
        if (currentState is LocationTaskUiState.Completed ||
            currentState is LocationTaskUiState.NotAccepted ||
            currentState is LocationTaskUiState.Checking ||
            currentState is LocationTaskUiState.Recording
        ) {
            return
        }

        _state.value = LocationTaskUiState.Checking
        scope.launch {
            try {
                val fetchResult = fetchLocation()
                handleFetchResult(fetchResult)
            } catch (e: CancellationException) {
                _state.value = LocationTaskUiState.Idle
                throw e
            } catch (e: Exception) {
                _state.value = LocationTaskUiState.Unavailable
            }
        }
    }

    private suspend fun handleFetchResult(result: LocationFetchResult) {
        when (result) {
            is LocationFetchResult.PlayServicesUnavailable -> {
                _state.value = LocationTaskUiState.PlayServicesUnavailable
            }
            is LocationFetchResult.PermissionDenied -> {
                _state.value = LocationTaskUiState.PermissionDenied
            }
            is LocationFetchResult.ApproximateOnly -> {
                _state.value = LocationTaskUiState.ApproximateOnly
            }
            is LocationFetchResult.LocationDisabled -> {
                _state.value = LocationTaskUiState.LocationDisabled(result.resolution)
            }
            is LocationFetchResult.Timeout -> {
                _state.value = LocationTaskUiState.Timeout
            }
            is LocationFetchResult.Unavailable -> {
                _state.value = LocationTaskUiState.Unavailable
            }
            is LocationFetchResult.MockLocationRejected -> {
                _state.value = LocationTaskUiState.MockLocationRejected
            }
            is LocationFetchResult.Success -> {
                val eval = judge.evaluate(result.reading)
                if (eval.outcome !is LocationTaskOutcome.InvalidInput) {
                    val reading = result.reading
                    _mapReading.value = LocationMapReading(
                        latitude = reading.latitude,
                        longitude = reading.longitude,
                        accuracyMeters = reading.accuracyMeters,
                        checkedAtMillis = currentTimeMillis(),
                        distanceMeters = LocationTaskJudge.calculateHaversineDistanceMeters(
                            reading.latitude, reading.longitude,
                            JudgeConfig.LOCATION_TARGET_LATITUDE, JudgeConfig.LOCATION_TARGET_LONGITUDE
                        )
                    )
                }
                if (eval.event != null) {
                    pendingEvent = eval.event
                }
                handleEvaluation(eval)
            }
        }
    }

    private suspend fun handleEvaluation(eval: LocationTaskEvaluation) {
        when (val outcome = eval.outcome) {
            is LocationTaskOutcome.InvalidInput -> {
                _state.value = LocationTaskUiState.InvalidInput
            }
            is LocationTaskOutcome.AccuracyTooLow -> {
                _state.value = LocationTaskUiState.AccuracyTooLow(outcome.accuracyMeters)
            }
            is LocationTaskOutcome.Outside -> {
                _state.value = LocationTaskUiState.Outside(outcome.distanceMeters)
            }
            is LocationTaskOutcome.Inside -> {
                if (deliverySucceeded) {
                    _state.value = LocationTaskUiState.Completed
                } else {
                    val eventToDeliver = pendingEvent
                    if (eventToDeliver != null) {
                        deliverEvent(eventToDeliver)
                    } else {
                        _state.value = LocationTaskUiState.Completed
                    }
                }
            }
        }
    }

    private suspend fun deliverEvent(event: OptionalTaskEvent) {
        _state.value = LocationTaskUiState.Recording
        try {
            when (val delivery = sink.deliver(event)) {
                is OptionalTaskDelivery.Delivered -> {
                    deliverySucceeded = true
                    _state.value = LocationTaskUiState.Completed
                }
                is OptionalTaskDelivery.Rejected -> {
                    _state.value = LocationTaskUiState.NotAccepted(delivery.reason)
                }
                is OptionalTaskDelivery.Failed -> {
                    _state.value = LocationTaskUiState.RecordFailed(delivery.cause)
                }
                is OptionalTaskDelivery.NotConnected -> {
                    _state.value = LocationTaskUiState.RecordFailed("Not connected")
                }
            }
        } catch (e: CancellationException) {
            _state.value = LocationTaskUiState.RecordFailed("Cancelled")
            throw e
        } catch (e: Exception) {
            _state.value = LocationTaskUiState.RecordFailed(e.localizedMessage ?: "Delivery error")
        }
    }

    /**
     * Retries delivery of stored pending event without fetching location again.
     */
    fun retryRecord() {
        val currentState = _state.value
        if (currentState is LocationTaskUiState.Completed ||
            currentState is LocationTaskUiState.NotAccepted ||
            currentState is LocationTaskUiState.Checking ||
            currentState is LocationTaskUiState.Recording
        ) {
            return
        }

        if (deliverySucceeded) {
            _state.value = LocationTaskUiState.Completed
            return
        }

        val eventToDeliver = pendingEvent ?: return
        scope.launch {
            try {
                deliverEvent(eventToDeliver)
            } catch (e: CancellationException) {
                _state.value = LocationTaskUiState.RecordFailed("Cancelled")
                throw e
            } catch (e: Exception) {
                _state.value = LocationTaskUiState.RecordFailed(e.localizedMessage ?: "Delivery error")
            }
        }
    }

    /**
     * Call when location permission request completes.
     */
    fun onPermissionResult(
        fineGranted: Boolean,
        coarseGranted: Boolean,
        shouldShowRationale: Boolean
    ) {
        val currentState = _state.value
        if (currentState is LocationTaskUiState.Completed ||
            currentState is LocationTaskUiState.NotAccepted
        ) {
            return
        }

        if (fineGranted) {
            check()
        } else if (coarseGranted) {
            _state.value = LocationTaskUiState.ApproximateOnly
        } else if (shouldShowRationale) {
            _state.value = LocationTaskUiState.PermissionDenied
        } else {
            _state.value = LocationTaskUiState.PermissionPermanentlyDenied
        }
    }

    /**
     * Call when location settings resolution result completes.
     */
    fun onSettingsResolutionResult(ok: Boolean) {
        val currentState = _state.value
        if (currentState is LocationTaskUiState.Completed ||
            currentState is LocationTaskUiState.NotAccepted
        ) {
            return
        }

        if (ok) {
            check()
        } else {
            val currentRes = (currentState as? LocationTaskUiState.LocationDisabled)?.resolution
            _state.value = LocationTaskUiState.LocationDisabled(currentRes)
        }
    }

    /**
     * Call when returning from system Settings to re-check permission and location state.
     *
     * @param fineGranted Whether ACCESS_FINE_LOCATION permission is currently granted.
     * @param coarseGranted Whether ACCESS_COARSE_LOCATION permission is currently granted.
     * @param locationEnabled Whether system location services are currently enabled.
     */
    fun onReturnedFromSettings(
        fineGranted: Boolean,
        coarseGranted: Boolean,
        locationEnabled: Boolean
    ) {
        when (_state.value) {
            is LocationTaskUiState.PermissionPermanentlyDenied -> {
                if (fineGranted) {
                    _state.value = LocationTaskUiState.Idle
                } else if (coarseGranted) {
                    _state.value = LocationTaskUiState.ApproximateOnly
                }
            }
            is LocationTaskUiState.LocationDisabled -> {
                if (locationEnabled) {
                    _state.value = LocationTaskUiState.Idle
                }
            }
            else -> {
                // Do nothing in every other state
            }
        }
    }
}
