package com.example.containment.location

import android.app.PendingIntent
import com.example.containment.judge.LocationReading
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fake implementation of [SettingsResolution] for JVM unit tests.
 */
data class FakeSettingsResolution(val name: String = "fake_resolution") : SettingsResolution {
    override val pendingIntent: PendingIntent? get() = null
}

/**
 * Unit tests for [LocationFetcher].
 * Covers TASK-C4-02, AC-C4-02.
 */
class LocationFetcherTest {

    private class FakePlayServicesChecker(var available: Boolean = true) : PlayServicesAvailabilityChecker {
        override fun isPlayServicesAvailable(): Boolean = available
    }

    private class FakePermissionChecker(
        var fine: Boolean = true,
        var coarse: Boolean = true
    ) : LocationPermissionChecker {
        override fun hasFinePermission(): Boolean = fine
        override fun hasCoarsePermission(): Boolean = coarse
    }

    private class FakeSettingsChecker(
        var satisfied: Boolean = true,
        var resolution: SettingsResolution? = FakeSettingsResolution()
    ) : LocationSettingsChecker {
        override suspend fun checkLocationSettings(): SettingsCheckResult {
            return if (satisfied) {
                SettingsCheckResult.Satisfied
            } else {
                SettingsCheckResult.Unsatisfied(resolution)
            }
        }
    }

    private class FakeLocationSource(
        var location: RawLocation? = RawLocation(37.6316, 127.0773, 10.0f, isMock = false),
        var delayMs: Long = 0L,
        var shouldThrow: Boolean = false
    ) : LocationSource {
        var called = false

        override suspend fun getCurrentLocation(): RawLocation? {
            called = true
            if (delayMs > 0L) {
                delay(delayMs)
            }
            if (shouldThrow) {
                throw RuntimeException("Location provider error")
            }
            return location
        }
    }

    private class CancellingFakeLocationSource : LocationSource {
        var isCancelledInFinally = false

        override suspend fun getCurrentLocation(): RawLocation? {
            try {
                awaitCancellation()
            } finally {
                isCancelledInFinally = true
            }
        }
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Play services unavailable returns PlayServicesUnavailable.
     */
    @Test
    fun playServicesUnavailable_returnsPlayServicesUnavailable_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker(available = false)
        val permissions = FakePermissionChecker()
        val settings = FakeSettingsChecker()
        val source = FakeLocationSource()

        val fetcher = LocationFetcher(playServices, permissions, settings, source)
        val res = fetcher.fetch()

        assertEquals(LocationFetchResult.PlayServicesUnavailable, res)
        assertFalse(source.called)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Permission denied (neither FINE nor COARSE) returns PermissionDenied.
     */
    @Test
    fun permissionDenied_returnsPermissionDenied_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker(available = true)
        val permissions = FakePermissionChecker(fine = false, coarse = false)
        val settings = FakeSettingsChecker()
        val source = FakeLocationSource()

        val fetcher = LocationFetcher(playServices, permissions, settings, source)
        val res = fetcher.fetch()

        assertEquals(LocationFetchResult.PermissionDenied, res)
        assertFalse(source.called)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Coarse permission only returns ApproximateOnly and source is never called.
     */
    @Test
    fun coarsePermissionOnly_returnsApproximateOnly_andSourceNeverCalled_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker(available = true)
        val permissions = FakePermissionChecker(fine = false, coarse = true)
        val settings = FakeSettingsChecker()
        val source = FakeLocationSource()

        val fetcher = LocationFetcher(playServices, permissions, settings, source)
        val res = fetcher.fetch()

        assertEquals(LocationFetchResult.ApproximateOnly, res)
        assertFalse(source.called)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Settings unsatisfied returns LocationDisabled with and without resolution.
     */
    @Test
    fun settingsUnsatisfied_withAndWithoutResolution_returnsLocationDisabled_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker()
        val permissions = FakePermissionChecker()
        val fakeResolution = FakeSettingsResolution("test_resolution")
        val settingsWithRes = FakeSettingsChecker(satisfied = false, resolution = fakeResolution)
        val source = FakeLocationSource()

        val fetcherWithRes = LocationFetcher(playServices, permissions, settingsWithRes, source)
        val resWithRes = fetcherWithRes.fetch()

        assertTrue(resWithRes is LocationFetchResult.LocationDisabled)
        assertEquals(fakeResolution, (resWithRes as LocationFetchResult.LocationDisabled).resolution)
        assertFalse(source.called)

        val settingsNoRes = FakeSettingsChecker(satisfied = false, resolution = null)
        val fetcherNoRes = LocationFetcher(playServices, permissions, settingsNoRes, source)
        val resNoRes = fetcherNoRes.fetch()

        assertTrue(resNoRes is LocationFetchResult.LocationDisabled)
        assertNull((resNoRes as LocationFetchResult.LocationDisabled).resolution)
        assertFalse(source.called)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Source timeout returns Timeout.
     */
    @Test
    fun sourceTimeout_returnsTimeout_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker()
        val permissions = FakePermissionChecker()
        val settings = FakeSettingsChecker()
        val source = FakeLocationSource(delayMs = 200L) // Takes 200ms

        val fetcher = LocationFetcher(playServices, permissions, settings, source, timeoutMs = 50L) // 50ms timeout
        val res = fetcher.fetch()

        assertEquals(LocationFetchResult.Timeout, res)
        assertTrue(source.called)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Null location, exception, and missing accuracy return Unavailable.
     */
    @Test
    fun nullLocation_exception_andMissingAccuracy_returnUnavailable_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker()
        val permissions = FakePermissionChecker()
        val settings = FakeSettingsChecker()

        // 1. Null location
        val sourceNull = FakeLocationSource(location = null)
        val fetcherNull = LocationFetcher(playServices, permissions, settings, sourceNull)
        assertEquals(LocationFetchResult.Unavailable, fetcherNull.fetch())

        // 2. Exception thrown from source
        val sourceThrow = FakeLocationSource(shouldThrow = true)
        val fetcherThrow = LocationFetcher(playServices, permissions, settings, sourceThrow)
        assertEquals(LocationFetchResult.Unavailable, fetcherThrow.fetch())

        // 3. Missing accuracy (null accuracy)
        val sourceNoAcc = FakeLocationSource(location = RawLocation(37.6316, 127.0773, accuracyMeters = null, isMock = false))
        val fetcherNoAcc = LocationFetcher(playServices, permissions, settings, sourceNoAcc)
        assertEquals(LocationFetchResult.Unavailable, fetcherNoAcc.fetch())
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Mock location returns MockLocationRejected.
     */
    @Test
    fun mockLocation_returnsMockLocationRejected_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker()
        val permissions = FakePermissionChecker()
        val settings = FakeSettingsChecker()
        val sourceMock = FakeLocationSource(location = RawLocation(37.6316, 127.0773, accuracyMeters = 10.0f, isMock = true))

        val fetcher = LocationFetcher(playServices, permissions, settings, sourceMock)
        val res = fetcher.fetch()

        assertEquals(LocationFetchResult.MockLocationRejected, res)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Valid location returns Success with mapped LocationReading.
     */
    @Test
    fun validLocation_returnsSuccessWithMappedReading_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker()
        val permissions = FakePermissionChecker()
        val settings = FakeSettingsChecker()
        val source = FakeLocationSource(location = RawLocation(37.6316, 127.0773, accuracyMeters = 10.0f, isMock = false))

        val fetcher = LocationFetcher(playServices, permissions, settings, source)
        val res = fetcher.fetch()

        assertTrue(res is LocationFetchResult.Success)
        val reading = (res as LocationFetchResult.Success).reading
        assertEquals(37.6316, reading.latitude, 0.0001)
        assertEquals(127.0773, reading.longitude, 0.0001)
        assertEquals(10.0f, reading.accuracyMeters, 0.001f)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Cancelling the calling coroutine propagates CancellationException instead of returning a result.
     */
    @Test
    fun cancellingCallingCoroutine_propagatesCancellation_TASK_C4_02_AC_C4_02(): Unit = runBlocking {
        val playServices = FakePlayServicesChecker()
        val permissions = FakePermissionChecker()
        val settings = FakeSettingsChecker()
        val source = CancellingFakeLocationSource()

        val fetcher = LocationFetcher(playServices, permissions, settings, source, timeoutMs = 10000L)

        var result: LocationFetchResult? = null
        val job = launch {
            result = fetcher.fetch()
        }

        delay(50L)
        job.cancel()
        job.join()

        assertTrue(job.isCancelled)
        assertNull(result)
        assertTrue(source.isCancelledInFinally)
    }

    /**
     * Covers: TASK-C4-02, AC-C4-02
     * Requirement: Earlier failure stops later steps (e.g. source is not called when permission is denied).
     */
    @Test
    fun earlierFailure_stopsLaterSteps_TASK_C4_02_AC_C4_02() = runBlocking {
        val playServices = FakePlayServicesChecker(available = false)
        val permissions = FakePermissionChecker(fine = true, coarse = true)
        val settings = FakeSettingsChecker(satisfied = true)
        val source = FakeLocationSource()

        val fetcher = LocationFetcher(playServices, permissions, settings, source)
        val res = fetcher.fetch()

        assertEquals(LocationFetchResult.PlayServicesUnavailable, res)
        assertFalse(source.called)
    }
}
