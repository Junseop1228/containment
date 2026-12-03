package com.example.containment.ui

import com.example.containment.ui.screens.apps.audioTime
import com.example.containment.ui.screens.apps.sampleRecordings
import org.junit.Assert.*
import org.junit.Test

class SampleRecordingsTest {
    @Test fun existingStoryRecordingIdsRemainAvailable() {
        assertEquals(listOf("rec_01", "rec_02", "rec_03"), sampleRecordings.map { it.id })
        assertEquals(3, sampleRecordings.map { it.audioResource }.distinct().size)
    }

    @Test fun catalogDescribesTheBundledPcmSamples() {
        assertTrue(sampleRecordings.all { it.title.endsWith(".wav") })
        assertEquals(listOf("00:12", "00:10", "00:14"), sampleRecordings.map { it.duration })
    }

    @Test fun playerClockUsesElapsedMinutesAndSeconds() {
        assertEquals("00:00", audioTime(-10))
        assertEquals("01:05", audioTime(65_999))
    }
}
