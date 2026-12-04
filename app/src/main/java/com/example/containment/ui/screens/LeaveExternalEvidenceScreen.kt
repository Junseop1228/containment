package com.example.containment.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.containment.story.SpecialChoice

@Composable
fun LeaveExternalEvidenceScreen(
    state: SpecialChoiceUiState,
    onLeaveEvidence: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onSkipAnimation: () -> Unit,
    onUpdateProgress: (Float) -> Unit,
    modifier: Modifier = Modifier,
) = SpecialChoiceScene(
    checkNotNull(specialChoiceScenes[SpecialChoice.LEAVE_EXTERNAL_EVIDENCE]), state,
    onLeaveEvidence, onRetry, onBack, onSkipAnimation, onUpdateProgress, modifier,
)

@Preview(name = "Loading", showBackground = true)
@Composable
private fun LeaveExternalEvidenceLoadingPreview() = LeaveExternalEvidenceScreen(SpecialChoiceUiState(), {}, {}, {}, {}, {})

@Preview(name = "Ready", showBackground = true, fontScale = 1.5f, heightDp = 640)
@Composable
private fun LeaveExternalEvidenceReadyPreview() = LeaveExternalEvidenceScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, available = true), {}, {}, {}, {}, {},
)

@Preview(name = "Saving", showBackground = true)
@Composable
private fun LeaveExternalEvidenceSavingPreview() = LeaveExternalEvidenceScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, available = true, saving = true), {}, {}, {}, {}, {},
)

@Preview(name = "Failed", showBackground = true)
@Composable
private fun LeaveExternalEvidenceFailedPreview() = LeaveExternalEvidenceScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, error = "Could not save your choice. Please retry."),
    {}, {}, {}, {}, {},
)

@Preview(name = "Confirmed", showBackground = true)
@Composable
private fun LeaveExternalEvidenceConfirmedPreview() = LeaveExternalEvidenceScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, confirmed = true), {}, {}, {}, {}, {},
)
