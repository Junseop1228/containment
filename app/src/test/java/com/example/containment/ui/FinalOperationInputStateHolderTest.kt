package com.example.containment.ui

import com.example.containment.judge.FinalGestureStatus
import com.example.containment.judge.SensorSample
import com.example.containment.story.FinalChoice
import com.example.containment.ui.screens.FinalOperationInputStateHolder
import org.junit.Assert.*
import org.junit.Test

class FinalOperationInputStateHolderTest {
    private fun sample(
        timestamp: Long,
        faceDown: Boolean = true,
        rotation: Float? = null,
        validity: SensorSample.Validity = SensorSample.Validity.OK,
    ) = SensorSample(timestamp, 0f, rotation, faceDown, 0f, validity)

    @Test fun samplesBeforeStartAndQueuedOldSamplesNeverProgress() {
        val holder = FinalOperationInputStateHolder(FinalChoice.RESET)
        assertFalse(holder.onSample(sample(1000)))
        assertFalse(holder.onSample(sample(5000)))
        assertFalse(holder.state.value.started)
        holder.start(6000)
        assertFalse(holder.onSample(sample(5000)))
        assertEquals(FinalGestureStatus.WAITING, holder.state.value.gesture.status)
        assertEquals(0f, holder.state.value.gesture.progress, 0f)
    }

    @Test fun resetCompletesAtBoundaryAndOnlyOnceEvenForLateSamples() {
        val holder = FinalOperationInputStateHolder(FinalChoice.RESET)
        holder.start(1000)
        assertFalse(holder.onSample(sample(1000)))
        assertFalse(holder.onSample(sample(3999)))
        assertTrue(holder.onSample(sample(4000)))
        assertFalse(holder.onSample(sample(500)))
        assertFalse(holder.onSample(sample(5000)))
        holder.start(5000)
        assertFalse(holder.onSample(sample(8000)))
    }

    @Test fun targetExitDiscardsElapsedHold() {
        val holder = FinalOperationInputStateHolder(FinalChoice.RESET)
        holder.start(1000)
        holder.onSample(sample(1000))
        holder.onSample(sample(3500))
        holder.onSample(sample(3600, faceDown = false))
        assertEquals(0f, holder.state.value.gesture.progress, 0f)
        holder.onSample(sample(4000))
        assertFalse(holder.onSample(sample(6999)))
        assertTrue(holder.onSample(sample(7000)))
    }

    @Test fun pauseRequiresFreshStartAndDoesNotCarryOldHold() {
        val holder = FinalOperationInputStateHolder(FinalChoice.RESET)
        holder.start(1000)
        holder.onSample(sample(1000))
        holder.onSample(sample(3500))
        holder.pause()
        assertFalse(holder.state.value.started)
        assertFalse(holder.onSample(sample(10000)))
        holder.start(11000)
        assertFalse(holder.onSample(sample(10999)))
        holder.onSample(sample(11000))
        assertFalse(holder.onSample(sample(13999)))
        assertTrue(holder.onSample(sample(14000)))
    }

    @Test fun restartedSampleDiscardsActiveHold() {
        val holder = FinalOperationInputStateHolder(FinalChoice.RESET)
        holder.start(1000)
        holder.onSample(sample(1000))
        holder.onSample(sample(3500))
        holder.onSample(sample(3600, validity = SensorSample.Validity.RESTARTED))
        assertEquals(FinalGestureStatus.WAITING, holder.state.value.gesture.status)
        holder.onSample(sample(4000))
        assertFalse(holder.onSample(sample(6999)))
        assertTrue(holder.onSample(sample(7000)))
    }

    @Test fun unsupportedSampleStopsInputWithoutSuccess() {
        val holder = FinalOperationInputStateHolder(FinalChoice.RESET)
        assertFalse(holder.onSample(sample(1000, validity = SensorSample.Validity.UNSUPPORTED)))
        holder.start(1000)
        assertFalse(holder.state.value.supported)
        assertFalse(holder.state.value.started)
        assertFalse(holder.onSample(sample(5000)))
    }

    @Test fun releaseRequiresUprightTargetRotation() {
        val holder = FinalOperationInputStateHolder(FinalChoice.RELEASE)
        holder.start(1000)
        holder.onSample(sample(1000, faceDown = false, rotation = null))
        assertEquals(FinalGestureStatus.WAITING, holder.state.value.gesture.status)
        holder.onSample(sample(2000, faceDown = false, rotation = 90f))
        assertFalse(holder.onSample(sample(4999, faceDown = false, rotation = 90f)))
        assertTrue(holder.onSample(sample(5000, faceDown = false, rotation = 90f)))
    }

    @Test fun sealCannotCompleteWithoutEyeInputProducer() {
        val holder = FinalOperationInputStateHolder(FinalChoice.SEAL)
        assertFalse(holder.state.value.supported)
        holder.start(1000)
        assertFalse(holder.onSample(sample(1000)))
        assertFalse(holder.onSample(sample(4000)))
        assertFalse(holder.state.value.started)
    }
}
