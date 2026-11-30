package com.example.containment.ui.screens.tasks

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.containment.BuildConfig
import com.example.containment.judge.JudgeConfig

private val ScreenBackground = Color(0xFF08080A)
private val PanelBackground = Color(0xFF13131A)
private val CyanAccent = Color(0xFF00E5FF)
private val TextPrimary = Color(0xFFEEEEEE)
private val TextSecondary = Color(0xFF888899)
private val WarningRed = Color(0xFFFF5252)

@Composable
fun LocationTaskScreen(
    state: LocationTaskUiState,
    onCheckClicked: () -> Unit,
    onPermissionResult: (fineGranted: Boolean, coarseGranted: Boolean, shouldShowRationale: Boolean) -> Unit,
    onSettingsResolutionResult: (ok: Boolean) -> Unit,
    onReturnedFromSettings: (fineGranted: Boolean, coarseGranted: Boolean, locationEnabled: Boolean) -> Unit,
    onRetryRecordClicked: () -> Unit,
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val fineGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

                val coarseGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val locationEnabled = if (locationManager != null) {
                    LocationManagerCompat.isLocationEnabled(locationManager)
                } else {
                    false
                }

                onReturnedFromSettings(fineGranted, coarseGranted, locationEnabled)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val activity = context as? androidx.activity.ComponentActivity
        val shouldShowRationale = activity?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
        } ?: true
        onPermissionResult(fineGranted, coarseGranted, shouldShowRationale)
    }

    val settingsResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onSettingsResolutionResult(result.resultCode == android.app.Activity.RESULT_OK)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    text = "LOCATION TASK",
                    color = CyanAccent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Guidance Panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "FRONTIER HALL LOCATION CHECK",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = getGuidanceText(state),
                        color = if (state is LocationTaskUiState.Outside ||
                            state is LocationTaskUiState.RecordFailed ||
                            state is LocationTaskUiState.NotAccepted ||
                            state is LocationTaskUiState.PermissionPermanentlyDenied
                        ) WarningRed else TextSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )

                    if (BuildConfig.DEBUG && state is LocationTaskUiState.Outside) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "[DEBUG] Distance: %.1fm".format(state.distanceMeters),
                            color = CyanAccent,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    if (BuildConfig.DEBUG && state is LocationTaskUiState.AccuracyTooLow) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "[DEBUG] Accuracy: %.1fm".format(state.accuracyMeters),
                            color = CyanAccent,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Main Action Area
            when (state) {
                is LocationTaskUiState.Checking, is LocationTaskUiState.Recording -> {
                    CircularProgressIndicator(color = CyanAccent)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (state is LocationTaskUiState.Recording) "RECORDING LOCATION CLUE..." else "FETCHING LOCATION...",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                is LocationTaskUiState.PermissionPermanentlyDenied -> {
                    Button(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {}
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ScreenBackground)
                    ) {
                        Text("OPEN APP SETTINGS", fontWeight = FontWeight.Bold)
                    }
                }
                is LocationTaskUiState.LocationDisabled -> {
                    Button(
                        onClick = {
                            val pendingIntent = state.resolution?.pendingIntent
                            if (pendingIntent != null) {
                                try {
                                    val request = androidx.activity.result.IntentSenderRequest.Builder(pendingIntent).build()
                                    settingsResolutionLauncher.launch(request)
                                } catch (_: Exception) {
                                    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {}
                                }
                            } else {
                                val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {}
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ScreenBackground)
                    ) {
                        Text("TURN ON LOCATION", fontWeight = FontWeight.Bold)
                    }
                }
                is LocationTaskUiState.RecordFailed -> {
                    Button(
                        onClick = onRetryRecordClicked,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ScreenBackground)
                    ) {
                        Text("RETRY RECORDING", fontWeight = FontWeight.Bold)
                    }
                }
                is LocationTaskUiState.Completed, is LocationTaskUiState.NotAccepted -> {
                    // Hide Check Location button on Completed and NotAccepted
                }
                else -> {
                    Button(
                        onClick = {
                            val fineGranted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED

                            if (fineGranted) {
                                onCheckClicked()
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = ScreenBackground)
                    ) {
                        Text("CHECK LOCATION", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Open in Maps Button
            OutlinedButton(
                onClick = {
                    val encodedLabel = Uri.encode("Frontier Hall")
                    val mapsUri = Uri.parse(
                        "geo:${JudgeConfig.LOCATION_TARGET_LATITUDE},${JudgeConfig.LOCATION_TARGET_LONGITUDE}?q=${JudgeConfig.LOCATION_TARGET_LATITUDE},${JudgeConfig.LOCATION_TARGET_LONGITUDE}($encodedLabel)"
                    )
                    val mapIntent = Intent(Intent.ACTION_VIEW, mapsUri)
                    try {
                        context.startActivity(mapIntent)
                    } catch (_: ActivityNotFoundException) {}
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("OPEN IN MAPS", color = CyanAccent)
            }
        }
    }
}

private fun getGuidanceText(state: LocationTaskUiState): String {
    return when (state) {
        LocationTaskUiState.Idle -> "Move to Frontier Hall 1F and press 'Check Location' to confirm your location."
        LocationTaskUiState.Checking -> "Acquiring location fix..."
        LocationTaskUiState.Recording -> "Verifying location clue..."
        LocationTaskUiState.Completed -> "Location verified. Frontier Hall location clue unlocked."
        LocationTaskUiState.PermissionDenied -> "Location permission required to verify location clue."
        LocationTaskUiState.ApproximateOnly -> "Precise (Fine) location permission is required. Approximate location is insufficient."
        LocationTaskUiState.PermissionPermanentlyDenied -> "Location permission disabled permanently. Enable location in App Settings."
        is LocationTaskUiState.LocationDisabled -> "Location service is turned off. Please turn on Location in Settings."
        LocationTaskUiState.PlayServicesUnavailable -> "Google Play Services unavailable on this device."
        LocationTaskUiState.Timeout -> "Location request timed out. Please try again in an open area."
        LocationTaskUiState.Unavailable -> "Unable to acquire current location fix."
        LocationTaskUiState.MockLocationRejected -> "Mock location detected. Please use genuine GPS location."
        is LocationTaskUiState.AccuracyTooLow -> "Location accuracy is too low. Move outdoors or near a window."
        is LocationTaskUiState.Outside -> "You are about ${kotlin.math.round(state.distanceMeters).toInt()} m from Frontier Hall. Move closer and check again."
        LocationTaskUiState.InvalidInput -> "Invalid location reading received."
        is LocationTaskUiState.RecordFailed -> "Failed to save location clue: ${state.message}"
        is LocationTaskUiState.NotAccepted -> "Location clue rejected: ${state.reason}"
    }
}

@Preview
@Composable
private fun LocationTaskScreenIdlePreview() {
    LocationTaskScreen(
        state = LocationTaskUiState.Idle,
        onCheckClicked = {},
        onPermissionResult = { _, _, _ -> },
        onSettingsResolutionResult = {},
        onReturnedFromSettings = { _, _, _ -> },
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun LocationTaskScreenCheckingPreview() {
    LocationTaskScreen(
        state = LocationTaskUiState.Checking,
        onCheckClicked = {},
        onPermissionResult = { _, _, _ -> },
        onSettingsResolutionResult = {},
        onReturnedFromSettings = { _, _, _ -> },
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun LocationTaskScreenOutsidePreview() {
    LocationTaskScreen(
        state = LocationTaskUiState.Outside(120.5),
        onCheckClicked = {},
        onPermissionResult = { _, _, _ -> },
        onSettingsResolutionResult = {},
        onReturnedFromSettings = { _, _, _ -> },
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun LocationTaskScreenPermissionDeniedPreview() {
    LocationTaskScreen(
        state = LocationTaskUiState.PermissionPermanentlyDenied,
        onCheckClicked = {},
        onPermissionResult = { _, _, _ -> },
        onSettingsResolutionResult = {},
        onReturnedFromSettings = { _, _, _ -> },
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}

@Preview
@Composable
private fun LocationTaskScreenCompletedPreview() {
    LocationTaskScreen(
        state = LocationTaskUiState.Completed,
        onCheckClicked = {},
        onPermissionResult = { _, _, _ -> },
        onSettingsResolutionResult = {},
        onReturnedFromSettings = { _, _, _ -> },
        onRetryRecordClicked = {},
        onBackClicked = {}
    )
}
