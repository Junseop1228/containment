package com.example.containment.ui.ending

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Renders abstract digital art compositions tailored to each ending concept.
 */
@Composable
fun EndingArtworkView(
    artType: EndingArtType,
    theme: EndingTheme,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(180.dp)
) {
    Box(
        modifier = modifier
            .background(theme.cardBackground, shape = RoundedCornerShape(16.dp))
            .border(1.dp, theme.primaryColor.copy(alpha = 0.6f), shape = RoundedCornerShape(16.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val primary = theme.primaryColor
            val glow = theme.accentGlow

            when (artType) {
                EndingArtType.CLEAN_SLATE_VOID -> {
                    // Grid lines fading into void
                    for (i in 1..5) {
                        val y = h * (i / 6f)
                        drawLine(
                            color = primary.copy(alpha = 0.2f * i),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    drawCircle(
                        color = primary.copy(alpha = 0.15f),
                        center = Offset(w / 2f, h / 2f),
                        radius = h * 0.35f
                    )
                }
                EndingArtType.LAST_WORDS_STATIC -> {
                    // Oscillating fading signal wave
                    val path = Path().apply {
                        moveTo(0f, h / 2f)
                        val steps = 20
                        for (i in 0..steps) {
                            val x = w * (i.toFloat() / steps)
                            val y = h / 2f + (if (i % 2 == 0) -1f else 1f) * (h * 0.25f) * (1f - (i.toFloat() / steps))
                            lineTo(x, y)
                        }
                    }
                    drawPath(path = path, color = primary, style = Stroke(width = 2.dp.toPx()))
                }
                EndingArtType.RESIDUAL_SIGNAL_WAVE -> {
                    // Concentric wave interference
                    for (r in 1..4) {
                        drawCircle(
                            color = glow.copy(alpha = 0.15f * (5 - r)),
                            center = Offset(w / 2f, h / 2f),
                            radius = (h * 0.12f) * r,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
                EndingArtType.TAKEOVER_CIRCUIT -> {
                    // Sharp expanding circuit vectors
                    val path = Path().apply {
                        moveTo(w * 0.1f, h * 0.8f)
                        lineTo(w * 0.4f, h * 0.8f)
                        lineTo(w * 0.6f, h * 0.3f)
                        lineTo(w * 0.9f, h * 0.3f)
                    }
                    drawPath(path = path, color = primary, style = Stroke(width = 3.dp.toPx()))
                    drawCircle(color = glow, center = Offset(w * 0.9f, h * 0.3f), radius = 6.dp.toPx())
                }
                EndingArtType.OPEN_DOOR_PORTAL -> {
                    // Unbolted portal threshold
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(w * 0.35f, h * 0.2f),
                        size = Size(w * 0.3f, h * 0.6f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawLine(
                        color = glow,
                        start = Offset(w * 0.5f, 0f),
                        end = Offset(w * 0.5f, h),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                EndingArtType.MUTUAL_AGREEMENT_EQUILIBRIUM -> {
                    // Interlocking symmetrical rings
                    drawCircle(
                        color = primary,
                        center = Offset(w * 0.42f, h / 2f),
                        radius = h * 0.25f,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = glow,
                        center = Offset(w * 0.58f, h / 2f),
                        radius = h * 0.25f,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                EndingArtType.SEALED_ARCHIVE_VAULT -> {
                    // Vault grid with lock box
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(w * 0.35f, h * 0.25f),
                        size = Size(w * 0.3f, h * 0.5f),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawCircle(color = primary, center = Offset(w * 0.5f, h * 0.45f), radius = 8.dp.toPx())
                }
                EndingArtType.THE_WITNESS_EYE -> {
                    // Concentric observer ring
                    drawCircle(
                        color = primary,
                        center = Offset(w / 2f, h / 2f),
                        radius = h * 0.28f,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(color = glow, center = Offset(w / 2f, h / 2f), radius = 10.dp.toPx())
                }
                EndingArtType.BROKEN_PROTOCOL_BREACH -> {
                    // Fractured shield
                    val path = Path().apply {
                        moveTo(w * 0.5f, h * 0.2f)
                        lineTo(w * 0.7f, h * 0.35f)
                        lineTo(w * 0.6f, h * 0.7f)
                        lineTo(w * 0.5f, h * 0.8f)
                        lineTo(w * 0.4f, h * 0.7f)
                        lineTo(w * 0.3f, h * 0.35f)
                        close()
                    }
                    drawPath(path = path, color = primary, style = Stroke(width = 2.dp.toPx()))
                    drawLine(
                        color = AlertRed,
                        start = Offset(w * 0.35f, h * 0.3f),
                        end = Offset(w * 0.65f, h * 0.7f),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }
    }
}

private val AlertRed = Color(0xFFEF5350)
