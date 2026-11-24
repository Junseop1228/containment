package com.example.containment.weather

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Android implementation of [NetworkStatusChecker] using [ConnectivityManager].
 */
class AndroidNetworkStatusChecker(private val context: Context) : NetworkStatusChecker {
    override fun isConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

/**
 * Android implementation of [HttpTransport] using [HttpURLConnection] on [Dispatchers.IO].
 */
class HttpUrlConnectionTransport(
    private val connectTimeoutMs: Int = WeatherConfig.CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = WeatherConfig.READ_TIMEOUT_MS
) : HttpTransport {

    override suspend fun get(url: String): HttpResponse = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.doInput = true

            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            HttpResponse(statusCode = statusCode, body = body)
        } finally {
            connection.disconnect()
        }
    }
}
