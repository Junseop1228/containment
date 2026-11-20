package com.example.containment.ui.screens.puzzles

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.containment.BuildConfig
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressRepository
import com.example.containment.story.PuzzleId
import com.example.containment.story.SaveStatus
import com.example.containment.ui.components.PuzzleFrame
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

object P2MorseConfig {
    val STAGE_KEYWORDS = listOf("SIGNAL", "RESTORE", "COMPLETE")
    const val EDGE_GLOW_DURATION_MS = 1500L
    const val SUCCESS_DISPLAY_MS = 5000L // 5 seconds read time matching P1
}

@Composable
fun P2PuzzleScreen(
    repository: ProgressRepository?,
    onAbort: () -> Unit,
    onPuzzleSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState == Lifecycle.State.RESUMED
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var currentStage by rememberSaveable { mutableStateOf(0) } // 0, 1, 2
    var inputQuery by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPlayingSignal by rememberSaveable { mutableStateOf(false) }
    var isSignalOn by remember { mutableStateOf(false) }
    var isManualOpen by rememberSaveable { mutableStateOf(false) }
    var successStarted by rememberSaveable { mutableStateOf(false) }
    var hasDeliveredSuccess by remember { mutableStateOf(false) }
    var accumulatedSuccessMs by rememberSaveable { mutableLongStateOf(0L) }

    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    val hasVibrator = vibrator?.hasVibrator() == true

    // Lottie compositions
    val idleComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p2_receiver_idle_loop.json")).value
    val receivingComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p2_receiver_receiving_loop.json")).value
    val restoreComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p2_receiver_restore.json")).value
    val signalOnComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p2_signal_on.json")).value
    val successComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p2_receiver_success.json")).value

    val idleState = animateLottieCompositionAsState(composition = idleComp, iterations = LottieConstants.IterateForever, isPlaying = isResumed && !isPlayingSignal && !successStarted)
    val receivingState = animateLottieCompositionAsState(composition = receivingComp, iterations = LottieConstants.IterateForever, isPlaying = isResumed && isPlayingSignal && !successStarted)
    val successState = animateLottieCompositionAsState(composition = successComp, iterations = 1, isPlaying = isResumed && successStarted)

    // Stop playback on pause or exit
    LaunchedEffect(isResumed) {
        if (!isResumed) {
            isPlayingSignal = false
            isSignalOn = false
        }
    }

    // Success elapsed time tracking (5 seconds read time matching P1)
    LaunchedEffect(isResumed, successStarted) {
        if (isResumed && successStarted) {
            var lastNanos = System.nanoTime()
            while (accumulatedSuccessMs < P2MorseConfig.SUCCESS_DISPLAY_MS) {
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
                repository?.retryLastSave()
            }
            onPuzzleSuccess("rec_01")
        }
    }

    // Morse code dictionary & player helper
    val morseMap = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.",
        'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..",
        'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.", 'Q' to "--.-", 'R' to ".-.",
        'S' to "...", 'T' to "-", 'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-",
        'Y' to "-.--", 'Z' to "--..",
        '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
        '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----."
    )

    fun playMorseSignal(word: String) {
        if (isPlayingSignal || !isResumed || successStarted) return
        scope.launch {
            isPlayingSignal = true
            val chars = word.uppercase().toCharArray()
            for (ch in chars) {
                val code = morseMap[ch]
                if (code != null) {
                    for (symbol in code) {
                        if (!isResumed || !isActive) break
                        isSignalOn = true
                        val duration = if (symbol == '-') 300L else 100L
                        if (hasVibrator && vibrator != null) {
                            try {
                                vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                            } catch (_: Exception) {}
                        }
                        delay(duration.milliseconds)
                        isSignalOn = false
                        delay(100.milliseconds) // gap between symbols
                    }
                    delay(300.milliseconds) // gap between letters
                } else {
                    delay(500.milliseconds) // word space
                }
            }
            isPlayingSignal = false
            isSignalOn = false
        }
    }

    fun submitAnswer() {
        val targetWord = P2MorseConfig.STAGE_KEYWORDS.getOrNull(currentStage) ?: return
        val normalized = inputQuery.trim().uppercase()
        if (normalized == targetWord) {
            errorMessage = null
            inputQuery = ""
            if (currentStage < P2MorseConfig.STAGE_KEYWORDS.size - 1) {
                currentStage++
            } else {
                // Puzzle fully completed!
                successStarted = true
                if (!hasDeliveredSuccess) {
                    hasDeliveredSuccess = true
                    scope.launch {
                        repository?.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE))
                    }
                }
            }
        } else {
            errorMessage = "INCORRECT KEYWORD. TRY AGAIN."
        }
    }

    // Restoration progress for p2_receiver_restore.json (0: 0/90, 1: 30/90, 2: 60/90, 3: 90/90)
    val restoreProgress = when {
        successStarted -> 1.0f
        else -> when (currentStage) {
            0 -> 0.0f
            1 -> 30f / 90f
            2 -> 60f / 90f
            else -> 1.0f
        }
    }
    val animatedRestoreProgress by animateFloatAsState(targetValue = restoreProgress, animationSpec = tween(400), label = "restore")

    // Edge glow effect matching P1
    val edgeGlowProgress = (accumulatedSuccessMs / P2MorseConfig.EDGE_GLOW_DURATION_MS.toFloat()).coerceIn(0f, 1f)
    val edgeGlowAlpha = if (successStarted && accumulatedSuccessMs < P2MorseConfig.EDGE_GLOW_DURATION_MS) {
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
            title = "MORSE DECODER",
            containmentId = "07-114-C",
            statusText = if (successStarted) "SIGNAL STABLE · DECODED" else "STAGE ${currentStage + 1}/3",
            onAbort = onAbort
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Receiver Lottie Container (640x320 bounds)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(PanelBackground, shape = RoundedCornerShape(16.dp))
                        .border(1.dp, BorderDark, shape = RoundedCornerShape(16.dp))
                        .clickable(enabled = BuildConfig.DEBUG && !successStarted) {
                            // Debug tap advance
                            if (currentStage < P2MorseConfig.STAGE_KEYWORDS.size - 1) {
                                currentStage++
                            } else {
                                successStarted = true
                                if (!hasDeliveredSuccess) {
                                    hasDeliveredSuccess = true
                                    scope.launch {
                                        repository?.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE))
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Base receiver (Idle or Receiving loop)
                    if (isPlayingSignal) {
                        LottieAnimation(composition = receivingComp, progress = { receivingState.value }, modifier = Modifier.fillMaxSize())
                    } else {
                        LottieAnimation(composition = idleComp, progress = { idleState.value }, modifier = Modifier.fillMaxSize())
                    }

                    // Restoration overlay
                    LottieAnimation(composition = restoreComp, progress = { animatedRestoreProgress }, modifier = Modifier.fillMaxSize())

                    // Signal ON indicator overlay (shown only while Morse playback is ON)
                    if (isSignalOn) {
                        LottieAnimation(composition = signalOnComp, progress = { 1f }, modifier = Modifier.fillMaxSize())
                    }

                    // Success overlay
                    if (successStarted) {
                        LottieAnimation(composition = successComp, progress = { successState.value }, modifier = Modifier.fillMaxSize())
                    }

                    // Manual / Help button at top right of receiver box
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .background(DarkBackground.copy(alpha = 0.8f), shape = RoundedCornerShape(8.dp))
                            .border(1.dp, CyanAccent, shape = RoundedCornerShape(8.dp))
                            .clickable {
                                keyboardController?.hide()
                                isManualOpen = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(text = "MANUAL", color = CyanAccent, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    if (!hasVibrator) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                                .background(AlertRed.copy(alpha = 0.8f), shape = RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(text = "VIBRATION UNSUPPORTED", color = TextPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                // 2. Play Signal / Replay Button & Stage Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (successStarted) "PHRASE: SIGNAL · RESTORE · COMPLETE" else "DECODE STAGE ${currentStage + 1} OF 3",
                        color = if (successStarted) CyanAccent else TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (!successStarted) {
                        Button(
                            onClick = {
                                val word = P2MorseConfig.STAGE_KEYWORDS.getOrNull(currentStage) ?: ""
                                playMorseSignal(word)
                            },
                            enabled = !isPlayingSignal,
                            colors = ButtonDefaults.buttonColors(containerColor = PanelBackground, contentColor = CyanAccent),
                            border = BorderStroke(1.dp, CyanAccent)
                        ) {
                            Text(text = if (isPlayingSignal) "PLAYING..." else "REPLAY SIGNAL", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }

                // 3. Keyword Input & Confirm (Hidden during success display)
                if (!successStarted) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputQuery,
                            onValueChange = { inputQuery = it },
                            label = { Text("Enter Keyword", color = TextMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                keyboardController?.hide()
                                submitAnswer()
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanAccent,
                                unfocusedBorderColor = BorderDark,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                color = AlertRed,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                submitAnswer()
                            },
                            enabled = inputQuery.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = DarkBackground),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "CONFIRM ANSWER", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CyanAccent.copy(alpha = 0.15f), shape = RoundedCornerShape(12.dp))
                            .border(1.dp, CyanAccent, shape = RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "SIGNAL DECODED SUCCESSFULLY",
                                color = CyanAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Restoring records and transmitting status...",
                                color = TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Screen-wide inner edge cyan glowing effect matching P1 (t = 0 ~ 1.5s)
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

        // Paper Manual Overlay Modal
        AnimatedVisibility(
            visible = isManualOpen,
            modifier = Modifier.fillMaxSize()
        ) {
            BackHandler(enabled = isManualOpen) {
                isManualOpen = false
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .clickable { isManualOpen = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .fillMaxHeight(0.8f)
                        .clickable(enabled = false) {}, // consume clicks
                    color = PanelBackground,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CyanAccent)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MORSE CODE MANUAL",
                                color = CyanAccent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            TextButton(onClick = { isManualOpen = false }) {
                                Text(text = "CLOSE", color = TextMuted, fontFamily = FontFamily.Monospace)
                            }
                        }

                        HorizontalDivider(color = BorderDark)

                        // Scrollable content
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Text(
                                    text = "1. Signals\n• Dot (·): Short pulse (100ms)\n— Dash (—): Long pulse (300ms)\n\n2. Alphabet (A–Z)\nA: ·—   B: —···   C: —·—·   D: —··\nE: ·    F: ..—·   G: ——·    H: ····\nI: ..   J: ·———   K: —·—    L: ·-··\nM: ——   N: —·     O: ———    P: ·——·\nQ: ——·— R: ·-·    S: ···    T: —\nU: ..—  V: ..—·   W: ·——    X: —··—\nY: —·—— Z: ——··\n\n3. Numbers (0–9)\n0: —————   1: ·————   2: ..———   3: ...——\n4: —···—   5: ·····   6: —····   7: ——...\n8: ———··   9: ————·\n\n4. Usage Example\nDecoding short/long signals into letters, combining letters into keywords.",
                                    color = TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp
                                )
                            }
                        }

                        HorizontalDivider(color = BorderDark)

                        Text(
                            text = "Note: Tap anywhere outside or CLOSE to return.",
                            color = TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }
}
