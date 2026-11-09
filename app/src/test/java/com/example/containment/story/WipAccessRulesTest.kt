package com.example.containment.story

import org.junit.Assert.assertEquals
import org.junit.Test

class WipAccessRulesTest {
    @Test
    fun initialStateLocksAllWipContent() {
        assertAccess(ProgressState(), puzzle = false, record = false, message = false)
    }

    @Test
    fun tutorialCompletionAllowsP1Only() {
        assertAccess(
            ProgressState(tutorialCompleted = true),
            puzzle = true,
            record = false,
            message = false,
        )
    }

    @Test
    fun p1CompletionAllowsFirstRecord() {
        assertAccess(
            ProgressState(tutorialCompleted = true, p1Completed = true),
            puzzle = true,
            record = true,
            message = false,
        )
    }

    @Test
    fun firstRecordConfirmationAllowsUnknownMessage() {
        assertAccess(
            ProgressState(
                tutorialCompleted = true,
                p1Completed = true,
                firstRecordViewed = true,
            ),
            puzzle = true,
            record = true,
            message = true,
        )
    }

    @Test
    fun everyFactCombinationRequiresAllPrerequisites() {
        for (tutorial in listOf(false, true)) {
            for (p1 in listOf(false, true)) {
                for (recordViewed in listOf(false, true)) {
                    assertAccess(
                        ProgressState(tutorial, p1, recordViewed),
                        puzzle = tutorial,
                        record = tutorial && p1,
                        message = tutorial && p1 && recordViewed,
                    )
                }
            }
        }
    }

    private fun assertAccess(
        state: ProgressState,
        puzzle: Boolean,
        record: Boolean,
        message: Boolean,
    ) {
        assertEquals(
            "P1 access for $state",
            puzzle,
            WipAccessRules.canAccessPuzzle(state, PuzzleId.P1_TILT),
        )
        assertEquals(
            "Record access for $state",
            record,
            WipAccessRules.canAccessRecord(state, RecordId.FIRST_WORKSHOP_RECORD),
        )
        assertEquals(
            "Message access for $state",
            message,
            WipAccessRules.canAccessMessage(state, MessageId.FIRST_UNKNOWN_MESSAGE),
        )
    }
}
