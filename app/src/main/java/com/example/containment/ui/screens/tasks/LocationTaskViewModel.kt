package com.example.containment.ui.screens.tasks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.containment.judge.LocationTaskJudge
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.location.AndroidLocationPermissionChecker
import com.example.containment.location.AndroidLocationSettingsChecker
import com.example.containment.location.AndroidLocationSource
import com.example.containment.location.AndroidPlayServicesAvailabilityChecker
import com.example.containment.location.LocationFetcher
import com.example.containment.story.ProgressRepository

/**
 * ViewModel managing [LocationTaskStateHolder] lifecycle and dependencies.
 */
class LocationTaskViewModel(
    application: Application,
    repository: ProgressRepository,
    runId: String,
    sink: OptionalTaskEventSink,
) : AndroidViewModel(application) {

    private val fetcher = LocationFetcher(
        playServicesChecker = AndroidPlayServicesAvailabilityChecker(application),
        permissionChecker = AndroidLocationPermissionChecker(application),
        settingsChecker = AndroidLocationSettingsChecker(application),
        locationSource = AndroidLocationSource(application)
    )

    private val judge = LocationTaskJudge()

    private val currentRunProgress = repository.runProgress.value
    private val alreadyCompleted = currentRunProgress?.currentFacts?.runId == runId &&
            currentRunProgress.currentFacts.evidence.locationTaskCompleted

    val stateHolder = LocationTaskStateHolder(
        fetchLocation = { fetcher.fetch() },
        judge = judge,
        sink = sink,
        alreadyCompleted = alreadyCompleted,
        scope = viewModelScope
    )

    val state = stateHolder.state
    val mapReading = stateHolder.mapReading

    companion object {
        fun factory(
            application: Application,
            repository: ProgressRepository,
            runId: String,
            sink: OptionalTaskEventSink,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LocationTaskViewModel(application, repository, runId, sink) as T
            }
        }
    }
}
