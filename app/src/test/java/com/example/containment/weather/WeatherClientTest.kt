package com.example.containment.weather

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Unit tests for [WeatherClient].
 * Covers TASK-C5-02, AC-C5-02.
 */
class WeatherClientTest {

    private class FakeNetworkStatusChecker(var connected: Boolean = true) : NetworkStatusChecker {
        override fun isConnected(): Boolean = connected
    }

    private class FakeHttpTransport(
        var response: HttpResponse = HttpResponse(200, "{}"),
        var delayMs: Long = 0L,
        var exceptionToThrow: Exception? = null
    ) : HttpTransport {
        var called = false
        var requestedUrl: String? = null

        override suspend fun get(url: String): HttpResponse {
            called = true
            requestedUrl = url
            if (delayMs > 0L) {
                delay(delayMs)
            }
            exceptionToThrow?.let { throw it }
            return response
        }
    }

    private class CancellingFakeHttpTransport : HttpTransport {
        var isCancelledInFinally = false

        override suspend fun get(url: String): HttpResponse {
            try {
                awaitCancellation()
            } finally {
                isCancelledInFinally = true
            }
        }
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: Successful API response returns Success with mapped temperature and timestamp.
     */
    @Test
    fun successResponse_returnsSuccessWithTemperatureAndTimestamp_TASK_C5_02_AC_C5_02() = runBlocking {
        val jsonBody = """
            {
                "latitude": 37.65,
                "longitude": 127.0625,
                "generationtime_ms": 0.024,
                "utc_offset_seconds": 32400,
                "timezone": "Asia/Seoul",
                "timezone_abbreviation": "GMT+9",
                "elevation": 33.0,
                "current_units": {
                    "time": "iso8601",
                    "interval": "seconds",
                    "temperature_2m": "°C"
                },
                "current": {
                    "time": "2026-11-24T10:15",
                    "interval": 900,
                    "temperature_2m": -0.3
                }
            }
        """.trimIndent()

        val networkChecker = FakeNetworkStatusChecker(connected = true)
        val transport = FakeHttpTransport(response = HttpResponse(200, jsonBody))
        val client = WeatherClient(networkChecker, transport)

        val result = client.fetchCurrentTemperature()

        assertTrue(result is WeatherFetchResult.Success)
        val success = result as WeatherFetchResult.Success
        assertEquals(-0.3, success.temperatureC, 0.001)
        assertEquals("2026-11-24T10:15", success.observedAt)
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: URL built with string templates matches exact expected query string.
     */
    @Test
    fun urlBuilding_matchesExactQueryStringLiteral_TASK_C5_02_AC_C5_02() = runBlocking {
        val networkChecker = FakeNetworkStatusChecker(connected = true)
        val transport = FakeHttpTransport(response = HttpResponse(200, """{"current":{"time":"2026-11-24T10:15","temperature_2m":0.0}}"""))
        val client = WeatherClient(networkChecker, transport)

        client.fetchCurrentTemperature(latitude = 37.631549, longitude = 127.076039)

        val expectedUrl = "https://api.open-meteo.com/v1/forecast?latitude=37.631549&longitude=127.076039&current=temperature_2m&timezone=Asia%2FSeoul"
        assertEquals(expectedUrl, transport.requestedUrl)
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: Disconnected network status returns NoNetwork without calling transport.
     */
    @Test
    fun notConnected_returnsNoNetwork_andTransportNotCalled_TASK_C5_02_AC_C5_02() = runBlocking {
        val networkChecker = FakeNetworkStatusChecker(connected = false)
        val transport = FakeHttpTransport()
        val client = WeatherClient(networkChecker, transport)

        val result = client.fetchCurrentTemperature()

        assertEquals(WeatherFetchResult.NoNetwork, result)
        assertFalse(transport.called)
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: HTTP error status codes (400, 500) return HttpError with status code.
     */
    @Test
    fun httpErrors_returnHttpErrorWithStatusCode_TASK_C5_02_AC_C5_02() = runBlocking {
        val networkChecker = FakeNetworkStatusChecker(connected = true)

        // 400 error
        val err400Body = """{"reason":"Latitude must be in range of -90 to 90°. Given: 999.0.","error":true}"""
        val transport400 = FakeHttpTransport(response = HttpResponse(400, err400Body))
        val client400 = WeatherClient(networkChecker, transport400)
        assertEquals(WeatherFetchResult.HttpError(400), client400.fetchCurrentTemperature())

        // 500 error
        val transport500 = FakeHttpTransport(response = HttpResponse(500, "Internal Server Error"))
        val client500 = WeatherClient(networkChecker, transport500)
        assertEquals(WeatherFetchResult.HttpError(500), client500.fetchCurrentTemperature())
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: Malformed JSON, missing fields, or invalid temperature yield ParseError.
     */
    @Test
    fun parseErrors_malformedAndMissingFields_returnParseError_TASK_C5_02_AC_C5_02() = runBlocking {
        val networkChecker = FakeNetworkStatusChecker(connected = true)

        val invalidBodies = listOf(
            "{invalid_json",
            "{}",
            """{"current": {}}""",
            """{"current": {"time": "2026-11-24T10:15"}}""",
            """{"current": {"temperature_2m": -0.3}}""",
            """{"current": {"time": "", "temperature_2m": -0.3}}""",
            """{"current": {"time": "2026-11-24T10:15", "temperature_2m": "invalid"}}"""
        )

        for (body in invalidBodies) {
            val transport = FakeHttpTransport(response = HttpResponse(200, body))
            val client = WeatherClient(networkChecker, transport)
            assertEquals("Expected ParseError for body: $body", WeatherFetchResult.ParseError, client.fetchCurrentTemperature())
        }
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: Timeout via delay and SocketTimeoutException yield Timeout.
     */
    @Test
    fun timeout_delayAndSocketTimeoutException_returnTimeout_TASK_C5_02_AC_C5_02() = runBlocking {
        val networkChecker = FakeNetworkStatusChecker(connected = true)

        // 1. Delay exceeding overallTimeoutMs
        val transportDelay = FakeHttpTransport(delayMs = 200L)
        val clientTimeout = WeatherClient(networkChecker, transportDelay, overallTimeoutMs = 50L)
        assertEquals(WeatherFetchResult.Timeout, clientTimeout.fetchCurrentTemperature())

        // 2. SocketTimeoutException thrown by transport
        val transportSocketTimeout = FakeHttpTransport(exceptionToThrow = SocketTimeoutException("Read timed out"))
        val clientSocketTimeout = WeatherClient(networkChecker, transportSocketTimeout)
        assertEquals(WeatherFetchResult.Timeout, clientSocketTimeout.fetchCurrentTemperature())
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: Plain IOException yields NoNetwork.
     */
    @Test
    fun plainIOException_returnsNoNetwork_TASK_C5_02_AC_C5_02() = runBlocking {
        val networkChecker = FakeNetworkStatusChecker(connected = true)
        val transport = FakeHttpTransport(exceptionToThrow = IOException("Connection reset"))
        val client = WeatherClient(networkChecker, transport)

        assertEquals(WeatherFetchResult.NoNetwork, client.fetchCurrentTemperature())
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: Transport throwing IllegalStateException propagates to caller.
     */
    @Test
    fun unexpectedException_illegalStateExceptionPropagates_TASK_C5_02_AC_C5_02() {
        val networkChecker = FakeNetworkStatusChecker(connected = true)
        val transport = FakeHttpTransport(exceptionToThrow = IllegalStateException("Unexpected state"))
        val client = WeatherClient(networkChecker, transport)

        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                client.fetchCurrentTemperature()
            }
        }
    }

    /**
     * Covers: TASK-C5-02, AC-C5-02
     * Requirement: Caller coroutine cancellation propagates without converting to result.
     */
    @Test
    fun callerCancellation_propagatesCancellationException_TASK_C5_02_AC_C5_02(): Unit = runBlocking {
        val networkChecker = FakeNetworkStatusChecker(connected = true)
        val transport = CancellingFakeHttpTransport()
        val client = WeatherClient(networkChecker, transport, overallTimeoutMs = 10000L)

        var result: WeatherFetchResult? = null
        val job = launch {
            result = client.fetchCurrentTemperature()
        }

        delay(50L)
        job.cancel()
        job.join()

        assertTrue(job.isCancelled)
        assertNull(result)
        assertTrue(transport.isCancelledInFinally)
    }
}
