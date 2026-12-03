package com.example.containment.ui.screens.tasks

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.qr.PublicProfileLookup
import com.example.containment.qr.PublicProfileLookupResult
import com.example.containment.qr.QrPayload
import com.example.containment.qr.QrScanResult
import com.example.containment.qr.QrScannerOutcome
import com.example.containment.qr.QrScannerPort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface RecordLinkUiState {
    data object Idle : RecordLinkUiState
    data object Scanning : RecordLinkUiState
    data object Verifying : RecordLinkUiState
    data object Recording : RecordLinkUiState

    data class Linked(val displayName: String?) : RecordLinkUiState

    data object InvalidCode : RecordLinkUiState
    data object OwnCode : RecordLinkUiState
    data object ScannerUnavailable : RecordLinkUiState

    data object UnknownAccount : RecordLinkUiState
    data object LookupUnavailable : RecordLinkUiState
    data class LookupFailed(val message: String) : RecordLinkUiState

    data class RecordFailed(val message: String) : RecordLinkUiState
    data class NotAccepted(val reason: String) : RecordLinkUiState

    data object UnavailableInDevelopment : RecordLinkUiState
}

class RecordLinkStateHolder(
    private val lookup: PublicProfileLookup,
    private val sink: OptionalTaskEventSink,
    private val selfUid: String?,
    alreadyLinked: Boolean,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<RecordLinkUiState>(
        if (alreadyLinked) RecordLinkUiState.Linked(null) else RecordLinkUiState.Idle
    )
    val state: StateFlow<RecordLinkUiState> = _state.asStateFlow()

    private var pendingEvent: OptionalTaskEvent.ExternalRecordLinked? = null
    private var pendingDisplayName: String? = null
    private var deliverySucceeded: Boolean = alreadyLinked
    private var activeJob: Job? = null

    fun startScan(scanner: QrScannerPort) {
        val current = _state.value
        if (current is RecordLinkUiState.Scanning ||
            current is RecordLinkUiState.Verifying ||
            current is RecordLinkUiState.Recording ||
            current is RecordLinkUiState.NotAccepted
        ) {
            return
        }

        _state.value = RecordLinkUiState.Scanning
        activeJob = scope.launch {
            try {
                val outcome = try {
                    scanner.scan()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    _state.value = RecordLinkUiState.ScannerUnavailable
                    return@launch
                }

                when (outcome) {
                    QrScannerOutcome.Cancelled -> {
                        _state.value = RecordLinkUiState.Idle
                    }
                    QrScannerOutcome.Unavailable -> {
                        _state.value = RecordLinkUiState.ScannerUnavailable
                    }
                    is QrScannerOutcome.Scanned -> {
                        handleScannedRaw(outcome.raw)
                    }
                }
            } catch (e: CancellationException) {
                _state.value = RecordLinkUiState.Idle
                throw e
            } catch (e: Exception) {
                _state.value = RecordLinkUiState.ScannerUnavailable
            }
        }
    }

    private suspend fun handleScannedRaw(raw: String) {
        when (val parseResult = QrPayload.parse(raw, selfUid)) {
            QrScanResult.InvalidFormat -> {
                _state.value = RecordLinkUiState.InvalidCode
            }
            QrScanResult.OwnCode -> {
                _state.value = RecordLinkUiState.OwnCode
            }
            is QrScanResult.Valid -> {
                _state.value = RecordLinkUiState.Verifying
                handleLookup(parseResult.otherUid)
            }
        }
    }

    private suspend fun handleLookup(uid: String) {
        val lookupResult = try {
            lookup.find(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = RecordLinkUiState.LookupFailed(e.localizedMessage ?: "Lookup error")
            return
        }

        when (lookupResult) {
            is PublicProfileLookupResult.Found -> {
                val event = OptionalTaskEvent.ExternalRecordLinked(uid)
                pendingEvent = event
                pendingDisplayName = lookupResult.profile.displayName
                deliver(event, lookupResult.profile.displayName)
            }
            PublicProfileLookupResult.NotFound -> {
                _state.value = RecordLinkUiState.UnknownAccount
            }
            PublicProfileLookupResult.Unavailable -> {
                _state.value = RecordLinkUiState.LookupUnavailable
            }
            is PublicProfileLookupResult.Failed -> {
                _state.value = RecordLinkUiState.LookupFailed(lookupResult.message)
            }
        }
    }

    private suspend fun deliver(event: OptionalTaskEvent.ExternalRecordLinked, displayName: String?) {
        _state.value = RecordLinkUiState.Recording
        try {
            when (val delivery = sink.deliver(event)) {
                is OptionalTaskDelivery.Delivered -> {
                    deliverySucceeded = true
                    _state.value = RecordLinkUiState.Linked(displayName)
                }
                is OptionalTaskDelivery.Rejected -> {
                    _state.value = RecordLinkUiState.NotAccepted(delivery.reason)
                }
                is OptionalTaskDelivery.Failed -> {
                    _state.value = RecordLinkUiState.RecordFailed(delivery.cause)
                }
                OptionalTaskDelivery.NotConnected -> {
                    _state.value = RecordLinkUiState.RecordFailed("Not connected")
                }
            }
        } catch (e: CancellationException) {
            _state.value = RecordLinkUiState.RecordFailed("Cancelled")
            throw e
        } catch (e: Exception) {
            _state.value = RecordLinkUiState.RecordFailed(e.localizedMessage ?: "Delivery error")
        }
    }

    fun retryRecord() {
        val current = _state.value
        if (current is RecordLinkUiState.Scanning ||
            current is RecordLinkUiState.Verifying ||
            current is RecordLinkUiState.Recording ||
            current is RecordLinkUiState.NotAccepted
        ) {
            return
        }

        if (deliverySucceeded) {
            _state.value = RecordLinkUiState.Linked(pendingDisplayName)
            return
        }

        val eventToDeliver = pendingEvent ?: return
        val displayName = pendingDisplayName
        activeJob = scope.launch {
            try {
                deliver(eventToDeliver, displayName)
            } catch (e: CancellationException) {
                _state.value = RecordLinkUiState.RecordFailed("Cancelled")
                throw e
            } catch (e: Exception) {
                _state.value = RecordLinkUiState.RecordFailed(e.localizedMessage ?: "Delivery error")
            }
        }
    }
}
