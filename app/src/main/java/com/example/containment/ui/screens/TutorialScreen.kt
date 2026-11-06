package com.example.containment.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.containment.sensor.rememberSensorState
import com.example.containment.ui.components.SignalRingsView
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlin.math.abs

@Composable
fun TutorialScreen(
    onTutorialComplete: () -> Unit
) {
    val sensorState = rememberSensorState()
    var alignmentProgress by remember { mutableFloatStateOf(0.2f) }
    var statusText by remember { mutableStateOf("HOLD PHONE UPRIGHT TO ALIGN") }

    // Automatic alignment progress driven by real tilt or shake
    LaunchedEffect(sensorState.tiltDegrees, sensorState.shakeMagnitude) {
        val tiltOffset = abs(sensorState.tiltDegrees)
        val isAligned = tiltOffset < 15f
        val isShaking = sensorState.shakeMagnitude > 10f

        if (isAligned || isShaking) {
            statusText = if (isShaking) "SHAKE DETECTED • ALIGNING..." else "CORE ALIGNED • STABILIZING..."
            alignmentProgress = (alignmentProgress + 0.1f).coerceAtMost(1.0f)
            if (alignmentProgress >= 1.0f) {
                onTutorialComplete()
            }
        } else {
            statusText = "TILT PHONE TO CENTER (ANGLE: ${sensorState.tiltDegrees.toInt()}°)"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp)
            .clickable {
                // Touch fallback for emulator testing
                alignmentProgress = 1.0f
                onTutorialComplete()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Status Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "03:17", color = TextPrimary, fontSize = 12.sp)
            Text(text = "NO SIM   82%", color = TextMuted, fontSize = 12.sp)
        }

        // Header & Target Illustration
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(text = "RECOVERY DIAGNOSTIC", color = TextMuted, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Sensor Diagnostic Practice", color = TextPrimary, fontSize = 20.sp)
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Real-time Signal Rings Visualization
            SignalRingsView(
                tiltDegrees = sensorState.tiltDegrees,
                signalPercent = (alignmentProgress * 100).toInt()
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Alignment Progress Bar
            LinearProgressIndicator(
                progress = { alignmentProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = CyanAccent,
                trackColor = BorderDark
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Real-time Sensor Feedback Status Panel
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
                        text = statusText,
                        color = CyanAccent,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tilt or lightly shake the phone to align the core.",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Text(text = "REAL SENSOR ACTIVE • TAP SCREEN IF ON EMULATOR", color = TextMuted, fontSize = 10.sp)
    }
}

@Preview(showBackground = true)
@Composable
fun TutorialScreenPreview() {
    ContainmentTheme {
        TutorialScreen(onTutorialComplete = {})
    }
}
