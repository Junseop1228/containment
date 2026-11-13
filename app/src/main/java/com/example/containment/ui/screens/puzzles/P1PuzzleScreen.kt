package com.example.containment.ui.screens.puzzles

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.containment.BuildConfig
import com.example.containment.judge.JudgeConfig
import com.example.containment.judge.JudgeEvent
import com.example.containment.judge.JudgeState
import com.example.containment.judge.P1TiltJudge
import com.example.containment.judge.SensorSample
import com.example.containment.sensor.SensorSampleEffect
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.PuzzleId
import com.example.containment.story.SaveStatus
import com.example.containment.ui.components.LevelBarView
import com.example.containment.ui.components.P1WaveView
import com.example.containment.ui.components.PuzzleFrame
import com.example.containment.ui.components.TextRestorationView
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

object P1SuccessConfig {
    const val EDGE_GLOW_DURATION_MS = 1500L // t = 0 ~ 1.5s
    const val TOTAL_SUCCESS_DISPLAY_MS = 5000L // t = 5s total display time
    const val SUCCESS_RIPPLE_ALPHA = 0.15f // softer ripple after success
}

@Composable
fun P1PuzzleScreen(
    repository: ProgressRepository?,
    onAbort: () -> Unit,
    onPuzzleSuccess: (String) -> Unit
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState == Lifecycle.State.RESUMED

    val defaultTotalStages = JudgeConfig.P1_STAGE_TARGET_ANGLES_DEG.size
    val judge = remember { P1TiltJudge() }
    val scope = rememberCoroutineScope()
    var judgeState by remember { mutableStateOf(JudgeState(totalStages = defaultTotalStages)) }
    var latestTiltDeg by remember { mutableFloatStateOf(0.0f) }
    var hasDeliveredSuccess by remember { mutableStateOf(false) }

    // Debug stage override to prevent sensor samples from overwriting manual taps during test
    var debugStageOverride by rememberSaveable { mutableStateOf(0) }

    // Success Timeline States (preserved across screen recreation)
    var successStarted by rememberSaveable { mutableStateOf(false) }
    var accumulatedSuccessMs by rememberSaveable { mutableLongStateOf(0L) }
    var saveFailedError by remember { mutableStateOf<Throwable?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    // Temporary session-stable text restoration order ("Save Me")
    val targetText = "Save Me"
    val nonSpaceIndices = remember(targetText) {
        targetText.indices.filter { targetText[it] != ' ' }
    }
    val revealOrder = rememberSaveable(targetText) {
        nonSpaceIndices.shuffled(Random(System.currentTimeMillis()))
    }

    SensorSampleEffect { sample ->
        if (sample.validity == SensorSample.Validity.OK || sample.validity == SensorSample.Validity.RESTARTED) {
            latestTiltDeg = sample.tiltDeg
        }
        val result = judge.onSample(sample)
        if (debugStageOverride == 0) {
            judgeState = result.state
        }
        if (result.event is JudgeEvent.PuzzleSolved && !hasDeliveredSuccess) {
            hasDeliveredSuccess = true
            successStarted = true
            scope.launch {
                repository?.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
            }
        }
    }

    // Active elapsed success time tracking in RESUMED state (t = 0 to 5s timeline)
    LaunchedEffect(isResumed, successStarted) {
        if (isResumed && successStarted) {
            var lastNanos = System.nanoTime()
            while (accumulatedSuccessMs < P1SuccessConfig.TOTAL_SUCCESS_DISPLAY_MS) {
                withFrameNanos { nanos ->
                    val delta = (nanos - lastNanos) / 1_000_000L
                    lastNanos = nanos
                    if (delta > 0 && delta < 200) {
                        accumulatedSuccessMs += delta
                    }
                }
                delay(16.milliseconds)
            }
            // After 5s display duration completed, check save status and navigate
            val saveStatus = repository?.saveStatus?.value
            if (saveStatus is SaveStatus.SaveFailed) {
                saveFailedError = saveStatus.cause
            } else {
                onPuzzleSuccess("CR-9092-B")
            }
        }
    }

    val totalStages = judgeState.totalStages
    val effectiveStage = if (debugStageOverride > 0) debugStageOverride else judgeState.currentStage
    val isEffectiveSuccess = successStarted || judgeState.status == JudgeState.Status.SUCCESS || debugStageOverride > totalStages

    val overallProgress = if (isEffectiveSuccess) {
        1.0f
    } else {
        ((effectiveStage - 1) + (if (debugStageOverride > 0) 1.0f else judgeState.progress)) / totalStages.toFloat()
    }.coerceIn(0.0f, 1.0f)

    val rippleAlphaTarget = when {
        isEffectiveSuccess -> P1SuccessConfig.SUCCESS_RIPPLE_ALPHA
        judgeState.status == JudgeState.Status.HOLDING -> 1.00f
        judgeState.status == JudgeState.Status.UNSUPPORTED || judgeState.status == JudgeState.Status.ABORTED -> 0.00f
        else -> 0.30f
    }

    val instructionText = when {
        isEffectiveSuccess -> "SIGNAL ALIGNED"
        judgeState.status == JudgeState.Status.UNSUPPORTED -> "SENSOR UNSUPPORTED"
        judgeState.status == JudgeState.Status.HOLDING -> "HOLDING TARGET..."
        else -> when (judgeState.hint) {
            JudgeState.Hint.LEFT -> "TILT LEFT ←"
            JudgeState.Hint.RIGHT -> "TILT RIGHT →"
            JudgeState.Hint.NONE -> "ALIGN SIGNAL"
        }
    }

    // Edge glow progress for t = 0 ~ 1.5s
    val edgeGlowProgress = (accumulatedSuccessMs / P1SuccessConfig.EDGE_GLOW_DURATION_MS.toFloat()).coerceIn(0f, 1f)
    val edgeGlowAlpha = if (successStarted && accumulatedSuccessMs < P1SuccessConfig.EDGE_GLOW_DURATION_MS) {
        (sin(edgeGlowProgress * Math.PI.toFloat())).coerceIn(0f, 1f) * 0.35f
    } else {
        0f
    }

    val animatedEdgeAlpha by animateFloatAsState(
        targetValue = edgeGlowAlpha,
        animationSpec = tween(150),
        label = "edgeGlow"
    )

    Box(modifier = Modifier.fillMaxSize().background(DarkBackground)) {
        PuzzleFrame(
            title = "SENSOR ALIGNMENT",
            containmentId = "07-114-C",
            statusText = if (isEffectiveSuccess) "ALIGNED" else "STAGE $effectiveStage/$totalStages (TILT: ${latestTiltDeg.toInt()}°)",
            onAbort = onAbort
        ) {
            val debugModifier = if (BuildConfig.DEBUG && !successStarted) {
                Modifier.clickable {
                    if (debugStageOverride == 0) {
                        debugStageOverride = judgeState.currentStage
                    }
                    if (debugStageOverride < totalStages) {
                        debugStageOverride++
                    } else {
                        debugStageOverride = totalStages + 1
                        successStarted = true
                        if (!hasDeliveredSuccess) {
                            hasDeliveredSuccess = true
                            scope.launch {
                                repository?.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
                            }
                        }
                    }
                }
            } else {
                Modifier
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(debugModifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Waveform & Ripple View (480:300 responsive ratio)
                P1WaveView(
                    q = overallProgress,
                    rippleAlphaTarget = rippleAlphaTarget,
                    isResumed = isResumed
                )

                // 2. Horizontal Level Bar (Rotating Bar)
                LevelBarView(
                    tiltDegrees = latestTiltDeg
                )

                // 3. Text Restoration Component ("Save Me" with session-stable random reveal order)
                TextRestorationView(
                    text = targetText,
                    restoreProgress = overallProgress,
                    revealOrder = revealOrder
                )

                // 4. Status feedback card / Save failure banner
                if (saveFailedError != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AlertRed.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp))
                            .border(1.dp, AlertRed, shape = RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Save Failed: ${saveFailedError?.localizedMessage}",
                            color = AlertRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    isSaving = true
                                    val success = repository?.retryLastSave() ?: false
                                    isSaving = false
                                    if (success) {
                                        saveFailedError = null
                                        onPuzzleSuccess("CR-9092-B")
                                    }
                                }
                            },
                            enabled = !isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = DarkBackground),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(if (isSaving) "Saving..." else "Retry Save", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                            .border(1.dp, BorderDark, shape = RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (judgeState.status == JudgeState.Status.UNSUPPORTED)
                                    "Required sensor is not available on this device"
                                else if (BuildConfig.DEBUG && debugStageOverride > 0)
                                    "DEBUG STEP $effectiveStage/$totalStages (TAP TO ADVANCE)"
                                else
                                    instructionText,
                                color = if (judgeState.status == JudgeState.Status.UNSUPPORTED) AlertRed else CyanAccent,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tilt: ${latestTiltDeg.toInt()}°",
                                color = TextPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Screen-wide inner edge cyan glowing effect (t = 0 ~ 1.5s)
        if (animatedEdgeAlpha > 0.001f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(CyanAccent.copy(alpha = animatedEdgeAlpha), CyanAccent.copy(alpha = 0f)),
                        center = Offset(w / 2f, h / 2f),
                        radius = maxOf(w, h) * 0.75f
                    )
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun P1PuzzleScreenPreview() {
    ContainmentTheme {
        P1PuzzleScreen(repository = null, onAbort = {}, onPuzzleSuccess = {})
    }
}
