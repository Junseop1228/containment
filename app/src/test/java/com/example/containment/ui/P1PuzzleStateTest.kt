package com.example.containment.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class P1PuzzleStateTest {

    @Test
    fun testP1StageProgression() {
        val maxStages = 3
        var currentStage = 1

        val progressStage1 = currentStage / maxStages.toFloat()
        assertEquals(0.33333334f, progressStage1, 0.001f)

        currentStage = 3
        val progressStage3 = currentStage / maxStages.toFloat()
        assertEquals(1.0f, progressStage3, 0.001f)
    }

    @Test
    fun testTiltAngleNormalization() {
        val tiltDegrees = 42f
        val maxTilt = 45f
        val normalizedTilt = (tiltDegrees / maxTilt).coerceIn(-1f, 1f)

        assertTrue(normalizedTilt > 0f)
        assertTrue(normalizedTilt <= 1f)
    }

    @Test
    fun testTextRestorationCalculationLogic() {
        val text = "Save Me"
        val nonSpaceIndices = text.indices.filter { text[it] != ' ' }
        val revealOrder = listOf(0, 2, 4, 1, 3, 5) // fixed order for testability

        val computeDisplay: (Float) -> String = { progress ->
            val p = progress.coerceIn(0f, 1f)
            val count = (p * nonSpaceIndices.size).toInt().coerceIn(0, nonSpaceIndices.size)
            val revealed = revealOrder.take(count).map { nonSpaceIndices.getOrElse(it) { it } }.toSet()
            text.mapIndexed { idx, c ->
                if (c == ' ') ' ' else if (idx in revealed) c else '·'
            }.joinToString("")
        }

        // 0% progress -> all masked except space ('Save Me' -> '···· ··')
        assertEquals("···· ··", computeDisplay(0f))

        // 100% progress -> fully revealed
        assertEquals("Save Me", computeDisplay(1.0f))

        // Progress decrease and re-increase behavior test
        val partial1 = computeDisplay(0.5f) // 3 chars revealed
        val partial2 = computeDisplay(0.35f) // 2 chars revealed (decrease)
        val partial3 = computeDisplay(0.5f) // 3 chars revealed again (re-increase)

        assertEquals(3, partial1.count { it != '·' && it != ' ' })
        assertEquals(2, partial2.count { it != '·' && it != ' ' })
        assertEquals(3, partial3.count { it != '·' && it != ' ' })
        assertEquals(partial1, partial3)
    }
}
