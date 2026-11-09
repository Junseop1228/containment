package com.example.containment.story

/** Pure access calculations; no event handling, delivery, or persistence. */
object WipAccessRules {
    fun canAccessPuzzle(state: ProgressState, puzzleId: PuzzleId): Boolean =
        when (puzzleId) {
            PuzzleId.P1_TILT -> state.tutorialCompleted
        }

    fun canAccessRecord(state: ProgressState, recordId: RecordId): Boolean =
        when (recordId) {
            RecordId.FIRST_WORKSHOP_RECORD ->
                canAccessPuzzle(state, PuzzleId.P1_TILT) && state.p1Completed
        }

    fun canAccessMessage(state: ProgressState, messageId: MessageId): Boolean =
        when (messageId) {
            MessageId.FIRST_UNKNOWN_MESSAGE ->
                canAccessRecord(state, RecordId.FIRST_WORKSHOP_RECORD) &&
                    state.firstRecordViewed
        }
}
