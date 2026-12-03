package com.example.containment.story

/**
 * Proposed inputs to the future progress event handler.
 *
 * Declaring an event does not change progress. RecordViewed is proposed to mean
 * confirmation with the detail screen's completion button, not opening the screen.
 */
sealed interface ProgressEvent {
    data object TutorialCompleted : ProgressEvent

    data class PuzzleSucceeded(val puzzleId: PuzzleId) : ProgressEvent

    data class RecordViewed(val recordId: RecordId) : ProgressEvent

    data object P4ResultViewed : ProgressEvent
}
