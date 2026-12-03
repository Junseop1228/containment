package com.example.containment.qr

/**
 * Result of parsing a scanned QR payload string.
 */
sealed interface QrScanResult {
    data class Valid(val otherUid: String) : QrScanResult
    data object InvalidFormat : QrScanResult
    data object OwnCode : QrScanResult
}

/**
 * Utility object for encoding and parsing CONTAINMENT user QR payloads.
 */
object QrPayload {
    const val PREFIX = "CONTAINMENT:v1:"
    private val UID_REGEX = Regex("^[A-Za-z0-9]{1,128}$")

    fun isValidUid(uid: String): Boolean = UID_REGEX.matches(uid)

    fun encode(uid: String): String {
        require(isValidUid(uid)) { "Invalid UID: '$uid'" }
        return PREFIX + uid
    }

    fun parse(raw: String?, selfUid: String?): QrScanResult {
        if (raw == null) return QrScanResult.InvalidFormat
        val trimmed = raw.trim()
        if (trimmed.isBlank() || !trimmed.startsWith(PREFIX)) {
            return QrScanResult.InvalidFormat
        }
        val uid = trimmed.removePrefix(PREFIX)
        if (!isValidUid(uid)) {
            return QrScanResult.InvalidFormat
        }
        if (selfUid != null && uid == selfUid) {
            return QrScanResult.OwnCode
        }
        return QrScanResult.Valid(uid)
    }
}
