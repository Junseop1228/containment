package com.example.containment.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoskListenSessionTest {

    @Test
    fun releaseCalledMultipleTimesRunsReleaseResourcesOnlyOnce() {
        var releaseCount = 0
        val session = VoskListenSession(
            readFinalResult = { "" },
            releaseResources = { releaseCount++ }
        )

        session.release()
        session.release()
        session.release()

        assertEquals(1, releaseCount)
        assertTrue(session.isReleased)
    }

    @Test
    fun onTimeoutWithHypothesisReturnsHypothesesAndCallsReadFinalResultOnce() {
        var readCount = 0
        val session = VoskListenSession(
            readFinalResult = {
                readCount++
                """{"text":"remember our days"}"""
            },
            releaseResources = {}
        )

        val result = session.onTimeout()

        assertEquals(1, readCount)
        assertTrue(result is SpeechRecognitionResult.Hypotheses)
        assertEquals(listOf("remember our days"), (result as SpeechRecognitionResult.Hypotheses).texts)
    }

    @Test
    fun onTimeoutWithEmptyTextReturnsNoSpeech() {
        var readCount = 0
        val session = VoskListenSession(
            readFinalResult = {
                readCount++
                """{"text":""}"""
            },
            releaseResources = {}
        )

        val result = session.onTimeout()

        assertEquals(1, readCount)
        assertEquals(SpeechRecognitionResult.NoSpeech, result)
    }

    @Test
    fun onTimeoutWhenReadFinalResultThrowsReturnsNoSpeech() {
        var readCount = 0
        val session = VoskListenSession(
            readFinalResult = {
                readCount++
                throw IllegalStateException("Engine closed")
            },
            releaseResources = {}
        )

        val result = session.onTimeout()

        assertEquals(1, readCount)
        assertEquals(SpeechRecognitionResult.NoSpeech, result)
    }

    @Test
    fun onTimeoutAfterReleaseReturnsNullAndDoesNotCallReadFinalResult() {
        var readCount = 0
        val session = VoskListenSession(
            readFinalResult = {
                readCount++
                """{"text":"remember our days"}"""
            },
            releaseResources = {}
        )

        session.release()
        val result = session.onTimeout()

        assertEquals(0, readCount)
        assertNull(result)
    }

    @Test
    fun onResultReturnsNullForBlankTextAndHypothesesForNonBlankText() {
        val session = VoskListenSession(
            readFinalResult = { "" },
            releaseResources = {}
        )

        val blankResult = session.onResult("""{"text":""}""")
        assertNull(blankResult)

        val validResult = session.onResult("""{"text":"remember our days"}""")
        assertTrue(validResult is SpeechRecognitionResult.Hypotheses)
        assertEquals(listOf("remember our days"), (validResult as SpeechRecognitionResult.Hypotheses).texts)
    }

    @Test
    fun onFinalResultWithNullJsonReturnsNoSpeech() {
        val session = VoskListenSession(
            readFinalResult = { "" },
            releaseResources = {}
        )

        val result = session.onFinalResult(null)
        assertEquals(SpeechRecognitionResult.NoSpeech, result)
    }
}
