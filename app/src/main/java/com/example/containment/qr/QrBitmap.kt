package com.example.containment.qr

import android.graphics.Bitmap
import androidx.annotation.ColorInt
import com.google.zxing.common.BitMatrix

/**
 * Converts a ZXing [BitMatrix] into an Android [Bitmap].
 */
fun BitMatrix.toBitmap(@ColorInt dark: Int, @ColorInt light: Int): Bitmap {
    val w = width
    val h = height
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
        val offset = y * w
        for (x in 0 until w) {
            pixels[offset + x] = if (get(x, y)) dark else light
        }
    }
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    return bitmap
}
