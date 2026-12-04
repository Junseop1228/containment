package com.example.containment.ui.screens.puzzles

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.judge.JudgeConfig
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition

/**
 * Shows the existing verified phrase after P4 voice fragment restoration.
 * Designed to feel like the final, stabilized voice log after noise resolution.
 */
@Composable
fun P4ResultScreen(onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            // Top Status Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "P4 / VOICE RESTORATION",
                    color = CyanAccent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "[RESTORED]",
                    color = CyanAccent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Stabilized Waveform Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(12.dp))
                    .padding(vertical = 24.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                RestoredVoiceLottie()
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Record Card containing the recovered phrase
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(16.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "Recovered phrase",
                    color = TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = JudgeConfig.P4_ANSWER_PHRASE,
                    color = TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 26.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Return Home Button
        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CyanAccent,
                contentColor = DarkBackground
            )
        ) {
            Text(
                text = "RETURN HOME",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

/** Decorative playback only; completion and navigation never depend on animation progress. */
@Composable
private fun RestoredVoiceLottie() {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val reducedMotion = !ValueAnimator.areAnimatorsEnabled()
    val inspection = LocalInspectionMode.current
    val composition = rememberLottieComposition(
        LottieCompositionSpec.Asset("lottie/p4_voice_restored.json")
    )
    val playback = animateLottieCompositionAsState(
        composition = composition.value,
        iterations = 1,
        isPlaying = lifecycleState == Lifecycle.State.RESUMED && !reducedMotion && !inspection,
        restartOnPlay = false,
    )
    Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
        if (composition.value != null) {
            LottieAnimation(
                composition = composition.value,
                progress = { if (reducedMotion || inspection) 1f else playback.value },
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = "[ SIGNAL RESTORED ]",
                color = CyanAccent,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
            )
        }
    }
}

@Preview(name = "Standard Screen", showBackground = true)
@Composable
private fun P4ResultPreview() {
    ContainmentTheme {
        P4ResultScreen {}
    }
}

@Preview(name = "Small Screen", widthDp = 320, heightDp = 480, showBackground = true)
@Composable
private fun P4ResultSmallScreenPreview() {
    ContainmentTheme {
        P4ResultScreen {}
    }
}

@Preview(name = "Large Font", fontScale = 1.5f, showBackground = true)
@Composable
private fun P4ResultLargeFontPreview() {
    ContainmentTheme {
        P4ResultScreen {}
    }
}
