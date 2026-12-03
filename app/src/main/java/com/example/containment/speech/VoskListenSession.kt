package com.example.containment.speech

import java.util.concurrent.atomic.AtomicBoolean

internal class VoskListenSession(
    private val readFinalResult: () -> String,
    private val releaseResources: () -> Unit
) {
    private val released = AtomicBoolean(false)

    val isReleased: Boolean
        get() = released.get()

    fun release() {
        if (released.compareAndSet(false, true)) {
            releaseResources()
        }
    }

    fun onResult(json: String?): SpeechRecognitionResult? {
        if (json == null) return null
        val parsed = VoskResultParser.parse(json)
        return if (parsed is SpeechRecognitionResult.Hypotheses) parsed else null
    }

    fun onFinalResult(json: String?): SpeechRecognitionResult? {
        if (json == null) return SpeechRecognitionResult.NoSpeech
        return VoskResultParser.parse(json)
    }

    fun onTimeout(): SpeechRecognitionResult? {
        if (isReleased) return null
        return try {
            val finalJson = readFinalResult()
            val parsed = VoskResultParser.parse(finalJson)
            if (parsed is SpeechRecognitionResult.Hypotheses) {
                parsed
            } else {
                SpeechRecognitionResult.NoSpeech
            }
        } catch (_: Exception) {
            SpeechRecognitionResult.NoSpeech
        }
    }

    fun onError(e: Exception?): SpeechRecognitionResult {
        return SpeechRecognitionResult.Failed(e?.message ?: "Recognition error")
    }
}
