package com.example.containment.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.containment.R
import com.example.containment.ui.auth.UserProfileStatus
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.BorderDark
import com.example.containment.ui.theme.ContainmentTheme
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import com.example.containment.ui.theme.PanelBackground
import com.example.containment.ui.theme.TextMuted
import com.example.containment.ui.theme.TextPrimary

@Composable
fun LobbyScreen(
    user: AuthUser?,
    saveCheckStatus: SaveCheckStatus,
    actionStatus: LobbyActionStatus,
    showOverwriteDialog: Boolean,
    showResetRecoveryDialog: Boolean = false,
    onNewGameClicked: () -> Unit,
    onContinueClicked: () -> Unit,
    onSignOutRequested: () -> Unit,
    onRetrySaveCheck: () -> Unit,
    onShowResetRecoveryDialog: (() -> Unit)? = null,
    onDismissOverwriteDialog: () -> Unit,
    onConfirmNewGame: () -> Unit,
    onDismissResetRecoveryDialog: () -> Unit = {},
    onConfirmResetRecovery: () -> Unit = {},
    onRetryAction: () -> Unit = {},
    gameActionsEnabled: Boolean = true,
    userProfileStatus: UserProfileStatus = UserProfileStatus.Idle,
    onRetryUserProfile: () -> Unit = {},
    guestConsentRequired: Boolean = false,
    onImportGuest: () -> Unit = {},
    onOpenEndingCollection: (() -> Unit)? = null,
) {
    val isChecking = saveCheckStatus is SaveCheckStatus.Loading
    val isResetting = actionStatus is LobbyActionStatus.Resetting
    val isRestoring = actionStatus is LobbyActionStatus.Restoring
    val isSigningOut = actionStatus is LobbyActionStatus.SigningOut
    val isBusy = isChecking || isResetting || isRestoring || isSigningOut

    val hasValidSave = saveCheckStatus is SaveCheckStatus.HasSave
    val gameButtonsEnabled = gameActionsEnabled && !isBusy && !guestConsentRequired &&
        saveCheckStatus !is SaveCheckStatus.Error
    val scrollState = rememberScrollState()
    var showImportDialog by rememberSaveable(user?.uid, guestConsentRequired) {
        mutableStateOf(guestConsentRequired)
    }

    if (guestConsentRequired && showImportDialog && !isBusy) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import the guest save?") },
            text = { Text("The guest progress and ending history can be linked to this account only once.") },
            confirmButton = { TextButton(onClick = onImportGuest) { Text("Import") } },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(stringResource(R.string.dialog_cancel)) }
            },
        )
    }

    // Main Lobby Container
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
        Spacer(modifier = Modifier.height(16.dp))

        // Title Header Area
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.title_containment),
                color = TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                letterSpacing = 4.sp
            )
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

        // Account Information Box & Status Area
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Operator Identity Account Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelBackground, shape = RoundedCornerShape(16.dp))
                    .border(1.dp, BorderDark, shape = RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(CyanAccent, shape = CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.lobby_header_account),
                            color = CyanAccent,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                    }

                    TextButton(
                        onClick = onSignOutRequested,
                        enabled = !isBusy
                    ) {
                        Text(
                            text = stringResource(R.string.sign_out),
                            color = TextMuted,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val operatorName = when {
                    !user?.displayName.isNullOrBlank() -> user?.displayName
                    !user?.email.isNullOrBlank() -> user?.email?.substringBefore("@")
                    !user?.uid.isNullOrBlank() -> stringResource(R.string.lobby_unknown_operator, user.uid.take(6))
                    else -> stringResource(R.string.lobby_anonymous_operator)
                }

                Text(
                    text = operatorName ?: stringResource(R.string.lobby_anonymous_operator),
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                if (!user?.email.isNullOrBlank() && user?.displayName != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = user.email,
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp
                    )
                }

                when (userProfileStatus) {
                    UserProfileStatus.Saving -> {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = TextMuted,
                                strokeWidth = 1.5.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Syncing operator profile…",
                                color = TextMuted,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 11.sp
                            )
                        }
                    }
                    UserProfileStatus.Unconfirmed -> {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Profile sync could not be confirmed.",
                                color = AlertRed,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = onRetryUserProfile, enabled = !isBusy) {
                                Text(
                                    text = "Retry",
                                    color = CyanAccent,
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    else -> {}
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // System Status Area
            when {
                isChecking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = CyanAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.lobby_checking_save),
                            color = CyanAccent,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp
                        )
                    }
                }

                isResetting -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = CyanAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.status_resetting),
                            color = CyanAccent,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp
                        )
                    }
                }

                isRestoring -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = CyanAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.status_restoring),
                            color = CyanAccent,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp
                        )
                    }
                }

                isSigningOut -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = CyanAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.status_signing_out),
                            color = CyanAccent,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp
                        )
                    }
                }

                guestConsentRequired -> {
                    TextButton(onClick = { showImportDialog = true }, enabled = !isBusy) {
                        Text("Review guest save import", color = CyanAccent)
                    }
                }

                saveCheckStatus is SaveCheckStatus.Completed -> {
                    Text(
                        text = stringResource(R.string.lobby_completed_run_notice),
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }

                saveCheckStatus is SaveCheckStatus.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                            .border(1.dp, AlertRed.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.lobby_save_check_failed),
                            color = AlertRed,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = saveCheckStatus.message,
                            color = TextMuted,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(onClick = onRetrySaveCheck) {
                                Text(
                                    text = stringResource(R.string.retry),
                                    color = CyanAccent,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            if (gameActionsEnabled && onShowResetRecoveryDialog != null) {
                                TextButton(onClick = onShowResetRecoveryDialog) {
                                    Text(
                                        text = stringResource(R.string.lobby_reset_to_recover),
                                        color = AlertRed,
                                        fontFamily = FontFamily.SansSerif,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                !gameActionsEnabled -> {
                    Text(
                        text = stringResource(R.string.account_save_pending),
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }

            if (actionStatus is LobbyActionStatus.ActionFailed && !isBusy) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelBackground, shape = RoundedCornerShape(12.dp))
                        .border(1.dp, AlertRed.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.action_failed),
                        color = AlertRed,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = actionStatus.message,
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onRetryAction) {
                        Text(
                            text = stringResource(R.string.retry),
                            color = CyanAccent,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Game Actions: Continue (if save exists) & New Game
            if (hasValidSave) {
                // Continue Button (Primary highlighted action when save exists)
                Button(
                    onClick = onContinueClicked,
                    enabled = gameButtonsEnabled,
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
                    Text(
                        text = stringResource(R.string.continue_game),
                        color = DarkBackground,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // New Game Button (Secondary outlined action when save exists)
                OutlinedButton(
                    onClick = onNewGameClicked,
                    enabled = gameButtonsEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderDark)
                ) {
                    Text(
                        text = stringResource(R.string.new_game),
                        color = TextPrimary,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            } else {
                // New Game Button (Primary action when NO save exists)
                Button(
                    onClick = onNewGameClicked,
                    enabled = gameButtonsEnabled,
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
                    Text(
                        text = stringResource(R.string.new_game),
                        color = DarkBackground,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            if (onOpenEndingCollection != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenEndingCollection,
                    enabled = gameButtonsEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderDark)
                ) {
                    Text(
                        text = "ENDING ARCHIVE",
                        color = TextPrimary,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // New Game Overwrite Confirmation Dialog
    if (showOverwriteDialog) {
        AlertDialog(
            onDismissRequest = onDismissOverwriteDialog,
            title = {
                Text(
                    text = stringResource(R.string.dialog_overwrite_title),
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_overwrite_body),
                    color = TextMuted,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmNewGame,
                    enabled = gameButtonsEnabled && (hasValidSave || saveCheckStatus is SaveCheckStatus.Completed),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertRed,
                        contentColor = DarkBackground
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dialog_confirm_new_game),
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissOverwriteDialog) {
                    Text(
                        text = stringResource(R.string.dialog_cancel),
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            },
            containerColor = PanelBackground,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Corrupted Save Reset Recovery Dialog
    if (showResetRecoveryDialog) {
        AlertDialog(
            onDismissRequest = onDismissResetRecoveryDialog,
            title = {
                Text(
                    text = stringResource(R.string.dialog_recovery_title),
                    color = TextPrimary,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_recovery_body),
                    color = TextMuted,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmResetRecovery,
                    enabled = gameActionsEnabled && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlertRed,
                        contentColor = DarkBackground
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dialog_confirm_recovery),
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissResetRecoveryDialog) {
                    Text(
                        text = stringResource(R.string.dialog_cancel),
                        color = TextMuted,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            },
            containerColor = PanelBackground,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_CheckingSave_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.Loading,
            actionStatus = LobbyActionStatus.Idle,
            showOverwriteDialog = false,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_NoSave_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.NoSave,
            actionStatus = LobbyActionStatus.Idle,
            showOverwriteDialog = false,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_HasSave_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.HasSave(hasCompletedTutorial = true),
            actionStatus = LobbyActionStatus.Idle,
            showOverwriteDialog = false,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_CheckFailed_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.Error("Failed to access storage memory."),
            actionStatus = LobbyActionStatus.Idle,
            showOverwriteDialog = false,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_OverwriteDialog_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.HasSave(hasCompletedTutorial = true),
            actionStatus = LobbyActionStatus.Idle,
            showOverwriteDialog = true,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_RecoveryDialog_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.Error("Corrupted preferences file."),
            actionStatus = LobbyActionStatus.Idle,
            showOverwriteDialog = false,
            showResetRecoveryDialog = true,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {},
            onDismissResetRecoveryDialog = {},
            onConfirmResetRecovery = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_Processing_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.HasSave(hasCompletedTutorial = true),
            actionStatus = LobbyActionStatus.Resetting(isOverwriting = true),
            showOverwriteDialog = false,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LobbyScreen_ActionFailed_Preview() {
    ContainmentTheme {
        LobbyScreen(
            user = AuthUser(uid = "op_12345", displayName = "Agent 07"),
            saveCheckStatus = SaveCheckStatus.HasSave(hasCompletedTutorial = true),
            actionStatus = LobbyActionStatus.ActionFailed("Reset disk operation timed out."),
            showOverwriteDialog = false,
            onNewGameClicked = {},
            onContinueClicked = {},
            onSignOutRequested = {},
            onRetrySaveCheck = {},
            onDismissOverwriteDialog = {},
            onConfirmNewGame = {}
        )
    }
}
