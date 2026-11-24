package com.example.containment.weather

/**
 * Outcome of fetching current weather data.
 */
sealed interface WeatherFetchResult {
    data class Success(val temperatureC: Double, val observedAt: String) : WeatherFetchResult
    data object NoNetwork : WeatherFetchResult
    data class HttpError(val statusCode: Int) : WeatherFetchResult
    data object ParseError : WeatherFetchResult
    data object Timeout : WeatherFetchResult
}
