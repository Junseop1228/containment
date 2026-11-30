package com.example.containment.weather

import androidx.work.WorkInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyWeatherCheckStatusTest {
    @Test
    fun noWorkOrOnlyFinishedWork_isNotScheduled() {
        val finished = listOf(WorkInfo.State.SUCCEEDED, WorkInfo.State.FAILED, WorkInfo.State.CANCELLED)
        for (allowed in listOf(false, true)) {
            assertEquals(DailyCheckStatus.NotScheduled, DailyWeatherCheckStatus.resolve(emptyList(), allowed))
            assertEquals(DailyCheckStatus.NotScheduled, DailyWeatherCheckStatus.resolve(finished, allowed))
        }
    }

    @Test
    fun unfinishedWork_isScheduledEvenWhenBlockedOnNetwork() {
        for (state in listOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED)) {
            val history = listOf(WorkInfo.State.CANCELLED, state)
            assertEquals(
                DailyCheckStatus.EnabledNotificationsAllowed,
                DailyWeatherCheckStatus.resolve(history, true)
            )
            assertEquals(
                DailyCheckStatus.EnabledNotificationsBlocked,
                DailyWeatherCheckStatus.resolve(history, false)
            )
        }
    }

    @Test
    fun appPermissionAndChannelMustAllAllowNotifications() {
        for (appEnabled in listOf(false, true)) {
            for (permissionGranted in listOf(false, true)) {
                for (channelEnabled in listOf(false, true)) {
                    assertEquals(
                        appEnabled && permissionGranted && channelEnabled,
                        DailyWeatherCheckStatus.notificationsAllowed(appEnabled, permissionGranted, channelEnabled)
                    )
                }
            }
        }
    }

    @Test
    fun channelOnlyBlocked_keepsReservationButReportsBlockedNotifications() {
        val allowed = DailyWeatherCheckStatus.notificationsAllowed(true, true, false)
        assertFalse(allowed)
        assertEquals(
            DailyCheckStatus.EnabledNotificationsBlocked,
            DailyWeatherCheckStatus.resolve(listOf(WorkInfo.State.ENQUEUED), allowed)
        )
    }

    @Test
    fun restoredReservationReflectsNewPermissionSettings() {
        val persistedStates = listOf(WorkInfo.State.ENQUEUED)
        assertEquals(
            DailyCheckStatus.EnabledNotificationsBlocked,
            DailyWeatherCheckStatus.resolve(persistedStates, false)
        )
        val allowed = DailyWeatherCheckStatus.notificationsAllowed(true, true, true)
        assertTrue(allowed)
        assertEquals(
            DailyCheckStatus.EnabledNotificationsAllowed,
            DailyWeatherCheckStatus.resolve(persistedStates, allowed)
        )
    }
}
