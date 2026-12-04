package com.example.containment.ui.screens.tasks

import com.example.containment.judge.JudgeConfig
import com.example.containment.judge.LocationReading
import com.example.containment.judge.LocationTaskJudge
import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.location.LocationFetchResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** UI-only map state must never initiate or influence the one-shot location judgment. */
class LocationMapReadingTest {
    private val sink = object : OptionalTaskEventSink {
        override suspend fun deliver(event: OptionalTaskEvent): OptionalTaskDelivery =
            OptionalTaskDelivery.Delivered(false)
    }

    @Test
    fun noLocationBeforeExplicitCheck_orAfterFailedFetch() = runBlocking {
        var fetches = 0
        val holder = LocationTaskStateHolder(
            fetchLocation = { fetches++; LocationFetchResult.Timeout },
            sink = sink, alreadyCompleted = false, scope = this
        )
        assertEquals(0, fetches)
        assertNull(holder.mapReading.value)
        holder.check()
        delay(50)
        assertEquals(1, fetches)
        assertNull(holder.mapReading.value)
        assertEquals(LocationTaskUiState.Timeout, holder.state.value)
    }

    @Test
    fun validFixIsDisplayedEvenIfAccuracyTooLow_withoutEmittingSuccess() = runBlocking {
        val reading = LocationReading(37.632, 127.077, 75f)
        val holder = LocationTaskStateHolder(
            fetchLocation = { LocationFetchResult.Success(reading) },
            sink = sink, alreadyCompleted = false, scope = this,
            currentTimeMillis = { 1_700_000_000_000L }
        )
        holder.check()
        delay(50)
        assertEquals(LocationTaskUiState.AccuracyTooLow(75f), holder.state.value)
        val map = holder.mapReading.value!!
        assertEquals(reading.latitude, map.latitude, 0.0)
        assertEquals(reading.longitude, map.longitude, 0.0)
        assertEquals(75f, map.accuracyMeters)
        assertEquals(1_700_000_000_000L, map.checkedAtMillis)
        assertEquals(
            LocationTaskJudge.calculateHaversineDistanceMeters(
                reading.latitude, reading.longitude,
                JudgeConfig.LOCATION_TARGET_LATITUDE, JudgeConfig.LOCATION_TARGET_LONGITUDE
            ), map.distanceMeters, 0.001
        )
    }

    @Test
    fun invalidCoordinatesDoNotCreateMapMarker() = runBlocking {
        val holder = LocationTaskStateHolder(
            fetchLocation = { LocationFetchResult.Success(LocationReading(Double.NaN, 127.0, 10f)) },
            sink = sink, alreadyCompleted = false, scope = this
        )
        holder.check()
        delay(50)
        assertEquals(LocationTaskUiState.InvalidInput, holder.state.value)
        assertNull(holder.mapReading.value)
    }

    @Test
    fun subsequentFailureKeepsLastSuccessfulFix_withOriginalTimestamp() = runBlocking {
        var fetches = 0
        val holder = LocationTaskStateHolder(
            fetchLocation = {
                fetches++
                if (fetches == 1) LocationFetchResult.Success(LocationReading(37.64, 127.08, 8f))
                else LocationFetchResult.Unavailable
            },
            sink = sink, alreadyCompleted = false, scope = this,
            currentTimeMillis = { 1234L }
        )
        holder.check()
        delay(50)
        val previous = holder.mapReading.value!!
        holder.check()
        delay(50)
        assertEquals(2, fetches)
        assertEquals(previous, holder.mapReading.value)
        assertEquals(1234L, previous.checkedAtMillis)
        assertEquals(LocationTaskUiState.Unavailable, holder.state.value)
    }
}
