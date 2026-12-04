package com.example.containment.story

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P4ProgressTest {

    private fun activeRunv7() = StoredRunFacts(
        runId = "run-active",
        tutorialCompleted = true,
        p1Completed = true,
        firstRecordViewed = true,
        p2Completed = true,
        secondRecordViewed = true,
        p3Completed = true,
        thirdRecordViewed = true,
    )

    @Test
    fun codecRoundTripAtV8KeepsP4CompletedTrueForActiveRun() {
        val storedFacts = activeRunv7().copy(p4Completed = true)
        val storedData = RunProgressData(
            schemaVersion = 8,
            localOwnerId = "owner-1",
            activeRun = storedFacts,
        )
        val domain = RunProgressMapping.restore(storedData)
        assertTrue(domain.currentFacts.wip.progress.p4Completed)

        val encoded = RunProgressCodec.encode(domain)
        val decoded = RunProgressCodec.decode(encoded)

        assertTrue(decoded.currentFacts.wip.progress.p4Completed)
        assertEquals(storedData.copy(schemaVersion = RunProgressData.SCHEMA_VERSION), RunProgressMapping.store(decoded))
    }

    @Test
    fun v7PayloadDecodesWithP4CompletedFalse() {
        val storedFacts = activeRunv7().copy(p4Completed = false)
        val v7Data = RunProgressData(
            schemaVersion = 7,
            localOwnerId = "owner-1",
            activeRun = storedFacts,
        )
        val domain = RunProgressMapping.restore(v7Data)
        assertFalse(domain.currentFacts.wip.progress.p4Completed)

        val encoded = HistoricalRunFixtures.v7(domain)
        val decoded = RunProgressCodec.decode(encoded)
        assertFalse(decoded.currentFacts.wip.progress.p4Completed)
    }

    @Test
    fun progressStoreRejectsUnverifiedP4EventsBeforeAndAfterPrerequisites() {
        val store = ProgressStore()

        // P4 event before third record viewed -> Rejected
        val p4Event = ProgressEvent.PuzzleSucceeded(PuzzleId.P4_VOICE)
        val resultBefore = store.dispatch(p4Event)
        assertTrue(resultBefore is ProgressEventResult.Rejected)
        assertEquals(
            ProgressEventResult.Prerequisite.VERIFIED_ANSWER_REQUIRED,
            (resultBefore as ProgressEventResult.Rejected).missingPrerequisite
        )

        // Fulfill prerequisites: tutorial -> P1 -> first record -> P2 -> second record -> P3 -> third record
        store.dispatch(ProgressEvent.TutorialCompleted)
        store.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT))
        store.dispatch(ProgressEvent.RecordViewed(RecordId.FIRST_WORKSHOP_RECORD))
        store.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P2_MORSE))
        store.dispatch(ProgressEvent.RecordViewed(RecordId.SECOND_WORKSHOP_RECORD))
        store.dispatch(ProgressEvent.PuzzleSucceeded(PuzzleId.P3_DARKROOM))
        store.dispatch(ProgressEvent.RecordViewed(RecordId.THIRD_WORKSHOP_RECORD))

        // A raw event still cannot replace the verified answer boundary.
        val resultAfter = store.dispatch(p4Event)
        assertEquals(resultBefore, resultAfter)
        assertFalse(store.state.value.progress.p4Completed)

        // Repeating an unverified event must not complete the puzzle either.
        val resultDuplicate = store.dispatch(p4Event)
        assertEquals(resultBefore, resultDuplicate)
    }
}
