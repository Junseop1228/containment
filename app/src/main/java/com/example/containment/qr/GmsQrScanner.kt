package com.example.containment.qr

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Android implementation of [QrScannerPort] using Google Play Services GMS Code Scanner.
 */
class GmsQrScanner(
    private val context: Context
) : QrScannerPort {

    override suspend fun scan(): QrScannerOutcome {
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
            return QrScannerOutcome.Unavailable
        }

        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)

        return try {
            suspendCancellableCoroutine { continuation ->
                scanner.startScan()
                    .addOnSuccessListener { barcode ->
                        if (continuation.isActive) {
                            continuation.resume(QrScannerOutcome.Scanned(barcode.rawValue ?: ""))
                        }
                    }
                    .addOnCanceledListener {
                        if (continuation.isActive) {
                            continuation.resume(QrScannerOutcome.Cancelled)
                        }
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(QrScannerOutcome.Unavailable)
                        }
                    }
            }
        } catch (_: Exception) {
            QrScannerOutcome.Unavailable
        }
    }
}
