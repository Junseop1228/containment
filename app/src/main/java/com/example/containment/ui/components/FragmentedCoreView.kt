package com.example.containment.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import kotlinx.coroutines.delay
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun FragmentedCoreView(
    modifier: Modifier = Modifier,
    restoreProgress: Float = 0f, // 0f to 1f
    stabilizeProgress: Float = 0f, // 0f to 1f
    impact: Boolean = false,
    state: Int = 0, // 0: Initial, 1: Restoring, 2: Hold Stable, 3: Success
    isResumed: Boolean = true,
    noiseCellSize: Int = 2 // 1, 2, or 3 pixels
) {
    // Cache Path objects outside draw block
    val piecePaths = remember {
        listOf(
            PathParser.createPathFromPathData("M 80 55 L 105 40 L 125 52 L 112 68 L 88 68 Z").asComposePath(),
            PathParser.createPathFromPathData("M 137 49 L 163 55 L 169 78 L 147 84 L 130 67 Z").asComposePath(),
            PathParser.createPathFromPathData("M 86 82 L 108 76 L 123 93 L 112 113 L 88 108 Z").asComposePath(),
            PathParser.createPathFromPathData("M 130 89 L 153 84 L 170 102 L 158 121 L 135 116 Z").asComposePath()
        )
    }
    val seamPath = remember {
        PathParser.createPathFromPathData("M112 68L125 84L130 67M123 93L125 84L147 84M125 84L135 116").asComposePath()
    }
    val pulsePath = remember {
        PathParser.createPathFromPathData("M63 85H45M187 85h18M125 23V11M125 147v12").asComposePath()
    }

    val width = (250 / noiseCellSize).coerceAtLeast(10)
    val height = (170 / noiseCellSize).coerceAtLeast(10)

    val noiseBitmap = remember(width, height) {
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    }
    val pixels = remember(width, height) {
        IntArray(width * height)
    }

    var noiseTick by remember { mutableIntStateOf(0) }

    // Noise animation ticker (~15fps / ~66ms interval)
    LaunchedEffect(isResumed, noiseCellSize) {
        if (isResumed) {
            val random = Random(System.currentTimeMillis())
            while (true) {
                val centerX = width / 2f
                val centerY = height / 2f
                val maxRadius = width.coerceAtMost(height) / 2f * 0.95f

                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val idx = y * width + x
                        val dx = x - centerX
                        val dy = y - centerY
                        val dist = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                        if (dist > maxRadius) {
                            pixels[idx] = AndroidColor.TRANSPARENT
                            continue
                        }

                        // Edge fade only at outer boundary (outer 20% ring)
                        val normDist = (dist / maxRadius).coerceIn(0f, 1f)
                        val edgeFactor = if (normDist > 0.8f) {
                            (1f - (normDist - 0.8f) / 0.2f).coerceIn(0f, 1f)
                        } else {
                            1f
                        }

                        // Palette: Dark black/gray dominant, medium gray, visible light gray
                        val roll = random.nextFloat()
                        val (r, g, b) = when {
                            roll < 0.70f -> {
                                val v = random.nextInt(12, 28) // #0C0C12 ~ #1C1C24
                                Triple(v, v, v + 2)
                            }
                            roll < 0.95f -> {
                                val v = random.nextInt(45, 85) // #2D2D3D ~ #55556B
                                Triple(v, v, v + 6)
                            }
                            else -> {
                                Triple(160, 160, 166) // light gray #A0A0A6
                            }
                        }

                        // Interpolate towards background (#08080A -> r=8, g=8, b=10) at outer edges
                        val bgR = 8
                        val bgG = 8
                        val bgB = 10
                        val finalR = (bgR + (r - bgR) * edgeFactor).toInt()
                        val finalG = (bgG + (g - bgG) * edgeFactor).toInt()
                        val finalB = (bgB + (b - bgB) * edgeFactor).toInt()

                        pixels[idx] = AndroidColor.rgb(finalR, finalG, finalB)
                    }
                }
                noiseBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
                noiseTick++
                delay(66.milliseconds)
            }
        }
    }

    Box(
        modifier = modifier.size(250.dp, 170.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scaleX = size.width / 250f
            val scaleY = size.height / 170f

            scale(scaleX, scaleY, pivot = Offset.Zero) {
                val currentTick = noiseTick
                if (currentTick < 0) {
                    // no-op
                }

                // 1. Guide circles & grid (fixed position)
                drawCircle(
                    color = BorderDark,
                    radius = 52f,
                    center = Offset(125f, 85f),
                    style = Stroke(width = 1.5f)
                )
                drawCircle(
                    color = CyanAccent.copy(alpha = 0.3f),
                    radius = 39f,
                    center = Offset(125f, 85f),
                    style = Stroke(
                        width = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 10f), 0f)
                    )
                )

                // 2. Fixed Fragmented Core (Assembled position from start, no movement)
                val done = state >= 3
                piecePaths.forEach { path ->
                    val coreAlpha = 0.5f + restoreProgress * 0.5f
                    val color = if (done) CyanAccent else CyanAccent.copy(alpha = coreAlpha)

                    drawPath(
                        path = path,
                        color = color.copy(alpha = 0.15f * coreAlpha)
                    )
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = 1.5f)
                    )
                }

                // 3. Seam lines
                drawPath(
                    path = seamPath,
                    color = CyanAccent.copy(alpha = 0.4f + restoreProgress * 0.6f),
                    style = Stroke(width = 1f)
                )

                // 4. Signal Center Dot
                drawCircle(
                    color = CyanAccent,
                    radius = if (done) 5f else 3f,
                    center = Offset(125f, 84f)
                )

                // 5. Transient impact flash
                if (impact) {
                    drawCircle(
                        color = AlertRed.copy(alpha = 0.8f),
                        radius = 31f,
                        center = Offset(125f, 84f),
                        style = Stroke(width = 2f)
                    )
                }

                // 6. Hold ring / Stabilization progress (state 2 / Hold Stable)
                if (state == 2 && !done) {
                    drawCircle(
                        color = CyanAccent,
                        radius = 61f,
                        center = Offset(125f, 85f),
                        style = Stroke(
                            width = 2f + stabilizeProgress * 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f), 0f)
                        )
                    )
                }

                // 7. Completion pulse (state 3 / Success)
                if (done) {
                    drawPath(
                        path = pulsePath,
                        color = CyanAccent,
                        style = Stroke(width = 2f)
                    )
                }

                // 8. Dark Monochrome Pixel Noise Layer
                // Base noise layer opacity updated to 0.90f as requested, scaling with (1f - restoreProgress)
                val baseNoiseOpacity = 0.90f
                val noiseAlpha = if (done) 0f else (1f - restoreProgress).coerceIn(0f, 1f) * baseNoiseOpacity
                if (noiseAlpha > 0.001f) {
                    drawImage(
                        image = noiseBitmap.asImageBitmap(),
                        dstSize = IntSize(250, 170),
                        alpha = noiseAlpha,
                        filterQuality = FilterQuality.None
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun FragmentedCoreInitialPreview() {
    ContainmentTheme {
        FragmentedCoreView(restoreProgress = 0f, state = 0)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun FragmentedCore25Preview() {
    ContainmentTheme {
        FragmentedCoreView(restoreProgress = 0.25f, state = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun FragmentedCore50Preview() {
    ContainmentTheme {
        FragmentedCoreView(restoreProgress = 0.50f, state = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun FragmentedCore75Preview() {
    ContainmentTheme {
        FragmentedCoreView(restoreProgress = 0.75f, state = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun FragmentedCoreHoldStablePreview() {
    ContainmentTheme {
        FragmentedCoreView(restoreProgress = 1.0f, stabilizeProgress = 0.6f, state = 2)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF08080A)
@Composable
fun FragmentedCoreSuccessPreview() {
    ContainmentTheme {
        FragmentedCoreView(restoreProgress = 1.0f, stabilizeProgress = 1.0f, state = 3)
    }
}
