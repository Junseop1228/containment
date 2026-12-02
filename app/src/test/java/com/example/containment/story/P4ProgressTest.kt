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
        assertEquals(storedData, RunProgressMapping.store(decoded))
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

        val encoded = RunProgressCodec.encode(domain)
        val decoded = RunProgressCodec.decode(encoded)
        assertFalse(decoded.currentFacts.wip.progress.p4Completed)
    }

    @Test
    fun progressStoreP4EventPrerequisitesAndDuplicates() {
        val store = ProgressStore()

        // P4 event before third record viewed -> Rejected
        val p4Event = ProgressEvent.PuzzleSucceeded(PuzzleId.P4_VOICE)
        val resultBefore = store.dispatch(p4Event)
        assertTrue(resultBefore is ProgressEventResult.Rejected)
        assertEquals(
            ProgressEventResult.Prerequisite.THIRD_RECORD_VIEWED,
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

        // After third record is viewed -> accepted
        val resultAfter = store.dispatch(p4Event)
        assertEquals(ProgressEventResult.Applied, resultAfter)
        assertTrue(store.state.value.progress.p4Completed)

        // Second P4 event -> IgnoredDuplicate
        val resultDuplicate = store.dispatch(p4Event)
        assertEquals(ProgressEventResult.IgnoredDuplicate, resultDuplicate)
    }
}
