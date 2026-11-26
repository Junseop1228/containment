package com.example.containment.ui.screens

sealed interface FinalChoiceUiStatus {
    data object Idle : FinalChoiceUiStatus
    data object Executing : FinalChoiceUiStatus
    data class Failed(val message: String) : FinalChoiceUiStatus
}
