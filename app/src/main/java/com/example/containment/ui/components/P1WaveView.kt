package com.example.containment.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition

@Composable
fun P1WaveView(
    modifier: Modifier = Modifier,
    q: Float, // 0f to 1f
    rippleAlphaTarget: Float = 0.30f,
    isResumed: Boolean = true
) {
    val rippleComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p1_ripple_loop.json")).value
    val unstableComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p1_wave_unstable.json")).value
    val settlingComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p1_wave_settling.json")).value
    val stableComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/p1_wave_stable.json")).value

    // If rippleAlphaTarget is 0 (unsupported/aborted), hide immediately without animation lag.
    val animatedRippleAlpha by animateFloatAsState(
        targetValue = rippleAlphaTarget,
        animationSpec = if (rippleAlphaTarget == 0f) tween(0) else tween(300),
        label = "rippleAlpha"
    )

    var elapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isResumed) {
        if (isResumed) {
            var lastNanos = System.nanoTime()
            while (true) {
                withFrameNanos { nanos ->
                    val delta = (nanos - lastNanos) / 1_000_000L
                    lastNanos = nanos
                    if (delta > 0 && delta < 200) {
                        elapsedMs += delta
                    }
                }
            }
        }
    }

    val waveProgress = ((elapsedMs % 4000) / 4000f).coerceIn(0f, 1f)

    val unstableAlpha = if (q <= 0.5f) 1f - 2f * q else 0f
    val settlingAlpha = if (q <= 0.5f) 2f * q else 2f - 2f * q
    val stableAlpha = if (q > 0.5f) 2f * q - 1f else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(480f / 300f),
        contentAlignment = Alignment.Center
    ) {
        LottieAnimation(
            composition = rippleComp,
            progress = { waveProgress },
            modifier = Modifier
                .fillMaxSize()
                .alpha(animatedRippleAlpha.coerceIn(0f, 1f))
        )

        LottieAnimation(
            composition = unstableComp,
            progress = { waveProgress },
            modifier = Modifier
                .fillMaxSize()
                .alpha(unstableAlpha.coerceIn(0f, 1f))
        )

        LottieAnimation(
            composition = settlingComp,
            progress = { waveProgress },
            modifier = Modifier
                .fillMaxSize()
                .alpha(settlingAlpha.coerceIn(0f, 1f))
        )

        LottieAnimation(
            composition = stableComp,
            progress = { waveProgress },
            modifier = Modifier
                .fillMaxSize()
                .alpha(stableAlpha.coerceIn(0f, 1f))
        )
    }
}
