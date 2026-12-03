package com.example.containment.qr

import com.google.zxing.BinaryBitmap
import com.google.zxing.LuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test

class QrCodeMatrixTest {

    private class BitMatrixLuminanceSource(private val matrix: BitMatrix) :
        LuminanceSource(matrix.width, matrix.height) {

        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val result = row ?: ByteArray(width)
            for (x in 0 until width) {
                result[x] = if (matrix.get(x, y)) 0 else 255.toByte()
            }
            return result
        }

        override fun getMatrix(): ByteArray {
            val w = width
            val h = height
            val result = ByteArray(w * h)
            for (y in 0 until h) {
                val offset = y * w
                for (x in 0 until w) {
                    result[offset + x] = if (matrix.get(x, y)) 0 else 255.toByte()
                }
            }
            return result
        }
    }

    @Test
    fun encodeAndDecodeQrMatrixMatchesContent() {
        val content = QrPayload.encode("abcDEF123")
        val bitMatrix = QrCodeMatrix.encode(content, 256)

        val luminanceSource = BitMatrixLuminanceSource(bitMatrix)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(luminanceSource))
        val reader = QRCodeReader()
        val result = reader.decode(binaryBitmap)

        assertEquals(content, result.text)
    }
}
