package com.example.containment.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.containment.story.SpecialChoice

@Composable
fun AgreeMutualTermsScreen(
    state: SpecialChoiceUiState,
    onAgree: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onSkipAnimation: () -> Unit,
    onUpdateProgress: (Float) -> Unit,
    modifier: Modifier = Modifier,
) = SpecialChoiceScene(
    checkNotNull(specialChoiceScenes[SpecialChoice.AGREE_MUTUAL_TERMS]), state,
    onAgree, onRetry, onBack, onSkipAnimation, onUpdateProgress, modifier,
)

@Preview(name = "Loading", showBackground = true)
@Composable
private fun AgreeMutualTermsLoadingPreview() = AgreeMutualTermsScreen(SpecialChoiceUiState(), {}, {}, {}, {}, {})

@Preview(name = "Ready", showBackground = true, fontScale = 1.5f, heightDp = 640)
@Composable
private fun AgreeMutualTermsReadyPreview() = AgreeMutualTermsScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, available = true), {}, {}, {}, {}, {},
)

@Preview(name = "Saving", showBackground = true)
@Composable
private fun AgreeMutualTermsSavingPreview() = AgreeMutualTermsScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, available = true, saving = true), {}, {}, {}, {}, {},
)

@Preview(name = "Failed", showBackground = true)
@Composable
private fun AgreeMutualTermsFailedPreview() = AgreeMutualTermsScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, error = "Could not save your choice. Please retry."),
    {}, {}, {}, {}, {},
)

@Preview(name = "Confirmed", showBackground = true)
@Composable
private fun AgreeMutualTermsConfirmedPreview() = AgreeMutualTermsScreen(
    SpecialChoiceUiState(isAnimating = false, animationProgress = 1f, confirmed = true), {}, {}, {}, {}, {},
)
