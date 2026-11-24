package com.example.containment.location

import android.app.PendingIntent

/**
 * Interface representing a resolvable location settings resolution.
 * Allows JVM unit testing without instantiating Android's PendingIntent.
 */
interface SettingsResolution {
    val pendingIntent: PendingIntent?
}

/**
 * Android implementation of [SettingsResolution] wrapping a [PendingIntent].
 */
class AndroidSettingsResolution(override val pendingIntent: PendingIntent?) : SettingsResolution
