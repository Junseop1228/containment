package com.example.containment.ui.screens.tasks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.containment.judge.WeatherTaskJudge
import com.example.containment.story.ProgressRepository
import com.example.containment.weather.AndroidNetworkStatusChecker
import com.example.containment.weather.DailyWeatherCheckScheduler
import com.example.containment.weather.DailyCheckStatus
import com.example.containment.weather.DailyWeatherCheckStatus
import com.example.containment.weather.HttpUrlConnectionTransport
import com.example.containment.weather.WeatherClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel managing [WeatherTaskStateHolder] lifecycle and dependencies.
 */
class WeatherTaskViewModel(
    application: Application,
    repository: ProgressRepository,
    runId: String
) : AndroidViewModel(application) {

    private val client = WeatherClient(
        networkStatusChecker = AndroidNetworkStatusChecker(application),
        httpTransport = HttpUrlConnectionTransport()
    )

    private val judge = WeatherTaskJudge()
    private val sink = RunProgressOptionalTaskSink(repository::execute, runId)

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

    private var currentWorkInfos: List<WorkInfo> = emptyList()

    init {
        observeWorkManagerStatus()
    }

    private fun observeWorkManagerStatus() {
        viewModelScope.launch {
            WorkManager.getInstance(getApplication())
                .getWorkInfosForUniqueWorkFlow(DailyWeatherCheckScheduler.WORK_NAME)
                .collect { workInfos ->
                    currentWorkInfos = workInfos
                    reevaluateDailyCheckStatus()
                }
        }
    }

    fun reevaluateDailyCheckStatus() {
        val notificationsAllowed = DailyWeatherCheckScheduler.areNotificationsAllowed(getApplication())
        _dailyCheckStatus.value = DailyWeatherCheckStatus.resolve(
            states = currentWorkInfos.map { it.state },
            notificationsAllowed = notificationsAllowed
        )
    }

    companion object {
        fun factory(
            application: Application,
            repository: ProgressRepository,
            runId: String
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return WeatherTaskViewModel(application, repository, runId) as T
            }
        }
    }
}
