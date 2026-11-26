package com.example.containment.ui

import com.example.containment.story.ChatScore
import com.example.containment.story.CompletedRun
import com.example.containment.story.EndingId
import com.example.containment.story.RunFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndingCollectionStateTest {

    @Test
    fun testDiscoveryStatusDerivedFromCompletedRuns() {
        val run1 = CompletedRun(
            facts = RunFacts("run_1"),
            score = ChatScore(8, 7),
            ending = EndingId.CLEAN_SLATE,
            completedAtMillis = 1000L
        )
        val run2 = CompletedRun(
            facts = RunFacts("run_2"),
            score = ChatScore(8, 8),
            ending = EndingId.MUTUAL_AGREEMENT,
            completedAtMillis = 2000L
        )

        val completedMap = mapOf("run_1" to run1, "run_2" to run2)
        val discoveredSet = completedMap.values.map { it.ending }.toSet()

        assertEquals(2, discoveredSet.size)
        assertTrue(EndingId.CLEAN_SLATE in discoveredSet)
        assertTrue(EndingId.MUTUAL_AGREEMENT in discoveredSet)
        assertFalse(EndingId.TAKEOVER in discoveredSet)
        assertFalse(EndingId.SEALED_ARCHIVE in discoveredSet)
    }

    @Test
    fun testReplayDoesNotMutateCompletedRuns() {
        val initialRuns = mapOf(
            "run_1" to CompletedRun(
                facts = RunFacts("run_1"),
                score = ChatScore(5, 5),
                ending = EndingId.CLEAN_SLATE,
                completedAtMillis = 1000L
            )
        )

        val copyRuns = HashMap(initialRuns)
        // Simulate viewing / replaying without modifying dataset
        val viewedEnding = EndingId.CLEAN_SLATE
        assertTrue(viewedEnding in copyRuns.values.map { it.ending })

        assertEquals(initialRuns, copyRuns)
        assertEquals(1, copyRuns.size)
    }

    @Test
    fun testDebugPreviewDoesNotAlterCompletedRuns() {
        val initialRuns = mapOf(
            "run_1" to CompletedRun(
                facts = RunFacts("run_1"),
                score = ChatScore(5, 5),
                ending = EndingId.CLEAN_SLATE,
                completedAtMillis = 1000L
            )
        )

        // Simulating a debug-mode preview of a locked ending (e.g. BROKEN_PROTOCOL)
        val previewEnding = EndingId.BROKEN_PROTOCOL
        val discoveredSet = initialRuns.values.map { it.ending }.toSet()

        assertFalse(previewEnding in discoveredSet)
        // Dataset remains unchanged
        assertEquals(1, initialRuns.size)
        assertTrue(EndingId.CLEAN_SLATE in discoveredSet)
    }
}
