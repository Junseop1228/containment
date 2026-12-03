package com.example.containment.story

/** Pure access calculations; no event handling, delivery, or persistence. */
object WipAccessRules {
    fun canAccessP4(facts: RunFacts): Boolean =
        canAccessPuzzle(facts.wip.progress, PuzzleId.P4_VOICE) &&
            DialogueId.D4 in facts.record.choices

    fun canAccessPuzzle(state: ProgressState, puzzleId: PuzzleId): Boolean =
        when (puzzleId) {
            PuzzleId.P1_TILT -> state.tutorialCompleted
            PuzzleId.P2_MORSE -> state.tutorialCompleted && state.p1Completed && state.firstRecordViewed
            PuzzleId.P3_DARKROOM -> state.tutorialCompleted && state.p1Completed && state.firstRecordViewed &&
                    state.p2Completed && state.secondRecordViewed
            PuzzleId.P4_VOICE -> canAccessRecord(state, RecordId.THIRD_WORKSHOP_RECORD) && state.thirdRecordViewed
        }

    fun canAccessRecord(state: ProgressState, recordId: RecordId): Boolean =
        when (recordId) {
            RecordId.FIRST_WORKSHOP_RECORD ->
                canAccessPuzzle(state, PuzzleId.P1_TILT) && state.p1Completed
            RecordId.SECOND_WORKSHOP_RECORD ->
                canAccessPuzzle(state, PuzzleId.P2_MORSE) && state.p2Completed
            RecordId.THIRD_WORKSHOP_RECORD ->
                canAccessPuzzle(state, PuzzleId.P3_DARKROOM) && state.p3Completed
        }

    fun canAccessMessage(state: ProgressState, messageId: MessageId): Boolean =
        when (messageId) {
            MessageId.FIRST_UNKNOWN_MESSAGE ->
                canAccessRecord(state, RecordId.FIRST_WORKSHOP_RECORD) &&
                    state.firstRecordViewed
            MessageId.SECOND_UNKNOWN_MESSAGE ->
                canAccessRecord(state, RecordId.SECOND_WORKSHOP_RECORD) && state.secondRecordViewed
            MessageId.THIRD_UNKNOWN_MESSAGE ->
                canAccessRecord(state, RecordId.THIRD_WORKSHOP_RECORD) && state.thirdRecordViewed
            MessageId.FOURTH_UNKNOWN_MESSAGE ->
                state.p4Completed && state.p4ResultViewed
        }
}
