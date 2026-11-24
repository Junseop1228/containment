package com.example.containment.judge

/**
 * One-shot events emitted upon completing optional tasks (location, weather, QR).
 * Spec: docs/spec/contracts.md section 7.
 */
sealed interface OptionalTaskEvent {
    /** Emitted on location clue completion (scope: current run). */
    data object LocationClueCompleted : OptionalTaskEvent

    /** Emitted on daily weather clue unlock (scope: account, permanent). */
    data object WeatherClueUnlocked : OptionalTaskEvent

    /** Emitted when external record linked via QR (scope: account, permanent). */
    data class ExternalRecordLinked(val otherUid: String) : OptionalTaskEvent
}
