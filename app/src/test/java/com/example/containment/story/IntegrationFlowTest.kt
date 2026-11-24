package com.example.containment.story

import com.example.containment.judge.JudgeState
import com.example.containment.judge.TutorialShakeJudge
import com.example.containment.judge.SensorSample
import org.junit.Assert.*
import org.junit.Test

class IntegrationFlowTest {

    @Test
    fun testTutorialShakeJudgeStatusFlow() {
        val judge = TutorialShakeJudge()
        judge.start()
        val sample = SensorSample(
            timestampMs = 100L,
            tiltDeg = 0f,
            rotationDeg = 0f,
            faceDown = false,
            linearAccel = 0.5f,
            validity = SensorSample.Validity.OK
        )
        val res = judge.onSample(sample)
        assertNotNull(res.state)
        assertEquals(JudgeState.Status.IN_PROGRESS, res.state.status)
    }

    @Test
    fun testWipAccessRulesBoundaries() {
        var state = ProgressState(tutorialCompleted = false, p1Completed = false, firstRecordViewed = false)
        assertFalse(WipAccessRules.canAccessPuzzle(state, PuzzleId.P1_TILT))

        state = state.copy(tutorialCompleted = true)
        assertTrue(WipAccessRules.canAccessPuzzle(state, PuzzleId.P1_TILT))
        assertFalse(WipAccessRules.canAccessRecord(state, RecordId.FIRST_WORKSHOP_RECORD))

        state = state.copy(p1Completed = true)
        assertTrue(WipAccessRules.canAccessRecord(state, RecordId.FIRST_WORKSHOP_RECORD))
    }
}
