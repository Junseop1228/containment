package com.example.containment.ui.screens.tasks

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.qr.GmsQrScanner
import com.example.containment.qr.QrPayload
import com.example.containment.qr.QrScannerPort

private val ScreenBackground = Color(0xFF08080A)
private val PanelBackground = Color(0xFF13131A)
private val CyanAccent = Color(0xFF00E5FF)
private val TextPrimary = Color(0xFFEEEEEE)
private val TextSecondary = Color(0xFF888899)
private val WarningRed = Color(0xFFFF5252)

@Composable
fun RecordLinkScreen(
    state: RecordLinkUiState,
    ownQr: Bitmap?,
    onScanClicked: (QrScannerPort) -> Unit,
    onRetryRecordClicked: () -> Unit,
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scanner = remember(context) { GmsQrScanner(context) }
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClicked) {
                    Text(
                        text = "◀",
                        color = CyanAccent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "RECORD LINK",
                    color = CyanAccent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Your Code Panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "YOUR CODE",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (ownQr != null) {
                        Box(
                            modifier = Modifier
                                .size(180.dp)
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = ownQr.asImageBitmap(),
                                contentDescription = "Your QR Code",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Show this to another player.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "Your code is unavailable in this session.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Link a Record Panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "LINK A RECORD",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = getGuidanceText(state),
                        color = getGuidanceTextColor(state),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Action Area
            when (state) {
                is RecordLinkUiState.Scanning,
                is RecordLinkUiState.Verifying,
                is RecordLinkUiState.Recording -> {
                    CircularProgressIndicator(color = CyanAccent)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = getGuidanceText(state),
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                is RecordLinkUiState.RecordFailed -> {
                    Button(
                        onClick = onRetryRecordClicked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanAccent,
                            contentColor = ScreenBackground
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("RETRY RECORDING", fontWeight = FontWeight.Bold)
                    }
                }
                is RecordLinkUiState.Linked -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "● LINKED",
                            color = CyanAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { onScanClicked(scanner) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanAccent,
                                contentColor = ScreenBackground
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("SCAN QR", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                is RecordLinkUiState.NotAccepted,
                is RecordLinkUiState.UnavailableInDevelopment -> {
                    // Hide action button
                }
                else -> {
                    Button(
                        onClick = { onScanClicked(scanner) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanAccent,
                            contentColor = ScreenBackground
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("SCAN QR", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

private fun getGuidanceText(state: RecordLinkUiState): String {
    return when (state) {
        RecordLinkUiState.Idle -> "Scan another player's code to link their record."
        RecordLinkUiState.Scanning -> "Opening scanner…"
        RecordLinkUiState.Verifying -> "Verifying record…"
        RecordLinkUiState.Recording -> "Linking record…"
        is RecordLinkUiState.Linked -> if (state.displayName != null) "Linked with ${state.displayName}'s record." else "External record linked."
        RecordLinkUiState.InvalidCode -> "This is not a CONTAINMENT record code."
        RecordLinkUiState.OwnCode -> "That is your own code. Scan another player's code."
        RecordLinkUiState.UnknownAccount -> "No record found for this code."
        RecordLinkUiState.LookupUnavailable -> "Network unavailable. Try again."
        is RecordLinkUiState.LookupFailed -> "Verification failed: ${state.message}"
        RecordLinkUiState.ScannerUnavailable -> "QR scanner is not available on this device."
        is RecordLinkUiState.RecordFailed -> "Failed to save the link: ${state.message}"
        is RecordLinkUiState.NotAccepted -> "Link not accepted: ${state.reason}"
        RecordLinkUiState.UnavailableInDevelopment -> "Record linking is not available in a development session."
    }
}

private fun getGuidanceTextColor(state: RecordLinkUiState) = when (state) {
    is RecordLinkUiState.Linked -> CyanAccent
    RecordLinkUiState.InvalidCode,
    RecordLinkUiState.OwnCode,
    RecordLinkUiState.UnknownAccount,
    RecordLinkUiState.LookupUnavailable,
    is RecordLinkUiState.LookupFailed,
    RecordLinkUiState.ScannerUnavailable,
    is RecordLinkUiState.RecordFailed,
    is RecordLinkUiState.NotAccepted,
    RecordLinkUiState.UnavailableInDevelopment -> WarningRed
    else -> TextSecondary
}

// Instruction 2: Preview sample payload matching QrPayload contract
private val previewSamplePayload = QrPayload.encode("PreviewUser12345")

@Preview
@Composable
private fun RecordLinkScreenIdlePreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.Idle,
        ownQr = null, // QR preview unverified in LayoutLib due to missing ZXing classpath
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenScanningPreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.Scanning,
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenVerifyingPreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.Verifying,
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenRecordingPreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.Recording,
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenLinkedPreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.Linked("Alice"),
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenLookupFailedPreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.LookupFailed("Connection timeout"),
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenRecordFailedPreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.RecordFailed("Database write error"),
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenScannerUnavailablePreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.ScannerUnavailable,
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun RecordLinkScreenDevPreview() {
    RecordLinkScreen(
        state = RecordLinkUiState.UnavailableInDevelopment,
        ownQr = null,
        onScanClicked = {},
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}
