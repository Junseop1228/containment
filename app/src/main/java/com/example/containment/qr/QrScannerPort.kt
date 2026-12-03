package com.example.containment.qr

/**
 * Outcome of attempting a QR code scan.
 */
sealed interface QrScannerOutcome {
    data class Scanned(val raw: String) : QrScannerOutcome
    data object Cancelled : QrScannerOutcome
    data object Unavailable : QrScannerOutcome
}

/**
 * Port interface for QR code scanner hardware/service interactions.
 */
interface QrScannerPort {
    suspend fun scan(): QrScannerOutcome
}
