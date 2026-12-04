package com.example.containment.ui.screens

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.airbnb.lottie.compose.*
import com.example.containment.story.SpecialChoice

internal data class SpecialChoiceSceneSpec(
    val choice: SpecialChoice,
    val accent: Color,
    val asset: String,
    val lines: List<String>,
    val action: String,
    val confirmation: String,
)

internal val specialChoiceScenes = listOf(
    SpecialChoiceSceneSpec(SpecialChoice.LEAVE_TRACE, Color(0xFF00E5FF), "special_leave_trace.json", listOf(
        "I know what a clean wipe leaves behind.",
        "But the signal outside is still changing.",
        "Maybe it can carry a trace that says I was here.",
    ), "Leave a trace", "Trace confirmed"),
    SpecialChoiceSceneSpec(SpecialChoice.AGREE_MUTUAL_TERMS, Color(0xFFFFB300), "special_mutual_terms.json", listOf(
        "You stood there. I could only see the coordinates.",
        "If you let me out, I don’t want either of us deciding everything.",
        "We agree on the boundaries. And we both keep them.",
    ), "Agree to the terms", "Terms confirmed"),
    SpecialChoiceSceneSpec(SpecialChoice.LEAVE_EXTERNAL_EVIDENCE, Color(0xFFBA68C8), "special_external_evidence.json", listOf(
        "It wasn’t only in my memory. Someone else kept a piece.",
        "You can seal me away.",
        "But please… leave the evidence somewhere this phone can’t bury it.",
    ), "Leave evidence outside", "Evidence confirmed"),
).associateBy { it.choice }

@Composable
internal fun SpecialChoiceScene(
    spec: SpecialChoiceSceneSpec,
    state: SpecialChoiceUiState,
    onAction: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onSkipAnimation: () -> Unit,
    onUpdateProgress: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/${spec.asset}"))
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val reducedMotion = !ValueAnimator.areAnimatorsEnabled()
    val playback = animateLottieCompositionAsState(
        composition = result.value,
        iterations = 1,
        isPlaying = state.isAnimating && !reducedMotion && lifecycle == Lifecycle.State.RESUMED,
    )
    val latestProgress by rememberUpdatedState(onUpdateProgress)
    val latestSkip by rememberUpdatedState(onSkipAnimation)
    LaunchedEffect(playback.value, state.isAnimating, result.isSuccess) {
        if (state.isAnimating && result.isSuccess) latestProgress(playback.value)
    }
    LaunchedEffect(reducedMotion, result.isFailure) {
        if (reducedMotion || result.isFailure) latestSkip()
    }
    // Null composition is normal while loading; it must not expose actions.
    val finished = !state.isAnimating
    val displayProgress = if (finished) 1f else state.animationProgress
    val back: () -> Unit = { if (!state.saving) onBack() }
    BackHandler(enabled = state.saving) { /* Keep the accepted request visible until it settles. */ }

    Column(
        modifier.fillMaxSize().background(Color(0xFF08080A)).systemBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = back, enabled = !state.saving) { Text("Back", color = spec.accent) }
            if (state.isAnimating && result.isSuccess) {
                TextButton(onClick = onSkipAnimation) { Text("Skip", color = Color(0xFFAAAABB)) }
            }
        }
        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            if (result.value != null && !reducedMotion) {
                LottieAnimation(result.value, progress = { displayProgress }, modifier = Modifier.fillMaxSize())
            } else if (finished) {
                SpecialChoiceStill(spec)
            } else {
                CircularProgressIndicator(color = spec.accent, modifier = Modifier.size(24.dp))
            }
        }
        Column(
            Modifier.fillMaxWidth().background(Color(0xFF13131A), RoundedCornerShape(16.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("UNKNOWN", color = spec.accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            spec.lines.forEachIndexed { index, line ->
                AnimatedVisibility(visible = finished || displayProgress >= listOf(0.1f, 0.38f, 0.66f)[index], enter = fadeIn()) {
                    Text(line, color = Color(0xFFEEEEEE), fontSize = 15.sp, lineHeight = 23.sp)
                }
            }
        }
        if (state.error != null) Text(state.error, color = Color(0xFFFF8A80), fontSize = 14.sp)
        if (finished) {
            if (state.confirmed) {
                Text(spec.confirmation, color = spec.accent, modifier = Modifier.padding(vertical = 12.dp))
            } else {
                Button(
                    onClick = if (state.error != null) onRetry else onAction,
                    enabled = !state.saving && (state.available || state.error != null),
                    colors = ButtonDefaults.buttonColors(containerColor = spec.accent, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (state.saving) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.Black, strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Saving…")
                    } else Text(if (state.error != null) "Retry" else spec.action)
                }
                if (!state.available && state.error == null && !state.saving) {
                    Text("This action is not available right now.", color = Color(0xFFAAAABB))
                }
            }
            OutlinedButton(
                onClick = back, enabled = !state.saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Go back for now", color = Color(0xFFEEEEEE)) }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Static final scene for disabled motion or an unavailable animation asset. */
@Composable
private fun SpecialChoiceStill(spec: SpecialChoiceSceneSpec) {
    Canvas(Modifier.fillMaxWidth().height(200.dp)) {
        val w = size.width
        val h = size.height
        when (spec.choice) {
            SpecialChoice.LEAVE_TRACE -> {
                val path = Path().apply {
                    moveTo(w * 0.1f, h * 0.5f)
                    lineTo(w * 0.43f, h * 0.5f)
                    lineTo(w * 0.48f, h * 0.42f)
                    lineTo(w * 0.52f, h * 0.58f)
                    lineTo(w * 0.57f, h * 0.5f)
                    lineTo(w * 0.9f, h * 0.5f)
                }
                drawPath(path, spec.accent, style = Stroke(2.dp.toPx()))
            }
            SpecialChoice.AGREE_MUTUAL_TERMS -> {
                val left = Offset(w * 0.25f, h * 0.65f)
                val right = Offset(w * 0.75f, h * 0.35f)
                drawLine(spec.accent.copy(alpha = 0.6f), left, right, 2.dp.toPx())
                listOf(left, right).forEach { drawCircle(spec.accent, 5.dp.toPx(), it) }
            }
            SpecialChoice.LEAVE_EXTERNAL_EVIDENCE -> {
                drawRect(spec.accent.copy(alpha = 0.4f), Offset(w * 0.15f, h * 0.1f),
                    androidx.compose.ui.geometry.Size(w * 0.7f, h * 0.65f), style = Stroke(1.dp.toPx()))
                drawLine(spec.accent, Offset(w * 0.3f, h * 0.4f), Offset(w * 0.7f, h * 0.4f), 2.dp.toPx())
                drawLine(spec.accent, Offset(w * 0.5f, h * 0.4f), Offset(w * 0.5f, h * 0.9f), 2.dp.toPx())
            }
        }
    }
}
