package com.example.containment.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition

@Composable
fun TutorialLottieView(
    modifier: Modifier = Modifier,
    restoreProgress: Float = 0f, // 0f to 1f
    stabilizeProgress: Float = 0f, // 0f to 1f
    impact: Boolean = false,
    state: Int = 0, // 0: Initial, 1: Restoring, 2: Hold Stable, 3: Success
    isResumed: Boolean = true
) {
    val restoreComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/tutorial_restore.json")).value
    val noiseComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/tutorial_noise_loop.json")).value
    val stabilizeComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/tutorial_stabilize.json")).value
    val successComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/tutorial_success.json")).value
    val warningComp = rememberLottieComposition(LottieCompositionSpec.Asset("lottie/tutorial_warning_loop.json")).value

    val noiseState = animateLottieCompositionAsState(
        composition = noiseComp,
        iterations = LottieConstants.IterateForever,
        isPlaying = isResumed
    )
    val noiseProgress = noiseState.value

    val warningState = animateLottieCompositionAsState(
        composition = warningComp,
        iterations = LottieConstants.IterateForever,
        isPlaying = isResumed && impact
    )
    val warningProgress = warningState.value

    val successState = animateLottieCompositionAsState(
        composition = successComp,
        iterations = 1,
        isPlaying = isResumed && state == 3
    )
    val successProgress = successState.value

    val noiseAlpha = (1f - restoreProgress).coerceIn(0f, 1f)
    val showStabilize = state >= 2

    Box(
        modifier = modifier.size(250.dp, 170.dp),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Restore
        LottieAnimation(
            composition = restoreComp,
            progress = { restoreProgress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxSize()
        )

        // Layer 2: Noise loop
        if (noiseAlpha > 0.001f) {
            LottieAnimation(
                composition = noiseComp,
                progress = { noiseProgress },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(noiseAlpha)
            )
        }

        // Layer 3: Stabilize
        if (showStabilize) {
            LottieAnimation(
                composition = stabilizeComp,
                progress = { stabilizeProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 4: Success
        if (state >= 3) {
            LottieAnimation(
                composition = successComp,
                progress = { successProgress },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 5: Warning
        if (impact) {
            LottieAnimation(
                composition = warningComp,
                progress = { warningProgress },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
