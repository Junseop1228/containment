package com.example.containment.weather

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Scheduler for periodic daily weather background checks using WorkManager.
 */
object DailyWeatherCheckScheduler {

    const val CHANNEL_ID = "weather_daily_check"
    const val WORK_NAME = "daily_weather_check"

    /**
     * Creates notification channel for daily weather check notifications if necessary.
     * Idempotent call safe on Android O+.
     */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Daily weather check"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance)

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
        }
    }

    /**
     * Schedules periodic 24-hour background weather check with NetworkType.CONNECTED constraint.
     */
    fun schedule(context: Context) {
        ensureChannel(context)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<DailyWeatherCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    /**
     * Checks whether notifications are allowed for the daily weather check.
     * Evaluates app-wide notification settings, Android 13+ POST_NOTIFICATIONS permission,
     * and CHANNEL_ID importance.
     */
    fun areNotificationsAllowed(context: Context): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        val systemManager = context.getSystemService(NotificationManager::class.java)
        val channel = systemManager?.getNotificationChannel(CHANNEL_ID)
        return DailyWeatherCheckStatus.notificationsAllowed(
            appEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            permissionGranted = permissionGranted,
            channelEnabled = channel != null && channel.importance != NotificationManager.IMPORTANCE_NONE
        )
    }
}
