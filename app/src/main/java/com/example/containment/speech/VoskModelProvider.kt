package com.example.containment.speech

import android.content.Context
import kotlinx.coroutines.suspendCancellableCoroutine
import org.vosk.Model
import org.vosk.android.StorageService
import kotlin.coroutines.resume

/**
 * Thread-safe provider caching the Vosk offline speech model for the process.
 */
object VoskModelProvider {
    @Volatile
    private var cachedModel: Model? = null

    /**
     * Unpacks and loads the Vosk model from assets ("model-en-us").
     * Caches the Model for the process. Never throws.
     */
    suspend fun load(context: Context): Result<Model> {
        cachedModel?.let { return Result.success(it) }

        return try {
            suspendCancellableCoroutine { continuation ->
                StorageService.unpack(
                    context.applicationContext,
                    "model-en-us",
                    "model",
                    { model ->
                        cachedModel = model
                        if (continuation.isActive) {
                            continuation.resume(Result.success(model))
                        }
                    },
                    { exception ->
                        if (continuation.isActive) {
                            continuation.resume(Result.failure(exception))
                        }
                    }
                )
            }
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }
}
