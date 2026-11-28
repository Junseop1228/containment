package com.example.containment.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.weather.WeatherClient
import com.example.containment.weather.WeatherFetchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Retained ViewModel managing weather card UI state and fetching operations.
 *
 * @property weatherClient Open-Meteo weather client for temperature fetching.
 * @property externalScope Optional external scope override for unit testing.
 */
class HomeWeatherViewModel(
    private val weatherClient: WeatherClient,
    private val externalScope: CoroutineScope? = null
) : ViewModel() {

    private val mutableState = MutableStateFlow<HomeWeatherUiState>(HomeWeatherUiState.Initial)
    val state: StateFlow<HomeWeatherUiState> = mutableState.asStateFlow()

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private var activeJob: Job? = null

    /**
     * Triggers weather fetch if currently in [HomeWeatherUiState.Initial].
     * Prevents duplicate fetches on recomposition or configuration change.
     */
    fun fetchWeatherIfNeeded() {
        if (mutableState.value is HomeWeatherUiState.Initial) {
            fetchWeather()
        }
    }

    /**
     * Fetches current weather data.
     * Prevents duplicate concurrent requests while a fetch is in progress.
     */
    fun fetchWeather() {
        if (activeJob?.isActive == true) return

        val currentState = mutableState.value
        val lastSuccess = currentState as? HomeWeatherUiState.Success

        if (lastSuccess != null) {
            mutableState.value = lastSuccess.copy(
                isRefreshing = true,
                refreshError = null
            )
        } else {
            mutableState.value = HomeWeatherUiState.Loading
        }

        activeJob = scope.launch {
            try {
                val result = weatherClient.fetchCurrentTemperature()
                when (result) {
                    is WeatherFetchResult.Success -> {
                        mutableState.value = HomeWeatherUiState.Success(
                            temperatureC = result.temperatureC,
                            observedAt = result.observedAt,
                            locationName = "Seoul",
                            isRefreshing = false,
                            refreshError = null
                        )
                    }
                    else -> {
                        val errorMsg = formatErrorMessage(result)
                        if (lastSuccess != null) {
                            mutableState.value = lastSuccess.copy(
                                isRefreshing = false,
                                refreshError = errorMsg
                            )
                        } else {
                            mutableState.value = HomeWeatherUiState.Error(message = errorMsg)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val errorMsg = "Failed to fetch weather data."
                if (lastSuccess != null) {
                    mutableState.value = lastSuccess.copy(
                        isRefreshing = false,
                        refreshError = errorMsg
                    )
                } else {
                    mutableState.value = HomeWeatherUiState.Error(message = errorMsg)
                }
            }
        }
    }

    private fun formatErrorMessage(result: WeatherFetchResult): String {
        return when (result) {
            is WeatherFetchResult.NoNetwork -> "No network connection."
            is WeatherFetchResult.Timeout -> "Weather request timed out."
            is WeatherFetchResult.HttpError -> "Server error (${result.statusCode})."
            is WeatherFetchResult.ParseError -> "Failed to parse weather data."
            is WeatherFetchResult.Success -> ""
        }
    }
}
