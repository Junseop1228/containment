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
    private var activeSession: VoskListenSession? = null

    @Volatile
    private var activeContinuation: CancellableContinuation<SpeechRecognitionResult>? = null

    override suspend fun listenOnce(): SpeechRecognitionResult {
        val modelResult = VoskModelProvider.load(context)
        val model = modelResult.getOrElse {
            return SpeechRecognitionResult.Failed(it.message ?: "Failed to load speech model")
        }

        var sessionToRelease: VoskListenSession? = null

        return try {
            suspendCancellableCoroutine { continuation ->
                activeContinuation = continuation

                val recognizer: Recognizer = try {
                    Recognizer(model, 16000f).apply {
                        setMaxAlternatives(5)
                    }
                } catch (e: Exception) {
                    if (continuation.isActive) {
                        continuation.resume(
                            SpeechRecognitionResult.Failed(e.message ?: "Failed to create recognizer")
                        )
                    }
                    return@suspendCancellableCoroutine
                }

                val speechService: SpeechService = try {
                    SpeechService(recognizer, 16000f)
                } catch (e: Exception) {
                    try { recognizer.close() } catch (_: Exception) {}
                    if (continuation.isActive) {
                        continuation.resume(
                            SpeechRecognitionResult.Failed(e.message ?: "Failed to create speech service")
                        )
                    }
                    return@suspendCancellableCoroutine
                }

                val session = VoskListenSession(
                    readFinalResult = { recognizer.getFinalResult() },
                    releaseResources = {
                        try { speechService.stop() } catch (_: Exception) {}
                        try { speechService.shutdown() } catch (_: Exception) {}
                        try { recognizer.close() } catch (_: Exception) {}
                    }
                )
                activeSession = session
                sessionToRelease = session

                val listener = object : RecognitionListener {
                    override fun onPartialResult(hypothesis: String?) {
                        // Ignore intermediate partial results
                    }

                    override fun onResult(hypothesis: String?) {
                        val result = session.onResult(hypothesis)
                        if (result != null && continuation.isActive) {
                            continuation.resume(result)
                        }
                    }

                    override fun onFinalResult(hypothesis: String?) {
                        val result = session.onFinalResult(hypothesis)
                        if (result != null && continuation.isActive) {
                            continuation.resume(result)
                        }
                    }

                    override fun onError(exception: Exception?) {
                        val result = session.onError(exception)
                        if (continuation.isActive) {
                            continuation.resume(result)
                        }
                    }

                    override fun onTimeout() {
                        val result = session.onTimeout()
                        if (result != null && continuation.isActive) {
                            continuation.resume(result)
                        }
                    }
                }

                try {
                    speechService.startListening(listener, 8000)
                } catch (e: Exception) {
                    session.release()
                    if (continuation.isActive) {
                        continuation.resume(
                            SpeechRecognitionResult.Failed(e.message ?: "Failed to start listening")
                        )
                    }
                }

                continuation.invokeOnCancellation {
                    session.release()
                }
            }
        } finally {
            sessionToRelease?.release()
            activeSession = null
            activeContinuation = null
        }
    }

    override fun cancel() {
        activeContinuation?.cancel()
        activeSession?.release()
        activeSession = null
        activeContinuation = null
    }
}
