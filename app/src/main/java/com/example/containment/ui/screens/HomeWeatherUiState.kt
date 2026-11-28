package com.example.containment.ui.screens

/**
 * UI state representation for the Home screen weather card.
 */
sealed interface HomeWeatherUiState {
    /** Initial state before weather fetch is triggered. */
    data object Initial : HomeWeatherUiState

    /** Loading state when initially fetching weather data. */
    data object Loading : HomeWeatherUiState

    /**
     * Successful weather fetch state displaying temperature and observation time.
     *
     * @property temperatureC Current temperature in Celsius.
     * @property observedAt ISO timestamp string of the observation time.
     * @property locationName Name of the observation region (e.g. "Seoul").
     * @property isRefreshing True if a refresh operation is currently in progress.
     * @property refreshError Error message if a refresh attempt failed while preserving prior data.
     */
    data class Success(
        val temperatureC: Double,
        val observedAt: String,
        val locationName: String = "Seoul",
        val isRefreshing: Boolean = false,
        val refreshError: String? = null
    ) : HomeWeatherUiState

    /**
     * Error state when initial weather fetch fails.
     *
     * @property message User-facing English error message.
     */
    data class Error(
        val message: String
    ) : HomeWeatherUiState
}
