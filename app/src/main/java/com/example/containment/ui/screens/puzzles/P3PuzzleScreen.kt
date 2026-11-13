package com.example.containment.ui.screens.puzzles

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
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
    var activePhotoIndex by rememberSaveable { mutableStateOf(0) }
    var inputQuery by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successStarted by rememberSaveable { mutableStateOf(false) }
    var hasDeliveredSuccess by remember { mutableStateOf(false) }
    var accumulatedSuccessMs by rememberSaveable { mutableLongStateOf(0L) }
    var saveFailedError by remember { mutableStateOf<Throwable?>(null) }

    // Lottie compositions
    val veritasComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p3_darkroom_veritas_exposure.json")).value
    val luxComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p3_darkroom_lux_exposure.json")).value
    val meaComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p3_darkroom_mea_exposure.json")).value

    val currentExposureComp = when (judgeState.currentStage) {
        0 -> veritasComp
        1 -> luxComp
        2 -> meaComp
        else -> meaComp
    }

    val photosCount = P3DarkroomJudge.STAGE_FRAGMENTS.getOrNull(judgeState.currentStage)?.size ?: 3
    val targetProgress = when (photosCount) {
        3 -> when (activePhotoIndex) {
            0 -> 0.165f
            1 -> 0.50f
            2 -> 0.83f
            else -> 0.165f
        }
        else -> (activePhotoIndex.toFloat() + 0.5f) / photosCount.toFloat()
    }

    LaunchedEffect(isResumed) {
        if (isResumed) {
            sampler.start { sample ->
                judge.setActivePhoto(activePhotoIndex)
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
                judge.setActivePhoto(activePhotoIndex)
                val result = judge.tick(nowMs)
                judgeState = result.state
                delay(50.milliseconds)
            }
        }
    }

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
            } else {
                onPuzzleSuccess("CR-9092-B")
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
            if (activePhotoIndex !in judgeState.collectedClues) {
                judge.debugCollectCurrentPhoto(activePhotoIndex)
            } else {
                val keyword = P3DarkroomJudge.STAGE_KEYWORDS.getOrNull(judgeState.currentStage)
                if (keyword != null) {
                    val solved = judge.submitAnswer(keyword)
                    val nowMs = SystemClock.elapsedRealtimeNanos() / 1_000_000L
                    judgeState = judge.tick(nowMs).state
                    if (solved) {
                        inputQuery = ""
                        errorMessage = null
                        activePhotoIndex = 0
                        judge.setActivePhoto(0)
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
                        text = "LIGHT SENSOR UNSUPPORTED ON THIS DEVICE",
                        color = AlertRed,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            // Instruction & Dynamic Photo Tabs matching fragment count
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Adjust ambient light to develop hidden fragments",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val fragments = P3DarkroomJudge.STAGE_FRAGMENTS[judgeState.currentStage.coerceAtMost(2)]
                    for (i in fragments.indices) {
                        val isCollected = i in judgeState.collectedClues
                        val isSelected = activePhotoIndex == i
                        val fragment = fragments[i]

                        Button(
                            onClick = {
                                activePhotoIndex = i
                                judge.setActivePhoto(i)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) CyanAccent else PanelBackground,
                                contentColor = if (isSelected) DarkBackground else TextPrimary
                            ),
                            border = BorderStroke(1.dp, if (isCollected) CyanAccent else BorderDark),
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = "Photo 0${i + 1}${if (isCollected) " [$fragment]" else ""}",
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                color = if (isSelected) DarkBackground else TextPrimary
                            )
                        }
                    }
                }
            }

            // Taller Lottie View Area (320.dp)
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
                    val animProgress = if (activePhotoIndex in judgeState.collectedClues) {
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
            if (!successStarted && activePhotoIndex !in judgeState.collectedClues) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Exposure Hold: ${(judgeState.currentHoldProgress * 100).toInt()}%",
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
                    0 -> "VERITAS"
                    1 -> "LUX"
                    2 -> "MEA"
                    else -> "VERITAS"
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
                                activePhotoIndex = 0
                                judge.setActivePhoto(0)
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
