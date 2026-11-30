package com.example.containment.ui.screens

import com.example.containment.story.FinalChoice

sealed interface FinalChoiceUiStatus {
    data object Idle : FinalChoiceUiStatus
    data object Executing : FinalChoiceUiStatus
    data class Selected(val choice: FinalChoice) : FinalChoiceUiStatus
    data object Completed : FinalChoiceUiStatus
    data class Failed(val message: String) : FinalChoiceUiStatus
}
