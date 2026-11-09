package com.example.containment.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.CyanAccentGlow

@Composable
fun SignalRingsView(
    modifier: Modifier = Modifier,
    tiltDegrees: Float = 0f,
    signalPercent: Int = 50
) {
    Box(
        modifier = modifier.size(240.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerOffset = Offset(size.width / 2f, size.height / 2f)

            // Outer ring
            drawOval(
                color = BorderDark,
                topLeft = Offset(size.width * 0.1f, size.height * 0.05f),
                size = Size(size.width * 0.8f, size.height * 0.9f),
                style = Stroke(width = 2.dp.toPx())
            )

            // Mid dashed ring
            drawOval(
                color = CyanAccent.copy(alpha = 0.4f),
                topLeft = Offset(size.width * 0.2f, size.height * 0.15f),
                size = Size(size.width * 0.6f, size.height * 0.7f),
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
            )

            // Inner ring
            drawOval(
                color = CyanAccent,
                topLeft = Offset(size.width * 0.3f, size.height * 0.25f),
                size = Size(size.width * 0.4f, size.height * 0.5f),
                style = Stroke(width = 2.dp.toPx())
            )

            // Glowing core tracking tilt degrees
            val maxTiltOffset = size.width * 0.25f
            val normalizedTilt = (tiltDegrees / 45f).coerceIn(-1f, 1f)
            val coreX = centerOffset.x + (normalizedTilt * maxTiltOffset)
            val coreY = centerOffset.y + (1f - (signalPercent / 100f)) * 20.dp.toPx()

            // Outer glow
            drawCircle(
                color = CyanAccentGlow,
                radius = 16.dp.toPx(),
                center = Offset(coreX, coreY)
            )

            // Core dot
            drawCircle(
                color = CyanAccent,
                radius = 6.dp.toPx(),
                center = Offset(coreX, coreY)
            )
        }
    }
}
