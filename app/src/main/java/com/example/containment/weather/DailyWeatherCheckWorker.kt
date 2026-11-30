package com.example.containment.weather

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.example.containment.judge.WeatherTaskJudge

/**
 * Background WorkManager worker performing daily weather check.
 *
 * This worker posts informational notifications when target temperature matches,
 * but NEVER delivers progress events or modifies game progress.
 */
class DailyWeatherCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): ListenableWorker.Result {
        val client = WeatherClient(
            networkStatusChecker = AndroidNetworkStatusChecker(applicationContext),
            httpTransport = HttpUrlConnectionTransport()
        )
        val judge = WeatherTaskJudge()

        val fetchResult = client.fetchCurrentTemperature()
        val decision = DailyWeatherCheckPolicy.decide(fetchResult, judge)

        return when (decision) {
            is DailyCheckDecision.Notify -> {
                postNotificationIfAllowed(decision.currentC)
                ListenableWorker.Result.success()
            }
            DailyCheckDecision.Silent -> ListenableWorker.Result.success()
            DailyCheckDecision.Retry -> ListenableWorker.Result.retry()
        }
    }

    private fun postNotificationIfAllowed(currentC: Int) {
        val notificationManager = NotificationManagerCompat.from(applicationContext)
        if (!notificationManager.areNotificationsEnabled()) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        DailyWeatherCheckScheduler.ensureChannel(applicationContext)

        val launchIntent = applicationContext.packageManager.getLaunchIntentForPackage(
            applicationContext.packageName
        )
        val pendingIntent = if (launchIntent != null) {
            PendingIntent.getActivity(
                applicationContext,
                0,
                launchIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        } else null

        val notification = NotificationCompat.Builder(applicationContext, DailyWeatherCheckScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Signal match detected")
            .setContentText("It's ${currentC}°C — today's target. Open the Weather Task to verify.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .apply {
                if (pendingIntent != null) {
                    setContentIntent(pendingIntent)
                }
            }
            .build()

        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Silently ignore if permission check raced
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 2001
    }
}
