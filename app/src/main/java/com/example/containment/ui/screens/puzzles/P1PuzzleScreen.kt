package com.example.containment.ui.screens.puzzles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.BuildConfig
import com.example.containment.judge.JudgeConfig
import com.example.containment.judge.JudgeEvent
import com.example.containment.judge.JudgeState
import com.example.containment.judge.P1TiltJudge
import com.example.containment.judge.SensorSample
import com.example.containment.sensor.SensorSampleEffect
import com.example.containment.ui.components.PuzzleFrame
import com.example.containment.ui.components.SignalRingsView
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun P1PuzzleScreen(
    onAbort: () -> Unit,
    onPuzzleSuccess: (String) -> Unit
) {
    val defaultTotalStages = JudgeConfig.P1_STAGE_TARGET_ANGLES_DEG.size
    val judge = remember { P1TiltJudge() }
    var judgeState by remember { mutableStateOf(JudgeState(totalStages = defaultTotalStages)) }
    var latestTiltDeg by remember { mutableFloatStateOf(0.0f) }
    var hasDeliveredSuccess by remember { mutableStateOf(false) }

    SensorSampleEffect { sample ->
        if (sample.validity == SensorSample.Validity.OK || sample.validity == SensorSample.Validity.RESTARTED) {
            latestTiltDeg = sample.tiltDeg
        }
        val result = judge.onSample(sample)
        judgeState = result.state
        if (result.event is JudgeEvent.PuzzleSolved && !hasDeliveredSuccess) {
            hasDeliveredSuccess = true
            onPuzzleSuccess("CR-9092-B")
        }
    }

    val totalStages = judgeState.totalStages
    val overallProgress = if (judgeState.status == JudgeState.Status.SUCCESS) {
        1.0f
    } else {
        ((judgeState.currentStage - 1) + judgeState.progress) / totalStages.toFloat()
    }.coerceIn(0.0f, 1.0f)

    val instructionText = when (judgeState.status) {
        JudgeState.Status.UNSUPPORTED -> "SENSOR UNSUPPORTED"
        JudgeState.Status.SUCCESS -> "SIGNAL ALIGNED"
        JudgeState.Status.HOLDING -> "HOLDING TARGET..."
        else -> when (judgeState.hint) {
            JudgeState.Hint.LEFT -> "STAGE ${judgeState.currentStage}: TILT LEFT ←"
            JudgeState.Hint.RIGHT -> "STAGE ${judgeState.currentStage}: TILT RIGHT →"
            JudgeState.Hint.NONE -> "STAGE ${judgeState.currentStage}: ALIGN SIGNAL"
        }
    }

    val statusDetailText = if (judgeState.status == JudgeState.Status.UNSUPPORTED) {
        "Required sensor is not available on this device"
    } else {
        "Real-time tilt: ${latestTiltDeg.toInt()}° (Hold target to advance)"
    }

    PuzzleFrame(
        title = "SENSOR ALIGNMENT",
        containmentId = "07-114-C",
        statusText = "STAGE ${judgeState.currentStage}/$totalStages — TILT: ${latestTiltDeg.toInt()}°",
        onAbort = onAbort
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (BuildConfig.DEBUG) {
                        Modifier.clickable {
                            // Tap fallback for emulator / debug builds only
                            if (!hasDeliveredSuccess) {
                                hasDeliveredSuccess = true
                                onPuzzleSuccess("CR-9092-B")
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Stage Progress Bar
            LinearProgressIndicator(
                progress = { overallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = CyanAccent,
                trackColor = BorderDark
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Real-time Signal Rings Visualization
            SignalRingsView(
                tiltDegrees = latestTiltDeg,
                signalPercent = (overallProgress * 100).toInt()
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Sensor Feedback Card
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
                        text = instructionText,
                        color = CyanAccent,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = statusDetailText,
                        color = TextPrimary,
                        fontSize = 11.sp
                    )
                }
            }

            if (BuildConfig.DEBUG) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "TAP SCREEN IF ON EMULATOR TO SIMULATE ADVANCE (DEBUG ONLY)",
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun P1PuzzleScreenPreview() {
    ContainmentTheme {
        P1PuzzleScreen(onAbort = {}, onPuzzleSuccess = {})
    }
}
