package com.example.containment.weather

/**
 * Interface checking network connectivity.
 */
interface NetworkStatusChecker {
    fun isConnected(): Boolean
}

/**
 * Response returned from an HTTP GET request.
 *
 * @property statusCode HTTP status code (e.g. 200, 400, 500).
 * @property body Raw response body string.
 */
data class HttpResponse(
    val statusCode: Int,
    val body: String
)

/**
 * Interface executing an HTTP GET request.
 */
interface HttpTransport {
    suspend fun get(url: String): HttpResponse
}
