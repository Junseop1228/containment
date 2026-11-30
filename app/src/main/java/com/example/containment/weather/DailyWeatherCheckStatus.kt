package com.example.containment.weather

import androidx.work.WorkInfo

/** Actual background reservation and current notification availability. */
sealed interface DailyCheckStatus {
    data object NotScheduled : DailyCheckStatus
    data object EnabledNotificationsAllowed : DailyCheckStatus
    data object EnabledNotificationsBlocked : DailyCheckStatus
}

object DailyWeatherCheckStatus {
    fun notificationsAllowed(
        appEnabled: Boolean,
        permissionGranted: Boolean,
        channelEnabled: Boolean
    ): Boolean = appEnabled && permissionGranted && channelEnabled

    fun resolve(states: List<WorkInfo.State>, notificationsAllowed: Boolean): DailyCheckStatus {
        return when {
            states.none { !it.isFinished } -> DailyCheckStatus.NotScheduled
            notificationsAllowed -> DailyCheckStatus.EnabledNotificationsAllowed
            else -> DailyCheckStatus.EnabledNotificationsBlocked
        }
    }
}
