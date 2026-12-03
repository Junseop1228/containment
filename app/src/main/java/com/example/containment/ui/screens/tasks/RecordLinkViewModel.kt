package com.example.containment.ui.screens.tasks

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.qr.FirestorePublicProfileLookup
import com.example.containment.qr.QrCodeMatrix
import com.example.containment.qr.QrPayload
import com.example.containment.qr.toBitmap
import com.example.containment.story.ProgressRepository

class RecordLinkViewModel(
    application: Application,
    repository: ProgressRepository,
    runId: String,
    sink: OptionalTaskEventSink,
    selfUid: String?
) : AndroidViewModel(application) {

    private val currentRunProgress = repository.runProgress.value
    private val alreadyLinked = currentRunProgress?.currentFacts?.runId == runId &&
            currentRunProgress.currentFacts.evidence.otherRecordLinked

    val stateHolder = RecordLinkStateHolder(
        lookup = FirestorePublicProfileLookup(),
        sink = sink,
        selfUid = selfUid,
        alreadyLinked = alreadyLinked,
        scope = viewModelScope
    )

    val state = stateHolder.state

    val ownQr: Bitmap? = if (selfUid != null && QrPayload.isValidUid(selfUid)) {
        try {
            QrCodeMatrix.encode(QrPayload.encode(selfUid), 512).toBitmap(Color.BLACK, Color.WHITE)
        } catch (_: Exception) {
            null
        }
    } else {
        null
    }

    companion object {
        fun factory(
            application: Application,
            repository: ProgressRepository,
            runId: String,
            sink: OptionalTaskEventSink,
            selfUid: String?
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RecordLinkViewModel(application, repository, runId, sink, selfUid) as T
            }
        }
    }
}
