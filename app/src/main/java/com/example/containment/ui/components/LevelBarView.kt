package com.example.containment.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground

@Composable
fun LevelBarView(
    modifier: Modifier = Modifier,
    tiltDegrees: Float = 0f,
    maxTilt: Float = 30f
) {
    val clampedTilt = tiltDegrees.coerceIn(-maxTilt, maxTilt)

    val animatedTilt by animateFloatAsState(
        targetValue = clampedTilt,
        animationSpec = tween(durationMillis = 150),
        label = "tiltAnimation"
    )

    // Ratio from 0f to 1f (-30° to +30°)
    val ratio = (animatedTilt / maxTilt + 1f) / 2f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(32.dp)) {
            val w = size.width
            val h = size.height

            // Track geometry
            val trackLeft = 16f
            val trackTop = 4f
            val trackWidth = w - 32f
            val trackHeight = h - 8f
            val trackCorner = 8.dp.toPx()

            // Draw filled track background
            drawRoundRect(
                color = PanelBackground,
                topLeft = Offset(trackLeft, trackTop),
                size = Size(trackWidth, trackHeight),
                cornerRadius = CornerRadius(trackCorner, trackCorner)
            )
            // Track border
            drawRoundRect(
                color = BorderDark,
                topLeft = Offset(trackLeft, trackTop),
                size = Size(trackWidth, trackHeight),
                cornerRadius = CornerRadius(trackCorner, trackCorner),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Block geometry (Width ~14% of track, Height ~75% of track inner height)
            val blockWidth = trackWidth * 0.14f
            val blockHeight = trackHeight * 0.75f
            val blockCorner = 4.dp.toPx()

            // Center movement range clamped so block stays entirely within track
            val minCenterX = trackLeft + blockWidth / 2f + 4f
            val maxCenterX = trackLeft + trackWidth - blockWidth / 2f - 4f
            val blockCenterX = minCenterX + ratio * (maxCenterX - minCenterX)
            val blockCenterY = trackTop + trackHeight / 2f

            val blockLeft = blockCenterX - blockWidth / 2f
            val blockTop = blockCenterY - blockHeight / 2f

            // Draw sliding block
            drawRoundRect(
                color = CyanAccent,
                topLeft = Offset(blockLeft, blockTop),
                size = Size(blockWidth, blockHeight),
                cornerRadius = CornerRadius(blockCorner, blockCorner)
            )
        }
    }
}

@Preview(name = "Center (0°)", showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun LevelBarCenterPreview() {
    ContainmentTheme {
        LevelBarView(tiltDegrees = 0f)
    }
}

@Preview(name = "Left Max (-30°)", showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun LevelBarLeftPreview() {
    ContainmentTheme {
        LevelBarView(tiltDegrees = -30f)
    }
}

@Preview(name = "Right Max (+30°)", showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun LevelBarRightPreview() {
    ContainmentTheme {
        LevelBarView(tiltDegrees = 30f)
    }
}
