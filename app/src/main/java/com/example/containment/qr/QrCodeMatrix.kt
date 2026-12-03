package com.example.containment.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Generates a ZXing [BitMatrix] for the given string content.
 */
object QrCodeMatrix {
    fun encode(content: String, sizePx: Int): BitMatrix {
        require(sizePx > 0) { "sizePx must be greater than 0: $sizePx" }
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val writer = QRCodeWriter()
        return writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    }
}
