package com.example.containment.speech

/**
 * Sealed result type returned by [SpeechRecognizerPort].
 */
sealed interface SpeechRecognitionResult {
    /**
     * Successfully recognized speech hypotheses, ordered by highest confidence first.
     * Guaranteed to be non-empty and contain non-blank strings.
     */
    data class Hypotheses(val texts: List<String>) : SpeechRecognitionResult

    /**
     * No speech was detected during the listening window.
     */
    data object NoSpeech : SpeechRecognitionResult

    /**
     * An error occurred during speech recognition.
     */
    data class Failed(val message: String) : SpeechRecognitionResult
}
