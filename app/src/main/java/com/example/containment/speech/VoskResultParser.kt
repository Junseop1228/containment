package com.example.containment.speech

import org.json.JSONException
import org.json.JSONObject

/**
 * Pure Kotlin parser for Vosk speech recognition JSON output.
 */
object VoskResultParser {
    /**
     * Parses a Vosk JSON result string in either the
     * `{"alternatives": [{"text": ...}, ...]}` shape or the `{"text": ...}` shape.
     *
     * Orders hypotheses best first and drops blank strings.
     * Returns [SpeechRecognitionResult.NoSpeech] if no non-blank text remains.
     * Returns [SpeechRecognitionResult.Failed] on invalid JSON.
     */
    fun parse(json: String): SpeechRecognitionResult {
        return try {
            val jsonObject = JSONObject(json)
            val texts = mutableListOf<String>()

            if (jsonObject.has("alternatives")) {
                val alternativesArray = jsonObject.optJSONArray("alternatives")
                if (alternativesArray != null) {
                    for (i in 0 until alternativesArray.length()) {
                        val item = alternativesArray.optJSONObject(i)
                        val text = item?.optString("text")?.trim().orEmpty()
                        if (text.isNotBlank()) {
                            texts.add(text)
                        }
                    }
                }
            } else if (jsonObject.has("text")) {
                val text = jsonObject.optString("text").trim()
                if (text.isNotBlank()) {
                    texts.add(text)
                }
            }

            if (texts.isNotEmpty()) {
                SpeechRecognitionResult.Hypotheses(texts)
            } else {
                SpeechRecognitionResult.NoSpeech
            }
        } catch (e: JSONException) {
            SpeechRecognitionResult.Failed(e.message ?: "Invalid JSON")
        } catch (e: Exception) {
            SpeechRecognitionResult.Failed(e.message ?: "Invalid JSON")
        }
    }
}
