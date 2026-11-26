package com.example.containment.ui

import com.example.containment.story.EndingId
import com.example.containment.story.FinalChoice
import com.example.containment.ui.ending.EndingCatalog
import com.example.containment.ui.ending.EndingStatsCalculator
import com.example.containment.ui.ending.EndingStatsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EndingUiDefinitionTest {

    @Test
    fun testAllNineEndingsHaveUiDefinitions() {
        EndingId.entries.forEach { endingId ->
            val definition = EndingCatalog.getDefinition(endingId)
            assertNotNull(definition)
            assertEquals(endingId, definition.endingId)
            assertTrue(definition.title.isNotBlank())
            assertTrue(definition.subtitle.isNotBlank())
            assertTrue(definition.narrativeParagraphs.isNotEmpty())
            assertTrue(definition.fullNarrative.isNotBlank())
        }
    }

    @Test
    fun testGroupCategorization() {
        val resetEndings = EndingCatalog.getByGroup(FinalChoice.RESET)
        val releaseEndings = EndingCatalog.getByGroup(FinalChoice.RELEASE)
        val sealEndings = EndingCatalog.getByGroup(FinalChoice.SEAL)

        assertEquals(3, resetEndings.size)
        assertEquals(3, releaseEndings.size)
        assertEquals(3, sealEndings.size)

        assertTrue(resetEndings.all { it.choiceGroup == FinalChoice.RESET })
        assertTrue(releaseEndings.all { it.choiceGroup == FinalChoice.RELEASE })
        assertTrue(sealEndings.all { it.choiceGroup == FinalChoice.SEAL })
    }

    @Test
    fun testStatsCalculationWithZeroTotalDiscoveries() {
        val emptyCounts = mapOf<EndingId, Long>()
        val stats = EndingStatsCalculator.calculateStats(emptyCounts, EndingId.CLEAN_SLATE)

        assertEquals(0L, stats.playerCount)
        assertEquals(0L, stats.totalDiscoveries)
        assertEquals(0.0, stats.percentage, 0.001)
        assertFalse(stats.percentage.isNaN())
        assertEquals("0.00% of all ending discoveries", stats.formattedPercentage())
        assertEquals("0 players reached this ending", stats.formattedPlayerCount())
    }

    @Test
    fun testStatsCalculationWithMockData() {
        val stats = EndingStatsCalculator.mockStats(EndingId.CLEAN_SLATE)

        assertTrue(stats.playerCount > 0L)
        assertTrue(stats.totalDiscoveries > 0L)
        assertTrue(stats.percentage > 0.0)
        assertTrue(stats.formattedPlayerCount().contains("players reached this ending"))
        assertTrue(stats.formattedPercentage().contains("% of all ending discoveries"))
    }
}
