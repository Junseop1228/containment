package com.example.containment.ui.screens

import android.util.Log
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.containment.BuildConfig
import com.example.containment.judge.JudgeEvent
import com.example.containment.judge.JudgeState
import com.example.containment.judge.TutorialShakeJudge
import com.example.containment.sensor.SensorSampleEffect
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.SaveStatus
import com.example.containment.ui.components.TutorialLottieView
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TutorialScreen(
    repository: ProgressRepository?,
    onTutorialComplete: () -> Unit
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState == Lifecycle.State.RESUMED
    val scope = rememberCoroutineScope()

    val judge = remember { TutorialShakeJudge() }
    var started by remember { mutableStateOf(judge.isStarted) }
    var judgeState by remember { mutableStateOf(JudgeState()) }
    var completed by rememberSaveable { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveFailedError by remember { mutableStateOf<Throwable?>(null) }
    var debugStep by rememberSaveable { mutableStateOf(0) }

    // Restoration Ready latch to prevent restored core from resetting when moving after accumulation
    var restorationReady by rememberSaveable { mutableStateOf(false) }

    // Real sensor integration via SensorSampleEffect
    SensorSampleEffect { sample ->
        if (!completed && isResumed) {
            val result = judge.onSample(sample)
            judgeState = result.state
            Log.d("TutorialScreen", "Sensor sample: accel=${sample.linearAccel}, status=${judgeState.status}, progress=${judgeState.progress}, stage=${judgeState.currentStage}/${judgeState.totalStages}")

            if (judgeState.currentStage >= judgeState.totalStages || judgeState.status == JudgeState.Status.HOLDING || judgeState.status == JudgeState.Status.SUCCESS) {
                restorationReady = true
            }

            if (result.event is JudgeEvent.TutorialShakeDone && !completed) {
                completed = true
                isSaving = true
                scope.launch {
                    repository?.dispatch(ProgressEvent.TutorialCompleted)
                    isSaving = false
                    val status = repository?.saveStatus?.value
                    Log.d("TutorialScreen", "TutorialCompleted dispatched, saveStatus=$status")
                    if (status is SaveStatus.SaveFailed) {
                        saveFailedError = status.cause
                    } else {
                        onTutorialComplete()
                    }
                }
            }
        }
    }

    val effectiveState = when (judgeState.status) {
        JudgeState.Status.IDLE -> 0
        JudgeState.Status.IN_PROGRESS -> if (restorationReady) 2 else 1
        JudgeState.Status.HOLDING -> 2
        JudgeState.Status.SUCCESS -> 3
        JudgeState.Status.OUT_OF_TARGET -> 1
        JudgeState.Status.ABORTED -> 0
        JudgeState.Status.UNSUPPORTED -> 0
    }

    val effectiveRestore = when {
        restorationReady -> 1.0f
        judgeState.status == JudgeState.Status.HOLDING || judgeState.status == JudgeState.Status.SUCCESS -> 1.0f
        else -> judgeState.progress
    }

    val effectiveStabilize = when (judgeState.status) {
        JudgeState.Status.HOLDING -> judgeState.progress
        JudgeState.Status.SUCCESS -> 1.0f
        else -> 0f
    }

    val effectiveImpact = (judgeState.warning == JudgeState.Warning.OVERSHAKE)

    // Guide text mapped to current visualization & start state
    val guideText = when {
        !started && judgeState.status != JudgeState.Status.UNSUPPORTED -> "Press 'Start Diagnostic' and gently shake the phone to restore damaged data."
        effectiveState == 0 -> "Gently shake the phone to restore damaged data."
        effectiveState == 1 -> "Restoring fragmented core... Keep shaking."
        effectiveState == 2 -> "Stop and stabilize the device to lock signal."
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
        // Header & Lottie Visual Stage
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

            // Tutorial Lottie View (Overlaying 9 assets per README contract)
            val debugModifier = if (BuildConfig.DEBUG && !completed) {
                Modifier.clickable {
                    if (debugStep < 3) {
                        debugStep++
                        when (debugStep) {
                            1 -> {
                                judgeState = judgeState.copy(status = JudgeState.Status.IN_PROGRESS, progress = 0.5f)
                            }
                            2 -> {
                                restorationReady = true
                                judgeState = judgeState.copy(status = JudgeState.Status.HOLDING, progress = 1.0f)
                            }
                            3 -> {
                                completed = true
                                isSaving = true
                                restorationReady = true
                                judgeState = judgeState.copy(status = JudgeState.Status.SUCCESS, progress = 1.0f)
                                scope.launch {
                                    repository?.dispatch(ProgressEvent.TutorialCompleted)
                                    isSaving = false
                                    delay(1000L)
                                    onTutorialComplete()
                                }
                            }
                        }
                    }
                }
            } else {
                Modifier
            }

            Box(
                modifier = debugModifier,
                contentAlignment = Alignment.Center
            ) {
                TutorialLottieView(
                    restoreProgress = effectiveRestore,
                    stabilizeProgress = effectiveStabilize,
                    impact = effectiveImpact,
                    state = effectiveState,
                    isResumed = isResumed
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Combined Progress Indicator
            LinearProgressIndicator(
                progress = { if (effectiveState == 2) effectiveStabilize else effectiveRestore },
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
                        text = if (judgeState.status == JudgeState.Status.UNSUPPORTED) "SENSOR UNSUPPORTED" else guideText,
                        color = if (judgeState.status == JudgeState.Status.UNSUPPORTED) AlertRed else CyanAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Status: ${judgeState.status} | Restore: ${(effectiveRestore * 100).toInt()}% | Stabilize: ${(effectiveStabilize * 100).toInt()}%",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Start Diagnostic Button (shown only when judge is not started, not completed, and sensor is supported)
            if (!started && !completed && judgeState.status != JudgeState.Status.UNSUPPORTED) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        judge.start()
                        started = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = DarkBackground),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start Diagnostic", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Save Failed Alert Banner & Retry Button
            if (saveFailedError != null) {
                Spacer(modifier = Modifier.height(12.dp))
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
                                    onTutorialComplete()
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
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                .border(1.dp, BorderDark, shape = RoundedCornerShape(12.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (judgeState.status == JudgeState.Status.UNSUPPORTED)
                    "Sensor not supported on this device. Cannot proceed."
                else
                    "Perform physical shake & stabilization to complete tutorial.",
                color = TextMuted,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun TutorialScreenPreview() {
    ContainmentTheme {
        TutorialScreen(
            repository = null,
            onTutorialComplete = {}
        )
    }
}
