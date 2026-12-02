package com.example.containment.speech

/**
 * Port interface for offline speech recognition.
 */
interface SpeechRecognizerPort {
    /**
     * Performs a single-shot speech recognition listening pass.
     */
    suspend fun listenOnce(): SpeechRecognitionResult

    /**
     * Cancels any active speech recognition session.
     */
    fun cancel()
}
