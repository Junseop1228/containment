package com.example.containment.ui.screens.tasks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.containment.judge.WeatherTaskJudge
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.story.ProgressRepository
import com.example.containment.weather.AndroidNetworkStatusChecker
import com.example.containment.weather.HttpUrlConnectionTransport
import com.example.containment.weather.WeatherClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Session status for daily weather background check enablement.
 */
sealed interface DailyCheckStatus {
    data object NotScheduled : DailyCheckStatus
    data object EnabledNotificationsAllowed : DailyCheckStatus
    data object EnabledNotificationsBlocked : DailyCheckStatus
}

/**
 * ViewModel managing [WeatherTaskStateHolder] lifecycle and dependencies.
 */
class WeatherTaskViewModel(
    application: Application,
    repository: ProgressRepository,
    runId: String,
    sink: OptionalTaskEventSink,
) : AndroidViewModel(application) {

    private val client = WeatherClient(
        networkStatusChecker = AndroidNetworkStatusChecker(application),
        httpTransport = HttpUrlConnectionTransport()
    )

    private val judge = WeatherTaskJudge()

    private val currentRunProgress = repository.runProgress.value
    private val alreadyCompleted = currentRunProgress?.currentFacts?.runId == runId &&
            currentRunProgress.currentFacts.evidence.weatherClue

    val stateHolder = WeatherTaskStateHolder(
        fetchTemperature = { client.fetchCurrentTemperature() },
        judge = judge,
        sink = sink,
        alreadyCompleted = alreadyCompleted,
        scope = viewModelScope
    )

    val state = stateHolder.state

    private val _dailyCheckStatus = MutableStateFlow<DailyCheckStatus>(DailyCheckStatus.NotScheduled)
    val dailyCheckStatus: StateFlow<DailyCheckStatus> = _dailyCheckStatus.asStateFlow()

    fun updateDailyCheckStatus(status: DailyCheckStatus) {
        _dailyCheckStatus.value = status
    }

    companion object {
        fun factory(
            application: Application,
            repository: ProgressRepository,
            runId: String,
            sink: OptionalTaskEventSink,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WeatherTaskViewModel(application, repository, runId, sink) as T
            }
        }
    }
}
