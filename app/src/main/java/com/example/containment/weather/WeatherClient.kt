package com.example.containment.weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Open-Meteo weather client fetching current temperature.
 *
 * @property networkStatusChecker Checks network connectivity.
 * @property httpTransport Executes HTTP GET requests.
 * @property overallTimeoutMs Overall timeout for the fetch operation in milliseconds.
 */
class WeatherClient(
    private val networkStatusChecker: NetworkStatusChecker,
    private val httpTransport: HttpTransport,
    private val overallTimeoutMs: Long = WeatherConfig.OVERALL_TIMEOUT_MS
) {

    /**
     * Fetches current temperature for specified geographic coordinates.
     *
     * @param latitude Target latitude (defaults to [WeatherConfig.DEFAULT_LATITUDE]).
     * @param longitude Target longitude (defaults to [WeatherConfig.DEFAULT_LONGITUDE]).
     * @return [WeatherFetchResult] representing the outcome.
     */
    suspend fun fetchCurrentTemperature(
        latitude: Double = WeatherConfig.DEFAULT_LATITUDE,
        longitude: Double = WeatherConfig.DEFAULT_LONGITUDE
    ): WeatherFetchResult {
        if (!networkStatusChecker.isConnected()) {
            return WeatherFetchResult.NoNetwork
        }

        val url = "${WeatherConfig.BASE_URL}?latitude=$latitude&longitude=$longitude&current=temperature_2m&timezone=Asia%2FSeoul"

        val response = try {
            withTimeout(overallTimeoutMs) {
                httpTransport.get(url)
            }
        } catch (e: TimeoutCancellationException) {
            return WeatherFetchResult.Timeout
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            return WeatherFetchResult.Timeout
        } catch (e: IOException) {
            return WeatherFetchResult.NoNetwork
        }

        if (response.statusCode !in 200..299) {
            return WeatherFetchResult.HttpError(response.statusCode)
        }

        return try {
            val json = JSONObject(response.body)
            if (!json.has("current") || json.isNull("current")) {
                return WeatherFetchResult.ParseError
            }
            val currentObj = json.getJSONObject("current")
            if (!currentObj.has("temperature_2m") || currentObj.isNull("temperature_2m") ||
                !currentObj.has("time") || currentObj.isNull("time")) {
                return WeatherFetchResult.ParseError
            }
            val temp = currentObj.getDouble("temperature_2m")
            val timeStr = currentObj.getString("time")
            if (temp.isNaN() || temp.isInfinite() || timeStr.isEmpty()) {
                return WeatherFetchResult.ParseError
            }
            WeatherFetchResult.Success(temperatureC = temp, observedAt = timeStr)
        } catch (e: JSONException) {
            WeatherFetchResult.ParseError
        }
    }
}
