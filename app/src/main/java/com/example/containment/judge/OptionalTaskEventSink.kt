package com.example.containment.judge

/**
 * Result of attempting to deliver an [OptionalTaskEvent].
 */
sealed interface OptionalTaskDelivery {
    data class Delivered(val duplicate: Boolean) : OptionalTaskDelivery
    data class Rejected(val reason: String) : OptionalTaskDelivery
    data class Failed(val cause: String) : OptionalTaskDelivery
    data object NotConnected : OptionalTaskDelivery
}

/**
 * Interface for delivering optional task completion events.
 */
interface OptionalTaskEventSink {
    suspend fun deliver(event: OptionalTaskEvent): OptionalTaskDelivery
}
