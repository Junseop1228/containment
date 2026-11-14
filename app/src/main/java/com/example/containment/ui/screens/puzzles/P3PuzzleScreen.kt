package com.example.containment.ui.screens.puzzles

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.containment.BuildConfig
import com.example.containment.judge.P3DarkroomJudge
import com.example.containment.judge.P3JudgeEvent
import com.example.containment.judge.P3JudgeState
import com.example.containment.judge.SensorSample
import com.example.containment.sensor.LightSensorSampler
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.PuzzleId
import com.example.containment.story.SaveStatus
import com.example.containment.ui.components.PuzzleFrame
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
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun P3PuzzleScreen(
    repository: ProgressRepository?,
    onAbort: () -> Unit,
    onPuzzleSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState == Lifecycle.State.RESUMED
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    val sampler = remember { LightSensorSampler(context) }
    val judge = remember { P3DarkroomJudge() }

    var judgeState by remember { mutableStateOf(P3JudgeState()) }
    var inputQuery by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successStarted by rememberSaveable { mutableStateOf(false) }
    var hasDeliveredSuccess by remember { mutableStateOf(false) }
    var accumulatedSuccessMs by rememberSaveable { mutableLongStateOf(0L) }
    var saveFailedError by remember { mutableStateOf<Throwable?>(null) }

    // Lottie compositions for REMEMBER, OUR, DAYS
    val rememberComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p3_darkroom_remember_exposure.json")).value
    val ourComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p3_darkroom_our_exposure.json")).value
    val daysComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p3_darkroom_days_exposure.json")).value

    val currentExposureComp = when (judgeState.currentStage) {
        0 -> rememberComp
        1 -> ourComp
        2 -> daysComp
        else -> daysComp
    }

    val photosCount = P3DarkroomJudge.STAGE_FRAGMENTS.getOrNull(judgeState.currentStage)?.size ?: 3
    val targetProgress = when (photosCount) {
        4 -> when (judgeState.activePhotoIndex) {
            0 -> 0.125f
            1 -> 0.375f
            2 -> 0.625f
            else -> 0.875f
        }
        2 -> when (judgeState.activePhotoIndex) {
            0 -> 0.25f
            else -> 0.75f
        }
        else -> when (judgeState.activePhotoIndex) {
            0 -> 0.165f
            1 -> 0.50f
            2 -> 0.83f
            else -> 0.165f
        }
    }

    LaunchedEffect(isResumed) {
        if (isResumed) {
            sampler.start { sample ->
                val result = judge.onSample(sample)
                judgeState = result.state
                if (result.event is P3JudgeEvent.ClueCollected) {
                    errorMessage = null
                }
            }
        } else {
            sampler.stop()
        }
    }

    LaunchedEffect(isResumed) {
        if (isResumed) {
            while (true) {
                val nowMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L
                val result = judge.tick(nowMs)
                judgeState = result.state
                delay(50.milliseconds)
            }
        }
    }

    // Success timer & persistent save verification
    LaunchedEffect(isResumed, successStarted) {
        if (isResumed && successStarted) {
            var lastNanos = System.nanoTime()
            while (accumulatedSuccessMs < 5000L) {
                withFrameNanos { nanos ->
                    val delta = (nanos - lastNanos) / 1_000_000L
                    lastNanos = nanos
                    if (delta > 0 && delta < 200) {
                        accumulatedSuccessMs += delta
                    }
                }
                delay(16.milliseconds)
            }

            val saveStatus = repository?.saveStatus?.value
            if (saveStatus is SaveStatus.SaveFailed) {
                saveFailedError = saveStatus.cause
            } else if (saveStatus is SaveStatus.Saved) {
                onPuzzleSuccess("CR-9093-C")
            } else {
                while (repository?.saveStatus?.value !is SaveStatus.Saved) {
                    val currentStatus = repository?.saveStatus?.value
                    if (currentStatus is SaveStatus.SaveFailed) {
                        saveFailedError = currentStatus.cause
                        break
                    }
                    delay(100.milliseconds)
                }
                if (repository?.saveStatus?.value is SaveStatus.Saved) {
                    onPuzzleSuccess("CR-9093-C")
                }
            }
        }
    }

    BackHandler {
        sampler.stop()
        onAbort()
    }

    val statusText = "STAGE ${judgeState.currentStage + 1}/3"

    val debugModifier = if (BuildConfig.DEBUG && !successStarted) {
        Modifier.clickable {
            val fragments = P3DarkroomJudge.STAGE_FRAGMENTS[judgeState.currentStage.coerceAtMost(2)]
            if (judgeState.activePhotoIndex !in judgeState.collectedClues) {
                judge.debugCollectCurrentPhoto(judgeState.activePhotoIndex)
            } else {
                // If current photo collected, try advancing or collecting next uncollected photo
                val nextUncollected = fragments.indices.firstOrNull { it !in judgeState.collectedClues }
                if (nextUncollected != null) {
                    judge.debugCollectCurrentPhoto(nextUncollected)
                } else {
                    val keyword = P3DarkroomJudge.STAGE_KEYWORDS.getOrNull(judgeState.currentStage)
                    if (keyword != null) {
                        val solved = judge.submitAnswer(keyword)
                        val nowMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L
                        judgeState = judge.tick(nowMs).state
                        if (solved) {
                            inputQuery = ""
                            errorMessage = null
                            judgeState = judge.tick(nowMs).state
                            if (judgeState.isPuzzleSolved && !hasDeliveredSuccess) {
                                hasDeliveredSuccess = true
                                successStarted = true
                                scope.launch {
                                    repository?.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))
                                }
                            }
                        }
                    }
                }
            }
            val nowMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L
            judgeState = judge.tick(nowMs).state
            if (judgeState.isPuzzleSolved && !hasDeliveredSuccess) {
                hasDeliveredSuccess = true
                successStarted = true
                scope.launch {
                    repository?.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))
                }
            }
        }
    } else {
        Modifier
    }

    PuzzleFrame(
        title = "P3 - DARKROOM EVIDENCE",
        containmentId = "07-114-C",
        statusText = statusText,
        onAbort = {
            sampler.stop()
            onAbort()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .then(debugModifier)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (judgeState.validity == SensorSample.Validity.UNSUPPORTED) {
                Surface(
                    color = AlertRed.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AlertRed)
                ) {
                    Text(
                        text = "LIGHT SENSOR WAITING OR UNSUPPORTED",
                        color = AlertRed,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (saveFailedError != null) {
                Surface(
                    color = AlertRed.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AlertRed)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "SAVE FAILED: ${saveFailedError?.localizedMessage}",
                            color = AlertRed,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    val success = repository?.retryLastSave() == true
                                    if (success) {
                                        saveFailedError = null
                                        onPuzzleSuccess("CR-9093-C")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanAccent,
                                contentColor = DarkBackground
                            )
                        ) {
                            Text("Retry Save & Continue", fontWeight = FontWeight.Bold, color = DarkBackground)
                        }
                    }
                }
            }

            // Ambient Light Instruction & Automatic Exposure Zone Indicator (No manual photo buttons)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Adjust ambient light to develop hidden memories",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                val currentFrag = P3DarkroomJudge.STAGE_FRAGMENTS[judgeState.currentStage.coerceAtMost(2)].getOrNull(judgeState.activePhotoIndex) ?: ""
                val isCollected = judgeState.activePhotoIndex in judgeState.collectedClues
                Text(
                    text = "Active Exposure Zone: Photo 0${judgeState.activePhotoIndex + 1} (${if (isCollected) "Collected: $currentFrag" else "Developing..."})",
                    color = CyanAccent,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Taller Lottie View Area (320.dp) - Driven automatically by ambient light lux
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(PanelBackground, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderDark, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (successStarted) {
                    val successCompState = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p3_darkroom_success.json")).value
                    val successPlayState = animateLottieCompositionAsState(composition = successCompState, iterations = 1, isPlaying = true)
                    LottieAnimation(composition = successCompState, progress = { successPlayState.progress })
                } else {
                    val luxFactor = (judgeState.smoothedLux / 600f).coerceIn(0f, 1f)
                    val animProgress = if (judgeState.activePhotoIndex in judgeState.collectedClues) {
                        targetProgress
                    } else {
                        (0.05f + luxFactor * 0.3f + judgeState.currentHoldProgress * (targetProgress - 0.05f)).coerceIn(0.0f, 1.0f)
                    }
                    LottieAnimation(
                        composition = currentExposureComp,
                        progress = { animProgress }
                    )
                }
            }

            // Hold progress indicator for current photo
            if (!successStarted && judgeState.activePhotoIndex !in judgeState.collectedClues) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Exposure Hold: ${(judgeState.currentHoldProgress * 100).toInt()}% (Lux: ${judgeState.smoothedLux.toInt()})",
                        color = CyanAccent,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { judgeState.currentHoldProgress },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = CyanAccent,
                        trackColor = BorderDark
                    )
                }
            }

            // Unified Continuous Word Decryption View under a single continuous underline
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "STAGE FRAGMENT DECRYPTION",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(14.dp))

                val fullWord = when (judgeState.currentStage) {
                    0 -> "REMEMBER"
                    1 -> "OUR"
                    2 -> "DAYS"
                    else -> "REMEMBER"
                }

                fun getPhotoIndexForChar(stage: Int, charIndex: Int): Int {
                    val frags = P3DarkroomJudge.STAGE_FRAGMENTS.getOrNull(stage) ?: return 0
                    var cumulative = 0
                    for ((i, frag) in frags.withIndex()) {
                        cumulative += frag.length
                        if (charIndex < cumulative) return i
                    }
                    return frags.size - 1
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        fullWord.forEachIndexed { charIndex, ch ->
                            val photoIdx = getPhotoIndexForChar(judgeState.currentStage, charIndex)
                            val collected = photoIdx in judgeState.collectedClues
                            Text(
                                text = if (collected) ch.toString() else " ",
                                color = if (collected) CyanAccent else TextMuted,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(2.dp)
                            .background(CyanAccent)
                    )
                }
            }

            // Answer Input & Submit Section
            if (judgeState.isStageCompleted && !successStarted) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OutlinedTextField(
                        value = inputQuery,
                        onValueChange = { inputQuery = it },
                        label = { Text("Enter Stage Keyword") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            keyboardController?.hide()
                        }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanAccent,
                            unfocusedBorderColor = BorderDark,
                            focusedLabelColor = CyanAccent,
                            unfocusedLabelColor = TextMuted,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = errorMessage!!, color = AlertRed, fontSize = 11.sp)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            val solved = judge.submitAnswer(inputQuery)
                            val nowMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L

                            if (solved) {
                                inputQuery = ""
                                errorMessage = null
                                judgeState = judge.tick(nowMs).state

                                if (judgeState.isPuzzleSolved && !hasDeliveredSuccess) {
                                    hasDeliveredSuccess = true
                                    successStarted = true
                                    scope.launch {
                                        repository?.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))
                                    }
                                }
                            } else {
                                errorMessage = "Incorrect keyword. Collected clues retained."
                                judgeState = judge.tick(nowMs).state
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanAccent,
                            contentColor = DarkBackground
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Submit Keyword", fontWeight = FontWeight.Bold, color = DarkBackground)
                    }
                }
            } else if (!successStarted) {
                Text(
                    text = "Collect all photo clues to unlock keyword submission",
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
fun P3PuzzleScreenPreview() {
    ContainmentTheme {
        P3PuzzleScreen(repository = null, onAbort = {}, onPuzzleSuccess = {})
    }
}
