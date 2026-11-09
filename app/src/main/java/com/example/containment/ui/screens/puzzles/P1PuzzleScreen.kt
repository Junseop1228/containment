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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.BuildConfig
import com.example.containment.sensor.rememberSensorState
import com.example.containment.ui.components.PuzzleFrame
import com.example.containment.ui.components.SignalRingsView
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun P1PuzzleScreen(
    onAbort: () -> Unit,
    onPuzzleSuccess: (String) -> Unit
) {
    val sensorState = rememberSensorState()
    var stage by remember { mutableIntStateOf(1) } // 1, 2, 3
    var targetInstruction by remember { mutableStateOf("TILT LEFT (-20°)") }
    var holdCount by remember { mutableIntStateOf(0) }

    // Sensor driven progression logic
    LaunchedEffect(sensorState.tiltDegrees, stage) {
        val currentTilt = sensorState.tiltDegrees

        val isTargetMet = when (stage) {
            1 -> currentTilt < -12f // Tilt Left
            2 -> currentTilt > 12f  // Tilt Right
            else -> abs(currentTilt) < 8f // Center Hold
        }

        targetInstruction = when (stage) {
            1 -> "STAGE 1: TILT LEFT"
            2 -> "STAGE 2: TILT RIGHT"
            else -> "STAGE 3: HOLD CENTER"
        }

        if (isTargetMet) {
            delay(300)
            holdCount++
            if (holdCount >= 3) {
                holdCount = 0
                if (stage < 3) {
                    stage++
                } else {
                    onPuzzleSuccess("CR-9092-B")
                }
            }
        } else {
            holdCount = 0
        }
    }

    PuzzleFrame(
        title = "SENSOR ALIGNMENT",
        containmentId = "07-114-C",
        statusText = "STAGE $stage/3 — TILT: ${sensorState.tiltDegrees.toInt()}°",
        onAbort = onAbort
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (BuildConfig.DEBUG) {
                        Modifier.clickable {
                            // Tap fallback for emulator / debug builds only
                            if (stage < 3) {
                                stage++
                            } else {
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
                progress = { stage / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = CyanAccent,
                trackColor = BorderDark
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Real-time Signal Rings Visualization
            SignalRingsView(
                tiltDegrees = sensorState.tiltDegrees,
                signalPercent = stage * 33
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
                        text = targetInstruction,
                        color = CyanAccent,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Real-time tilt: ${sensorState.tiltDegrees.toInt()}° (Hold target to advance)",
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
