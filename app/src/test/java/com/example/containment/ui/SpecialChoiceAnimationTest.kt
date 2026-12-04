package com.example.containment.ui

import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SpecialChoiceAnimationTest {
    @Test fun dedicatedAnimationsAreSevenSecondsAndSelfContained() {
        val themes = mapOf("special_leave_trace" to "Weather /", "special_mutual_terms" to "Map /",
            "special_external_evidence" to "Evidence /")
        val content = themes.map { (name, theme) ->
            val file = File("src/main/assets/lottie/$name.json")
            val json = JSONObject(file.readText())
            val seconds = (json.getDouble("op") - json.getDouble("ip")) / json.getDouble("fr")
            assertEquals(7.0, seconds, 0.001)
            assertEquals(0, json.getJSONArray("assets").length())
            val layers = json.getJSONArray("layers")
            assertTrue(layers.length() > 2)
            for (index in 0 until layers.length()) {
                val layer = layers.getJSONObject(index)
                assertTrue(layer.getString("nm").startsWith(theme))
                assertEquals(4, layer.getInt("ty"))
            }
            file.readText()
        }
        assertEquals(3, content.toSet().size)
    }
}
