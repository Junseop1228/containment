package com.example.containment.ui

import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class P4ResultAnimationTest {
    @Test fun restoredVoiceAssetIsSelfContainedAndSettlesToAVisibleFinalFrame() {
        val json = JSONObject(File("src/main/assets/lottie/p4_voice_restored.json").readText())
        assertEquals(3.0, (json.getDouble("op") - json.getDouble("ip")) / json.getDouble("fr"), 0.001)
        assertEquals(0, json.getJSONArray("assets").length())
        val layers = json.getJSONArray("layers")
        val bars = (0 until layers.length()).map { layers.getJSONObject(it) }
            .filter { it.getString("nm").startsWith("Restored / voice bar") }
        assertEquals(36, bars.size)
        bars.forEach { bar ->
            assertEquals(4, bar.getInt("ty"))
            val scale = bar.getJSONObject("ks").getJSONObject("s").getJSONArray("k")
            val settled = scale.getJSONObject(scale.length() - 2)
            val last = scale.getJSONObject(scale.length() - 1)
            assertEquals(63, settled.getInt("t"))
            assertEquals(settled.getJSONArray("s").toString(), last.getJSONArray("s").toString())
            assertNotEquals(scale.getJSONObject(0).getJSONArray("s").toString(), last.getJSONArray("s").toString())
            assertEquals(100, last.getJSONArray("s").getInt(1))
            val opacity = bar.getJSONObject("ks").getJSONObject("o").getJSONArray("k")
            assertEquals(100, opacity.getJSONObject(opacity.length() - 1).getJSONArray("s").getInt(0))
        }
    }
}
