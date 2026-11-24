package com.example.containment.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.BuildConfig
import com.example.containment.R
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun TitleSignInScreen(
    status: SignInStatus,
    onSignInRequested: () -> Unit,
    onDevSimulateSignIn: () -> Unit = {},
) {
    val scrollState = rememberScrollState()

    // Intermittent subtle title glitch effect
    val glitchOffsetX = remember { Animatable(0f) }
    val glitchAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(3200.milliseconds)
            // Trigger 100ms subtle glitch shift
            glitchOffsetX.animateTo(2f, animationSpec = tween(30))
            glitchAlpha.animateTo(0.85f, animationSpec = tween(30))
            delay(40.milliseconds)
            glitchOffsetX.animateTo(-2f, animationSpec = tween(30))
            glitchAlpha.animateTo(0.95f, animationSpec = tween(30))
            delay(40.milliseconds)
            glitchOffsetX.animateTo(0f, animationSpec = tween(40))
            glitchAlpha.animateTo(1f, animationSpec = tween(40))
        }
    }

    val isProcessing = status is SignInStatus.Processing

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Title Header Area
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Secondary offset shadow line for glitch feel
                if (glitchOffsetX.value != 0f) {
                    Text(
                        text = stringResource(R.string.title_containment),
                        color = CyanAccent.copy(alpha = 0.4f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        letterSpacing = 4.sp,
                        modifier = Modifier.offset {
                            IntOffset(
                                (glitchOffsetX.value * -1.5f).roundToInt(),
                                0
                            )
                        }
                    )
                }

                // Main Title Text
                Text(
                    text = stringResource(R.string.title_containment),
                    color = TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    letterSpacing = 4.sp,
                    modifier = Modifier
                        .offset { IntOffset(glitchOffsetX.value.roundToInt(), 0) }
                        .alpha(glitchAlpha.value)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.title_subtitle),
                color = TextMuted,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                letterSpacing = 2.sp
            )
        }

        // Central Authentication Action Area
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Status/Error Notice Box
            when (status) {
                is SignInStatus.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                            .border(1.dp, AlertRed.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.sign_in_failed),
                            color = AlertRed,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = status.message,
                            color = TextMuted,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }

                is SignInStatus.Canceled -> {
                    Text(
                        text = stringResource(R.string.sign_in_canceled),
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }

                is SignInStatus.Processing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 20.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = CyanAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.sign_in_processing),
                            color = CyanAccent,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp
                        )
                    }
                }

                SignInStatus.Idle -> {
                    // Clean spacing
                }
            }

            // Google Sign-In Button
            Button(
                onClick = onSignInRequested,
                enabled = !isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanAccent,
                    contentColor = DarkBackground,
                    disabledContainerColor = CyanAccent.copy(alpha = 0.4f),
                    disabledContentColor = DarkBackground.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    // Google G Icon representation
                    Text(
                        text = "G",
                        color = DarkBackground,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (status is SignInStatus.Error) stringResource(R.string.retry)
                        else stringResource(R.string.sign_in_with_google),
                        color = DarkBackground,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Integration Notice
            Text(
                text = stringResource(R.string.google_auth_notice),
                color = TextMuted,
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
            )

            // Debug Bypass Button (Gated to BuildConfig.DEBUG)
            if (BuildConfig.DEBUG) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onDevSimulateSignIn,
                    enabled = !isProcessing,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(36.dp),
                    border = BorderStroke(1.dp, BorderDark)
                ) {
                    Text(
                        text = stringResource(R.string.dev_simulate_sign_in),
                        color = CyanAccent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Preview(showBackground = true)
@Composable
fun TitleSignInScreen_Idle_Preview() {
    ContainmentTheme {
        TitleSignInScreen(
            status = SignInStatus.Idle,
            onSignInRequested = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TitleSignInScreen_Processing_Preview() {
    ContainmentTheme {
        TitleSignInScreen(
            status = SignInStatus.Processing,
            onSignInRequested = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TitleSignInScreen_Error_Preview() {
    ContainmentTheme {
        TitleSignInScreen(
            status = SignInStatus.Error("Network timeout connecting to auth provider."),
            onSignInRequested = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun TitleSignInScreen_Canceled_Preview() {
    ContainmentTheme {
        TitleSignInScreen(
            status = SignInStatus.Canceled,
            onSignInRequested = {}
        )
    }
}
