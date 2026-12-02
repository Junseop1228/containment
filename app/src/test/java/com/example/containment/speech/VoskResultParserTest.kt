package com.example.containment.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoskResultParserTest {

    @Test
    fun `alternatives shape parses list and keeps order`() {
        val json = """
            {
                "alternatives": [
                    {"text": "remember our days", "confidence": 0.95},
                    {"text": "remember days", "confidence": 0.80},
                    {"text": "  "}
                ]
            }
        """.trimIndent()

        val result = VoskResultParser.parse(json)
        assertTrue(result is SpeechRecognitionResult.Hypotheses)
        val hypotheses = result as SpeechRecognitionResult.Hypotheses
        assertEquals(listOf("remember our days", "remember days"), hypotheses.texts)
    }

    @Test
    fun `text-only shape works`() {
        val json = """
            {
                "text": "remember our days"
            }
        """.trimIndent()

        val result = VoskResultParser.parse(json)
        assertTrue(result is SpeechRecognitionResult.Hypotheses)
        val hypotheses = result as SpeechRecognitionResult.Hypotheses
        assertEquals(listOf("remember our days"), hypotheses.texts)
    }

    @Test
    fun `all-blank input gives NoSpeech`() {
        val jsonEmptyText = """{"text": "   "}"""
        val jsonEmptyAlternatives = """{"alternatives": [{"text": ""}, {"text": " \t "}]}"""
        val jsonEmptyObj = "{}"

        assertEquals(SpeechRecognitionResult.NoSpeech, VoskResultParser.parse(jsonEmptyText))
        assertEquals(SpeechRecognitionResult.NoSpeech, VoskResultParser.parse(jsonEmptyAlternatives))
        assertEquals(SpeechRecognitionResult.NoSpeech, VoskResultParser.parse(jsonEmptyObj))
    }

    @Test
    fun `invalid json returns Failed`() {
        val result = VoskResultParser.parse("not a valid json")
        assertTrue(result is SpeechRecognitionResult.Failed)
    }
}
