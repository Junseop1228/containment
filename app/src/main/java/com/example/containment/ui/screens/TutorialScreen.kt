package com.example.containment.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.BuildConfig
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.containment.ui.components.FragmentedCoreView
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun TutorialScreen(
    onTutorialComplete: () -> Unit
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState == Lifecycle.State.RESUMED

    // Fragmented Core states & progress (separated restore vs stabilize)
    var tutorialState by rememberSaveable { mutableIntStateOf(0) } // 0: Initial, 1: Restoring, 2: Hold Stable, 3: Success
    var restoreProgress by rememberSaveable { mutableFloatStateOf(0f) } // 0f to 1f
    var stabilizeProgress by rememberSaveable { mutableFloatStateOf(0f) } // 0f to 1f
    var impactTrigger by rememberSaveable { mutableStateOf(false) }

    // Transient impact flash reset
    LaunchedEffect(impactTrigger) {
        if (impactTrigger) {
            delay(300.milliseconds)
            impactTrigger = false
        }
    }

    // Guide text mapped to current visualization state
    val guideText = when (tutorialState) {
        0 -> "Gently shake the phone to restore damaged data."
        1 -> "Restoring fragmented core... Keep shaking."
        2 -> "Stop and stabilize the device to lock signal."
        else -> "Core restored successfully. Data recovery complete."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header & Fragmented Core Visual Stage
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(text = "RECOVERY DIAGNOSTIC · FRAGMENTED CORE", color = TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Signal Restoration", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Fragmented Core Visualizer with Fixed Core & TV B&W Pixel Noise Layer
            FragmentedCoreView(
                restoreProgress = restoreProgress,
                stabilizeProgress = stabilizeProgress,
                impact = impactTrigger,
                state = tutorialState,
                isResumed = isResumed,
                noiseCellSize = 2
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Combined Progress Indicator
            LinearProgressIndicator(
                progress = { if (tutorialState == 2) stabilizeProgress else restoreProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = CyanAccent,
                trackColor = BorderDark
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Guide State Box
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
                        text = guideText,
                        color = CyanAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "State: 0$tutorialState | Restore: ${(restoreProgress * 100).toInt()}% | Stabilize: ${(stabilizeProgress * 100).toInt()}%",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // DEBUG Simulator Controls (Debug only, compact rows to prevent text tearing)
            if (BuildConfig.DEBUG) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelBackground.copy(alpha = 0.5f), shape = RoundedCornerShape(8.dp))
                        .border(1.dp, BorderDark, shape = RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "[DEBUG] SEPARATED STATE SIMULATOR", color = TextMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Button(
                            onClick = {
                                restoreProgress = (restoreProgress + 0.25f).coerceAtMost(1f)
                                tutorialState = if (restoreProgress >= 1f) 2 else 1
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BorderDark, contentColor = CyanAccent),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("+25% Restore", fontSize = 9.sp)
                        }
                        Button(
                            onClick = {
                                stabilizeProgress = (stabilizeProgress + 0.5f).coerceAtMost(1f)
                            },
                            enabled = restoreProgress >= 1f,
                            colors = ButtonDefaults.buttonColors(containerColor = BorderDark, contentColor = CyanAccent),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("+50% Stabilize", fontSize = 9.sp)
                        }
                        Button(
                            onClick = { impactTrigger = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BorderDark, contentColor = AlertRed),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("Overshake", fontSize = 9.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Button(
                            onClick = { stabilizeProgress = 0f },
                            colors = ButtonDefaults.buttonColors(containerColor = BorderDark, contentColor = AlertRed),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("Reset Stabilize", fontSize = 9.sp)
                        }
                        Button(
                            onClick = { tutorialState = 3 },
                            enabled = restoreProgress >= 1f && stabilizeProgress >= 1f,
                            colors = ButtonDefaults.buttonColors(containerColor = BorderDark, contentColor = CyanAccent),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("Inject Success", fontSize = 9.sp)
                        }
                        Button(
                            onClick = {
                                tutorialState = 0
                                restoreProgress = 0f
                                stabilizeProgress = 0f
                                impactTrigger = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BorderDark, contentColor = TextMuted),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text("Reset All", fontSize = 9.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        if (BuildConfig.DEBUG) {
            Button(
                onClick = {
                    if (tutorialState == 3 && isResumed) {
                        onTutorialComplete()
                    } else {
                        when (tutorialState) {
                            0 -> { restoreProgress = 0.5f; tutorialState = 1 }
                            1 -> { restoreProgress = 1.0f; tutorialState = 2 }
                            2 -> { stabilizeProgress = 1.0f; tutorialState = 3 }
                        }
                    }
                },
                enabled = isResumed,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanAccent,
                    contentColor = DarkBackground
                )
            ) {
                Text(
                    text = if (tutorialState < 3) "Simulate Next State (Debug)" else "Continue to Home",
                    color = DarkBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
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
                Text(
                    text = "Sensor practice is currently unavailable. Progress is blocked until sensor judgment integration.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun TutorialScreenPreview() {
    ContainmentTheme {
        TutorialScreen(onTutorialComplete = {})
    }
}
