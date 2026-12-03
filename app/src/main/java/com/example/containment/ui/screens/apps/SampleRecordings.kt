package com.example.containment.ui.screens.apps

import androidx.annotation.RawRes
import com.example.containment.R

data class RecordingItem(
    val id: String,
    val title: String,
    val durationSeconds: Int,
    val date: String,
    @param:RawRes val audioResource: Int,
) {
    val duration: String get() = "%02d:%02d".format(durationSeconds / 60, durationSeconds % 60)
}

val sampleRecordings = listOf(
    RecordingItem("rec_01", "Transmission_Signal_07.wav", 12, "Nov 3, 2024", R.raw.transmission_signal),
    RecordingItem("rec_02", "System_Diagnostic_Backup.wav", 10, "Nov 2, 2024", R.raw.system_diagnostic),
    RecordingItem("rec_03", "Unknown_Interference_Log.wav", 14, "Nov 1, 2024", R.raw.unknown_interference),
)
