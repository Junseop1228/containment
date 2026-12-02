package com.example.containment.speech

import android.content.Context
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import kotlin.coroutines.resume

/**
 * Vosk implementation of [SpeechRecognizerPort].
 */
class VoskSpeechRecognizer(
    private val context: Context
) : SpeechRecognizerPort {

    @Volatile
    private var activeService: SpeechService? = null
    @Volatile
    private var activeRecognizer: Recognizer? = null
    @Volatile
    private var activeContinuation: CancellableContinuation<SpeechRecognitionResult>? = null

    override suspend fun listenOnce(): SpeechRecognitionResult {
        val modelResult = VoskModelProvider.load(context)
        val model = modelResult.getOrElse {
            return SpeechRecognitionResult.Failed(it.message ?: "Failed to load speech model")
        }

        return try {
            suspendCancellableCoroutine { continuation ->
                activeContinuation = continuation
                var recognizer: Recognizer? = null
                var speechService: SpeechService? = null

                try {
                    val rec = Recognizer(model, 16000f).apply {
                        setMaxAlternatives(5)
                    }
                    recognizer = rec
                    activeRecognizer = rec

                    val service = SpeechService(rec, 16000f)
                    speechService = service
                    activeService = service

                    val listener = object : RecognitionListener {
                        override fun onPartialResult(hypothesis: String?) {
                            // Ignore intermediate partial results
                        }

                        override fun onResult(hypothesis: String?) {
                            if (hypothesis == null) return
                            val parsed = VoskResultParser.parse(hypothesis)
                            if (parsed is SpeechRecognitionResult.Hypotheses && continuation.isActive) {
                                continuation.resume(parsed)
                            }
                        }

                        override fun onFinalResult(hypothesis: String?) {
                            if (hypothesis == null) return
                            val parsed = VoskResultParser.parse(hypothesis)
                            if (continuation.isActive) {
                                continuation.resume(parsed)
                            }
                        }

                        override fun onError(exception: Exception?) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    SpeechRecognitionResult.Failed(
                                        exception?.message ?: "Recognition error"
                                    )
                                )
                            }
                        }

                        override fun onTimeout() {
                            if (continuation.isActive) {
                                continuation.resume(SpeechRecognitionResult.NoSpeech)
                            }
                        }
                    }

                    service.startListening(listener, 8000)

                } catch (e: Exception) {
                    if (continuation.isActive) {
                        continuation.resume(
                            SpeechRecognitionResult.Failed(e.message ?: "Failed to initialize recognizer")
                        )
                    }
                }

                continuation.invokeOnCancellation {
                    cleanup(speechService, recognizer)
                }
            }
        } finally {
            cleanup(activeService, activeRecognizer)
            activeService = null
            activeRecognizer = null
            activeContinuation = null
        }
    }

    override fun cancel() {
        activeContinuation?.cancel()
        cleanup(activeService, activeRecognizer)
        activeService = null
        activeRecognizer = null
        activeContinuation = null
    }

    private fun cleanup(service: SpeechService?, recognizer: Recognizer?) {
        try {
            service?.stop()
            service?.shutdown()
        } catch (_: Exception) {}
        try {
            recognizer?.close()
        } catch (_: Exception) {}
    }
}
