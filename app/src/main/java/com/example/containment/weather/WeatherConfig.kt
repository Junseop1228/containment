package com.example.containment.weather

/**
 * Configuration constants for the weather client.
 */
object WeatherConfig {
    const val BASE_URL: String = "https://api.open-meteo.com/v1/forecast"
    const val DEFAULT_LATITUDE: Double = 37.631549
    const val DEFAULT_LONGITUDE: Double = 127.076039
    const val CONNECT_TIMEOUT_MS: Int = 5000
    const val READ_TIMEOUT_MS: Int = 5000
    const val OVERALL_TIMEOUT_MS: Long = 12000L
}
