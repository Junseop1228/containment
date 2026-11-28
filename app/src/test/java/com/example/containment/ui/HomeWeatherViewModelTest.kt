package com.example.containment.ui

import com.example.containment.ui.screens.HomeWeatherUiState
import com.example.containment.ui.screens.HomeWeatherViewModel
import com.example.containment.weather.HttpResponse
import com.example.containment.weather.HttpTransport
import com.example.containment.weather.NetworkStatusChecker
import com.example.containment.weather.WeatherClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HomeWeatherViewModelTest {

    private lateinit var fakeNetworkChecker: FakeNetworkStatusChecker
    private lateinit var fakeHttpTransport: FakeHttpTransport
    private lateinit var weatherClient: WeatherClient
    private lateinit var testScope: CoroutineScope
    private lateinit var viewModel: HomeWeatherViewModel

    @Before
    fun setUp() {
        fakeNetworkChecker = FakeNetworkStatusChecker(connected = true)
        fakeHttpTransport = FakeHttpTransport()
        weatherClient = WeatherClient(
            networkStatusChecker = fakeNetworkChecker,
            httpTransport = fakeHttpTransport
        )
        testScope = CoroutineScope(Dispatchers.Unconfined)
        viewModel = HomeWeatherViewModel(
            weatherClient = weatherClient,
            externalScope = testScope
        )
    }

    @Test
    fun testInitialState_IsInitial() {
        assertEquals(HomeWeatherUiState.Initial, viewModel.state.value)
    }

    @Test
    fun testFetchWeather_Success_UpdatesStateToSuccess() {
        viewModel.fetchWeather()

        val state = viewModel.state.value
        assertTrue(state is HomeWeatherUiState.Success)
        val success = state as HomeWeatherUiState.Success
        assertEquals(18.5, success.temperatureC, 0.001)
        assertEquals("2026-11-04T03:00", success.observedAt)
        assertEquals("Seoul", success.locationName)
        assertFalse(success.isRefreshing)
        assertNull(success.refreshError)
    }

    @Test
    fun testFetchWeatherIfNeeded_OnlyTriggersWhenInitial() {
        viewModel.fetchWeatherIfNeeded()
        assertEquals(1, fakeHttpTransport.callCount)

        viewModel.fetchWeatherIfNeeded()
        assertEquals(1, fakeHttpTransport.callCount)
    }

    @Test
    fun testFetchWeather_NoNetwork_UpdatesStateToError() {
        fakeNetworkChecker.connected = false

        viewModel.fetchWeather()

        val state = viewModel.state.value
        assertTrue(state is HomeWeatherUiState.Error)
        val error = state as HomeWeatherUiState.Error
        assertEquals("No network connection.", error.message)
    }

    @Test
    fun testFetchWeather_FailureThenRetry_UpdatesToSuccess() {
        fakeNetworkChecker.connected = false
        viewModel.fetchWeather()

        assertTrue(viewModel.state.value is HomeWeatherUiState.Error)

        fakeNetworkChecker.connected = true
        viewModel.fetchWeather()

        val state = viewModel.state.value
        assertTrue(state is HomeWeatherUiState.Success)
        val success = state as HomeWeatherUiState.Success
        assertEquals(18.5, success.temperatureC, 0.001)
    }

    @Test
    fun testRefresh_DelayedSuccess_InFlightStateAndCompletion() = runBlocking {
        // Initial fetch succeeds
        viewModel.fetchWeather()
        val initialSuccess = viewModel.state.value as HomeWeatherUiState.Success
        assertEquals(18.5, initialSuccess.temperatureC, 0.001)
        assertEquals("2026-11-04T03:00", initialSuccess.observedAt)

        // Set up delayed response
        val gate = CompletableDeferred<Unit>()
        fakeHttpTransport.responseProvider = {
            gate.await()
            HttpResponse(200, """{"current":{"temperature_2m":21.0,"time":"2026-11-04T04:00"}}""")
        }

        val initialCallCount = fakeHttpTransport.callCount
        assertEquals(1, initialCallCount)

        // Trigger second fetch (refresh)
        viewModel.fetchWeather()

        // Verify in-flight state
        val inFlightState = viewModel.state.value as HomeWeatherUiState.Success
        assertEquals(18.5, inFlightState.temperatureC, 0.001) // previous preserved
        assertEquals("2026-11-04T03:00", inFlightState.observedAt) // previous preserved
        assertTrue(inFlightState.isRefreshing)
        assertNull(inFlightState.refreshError)

        // Verify duplicate fetch call while in-flight is blocked
        val refreshCallCount = fakeHttpTransport.callCount
        assertEquals(2, refreshCallCount)
        viewModel.fetchWeather()
        assertEquals(refreshCallCount, fakeHttpTransport.callCount) // no extra transport request

        // Complete delayed response
        gate.complete(Unit)

        // Verify updated state after success
        val finalState = viewModel.state.value as HomeWeatherUiState.Success
        assertEquals(21.0, finalState.temperatureC, 0.001)
        assertEquals("2026-11-04T04:00", finalState.observedAt)
        assertFalse(finalState.isRefreshing)
        assertNull(finalState.refreshError)
    }

    @Test
    fun testRefresh_DelayedFailure_InFlightStateAndFailureHandling() = runBlocking {
        // Initial fetch succeeds
        viewModel.fetchWeather()
        assertTrue(viewModel.state.value is HomeWeatherUiState.Success)

        // First set a previous refresh error
        fakeNetworkChecker.connected = false
        viewModel.fetchWeather()
        val stateWithError = viewModel.state.value as HomeWeatherUiState.Success
        assertEquals("No network connection.", stateWithError.refreshError)

        // Set up delayed response for a new refresh attempt that fails with HTTP 500
        val gate = CompletableDeferred<Unit>()
        fakeNetworkChecker.connected = true
        fakeHttpTransport.responseProvider = {
            gate.await()
            HttpResponse(500, "Internal Server Error")
        }

        // Trigger next refresh
        viewModel.fetchWeather()

        // Verify in-flight state: previous values kept, isRefreshing=true, previous refreshError cleared
        val inFlightState = viewModel.state.value as HomeWeatherUiState.Success
        assertEquals(18.5, inFlightState.temperatureC, 0.001)
        assertEquals("2026-11-04T03:00", inFlightState.observedAt)
        assertTrue(inFlightState.isRefreshing)
        assertNull(inFlightState.refreshError) // previous error cleared

        // Complete delayed response with failure
        gate.complete(Unit)

        // Verify final state after failure: previous values preserved, isRefreshing=false, refreshError set
        val finalState = viewModel.state.value as HomeWeatherUiState.Success
        assertEquals(18.5, finalState.temperatureC, 0.001)
        assertEquals("2026-11-04T03:00", finalState.observedAt)
        assertFalse(finalState.isRefreshing)
        assertEquals("Server error (500).", finalState.refreshError)
    }

    @Test
    fun testCancellation_PropagatesCancellationException() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val slowTransport = object : HttpTransport {
            override suspend fun get(url: String): HttpResponse {
                gate.await()
                return HttpResponse(200, "{}")
            }
        }
        val client = WeatherClient(fakeNetworkChecker, slowTransport)
        val job = Job()
        val scope = CoroutineScope(Dispatchers.Unconfined + job)
        val cancelViewModel = HomeWeatherViewModel(client, scope)

        cancelViewModel.fetchWeather()
        assertEquals(HomeWeatherUiState.Loading, cancelViewModel.state.value)

        job.cancel()
        assertEquals(HomeWeatherUiState.Loading, cancelViewModel.state.value)
    }

    private class FakeNetworkStatusChecker(var connected: Boolean = true) : NetworkStatusChecker {
        override fun isConnected(): Boolean = connected
    }

    private class FakeHttpTransport(
        var responseProvider: suspend () -> HttpResponse = {
            HttpResponse(
                statusCode = 200,
                body = """{"current":{"temperature_2m":18.5,"time":"2026-11-04T03:00"}}"""
            )
        }
    ) : HttpTransport {
        var callCount = 0
        override suspend fun get(url: String): HttpResponse {
            callCount++
            return responseProvider()
        }
    }
}
