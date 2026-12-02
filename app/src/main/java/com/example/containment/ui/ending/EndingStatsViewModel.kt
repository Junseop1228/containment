package com.example.containment.ui.ending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.save.FirestoreEndingStatsProvider
import com.example.containment.story.EndingId
import com.example.containment.story.EndingStatsFeedResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EndingStatsViewModel internal constructor(
    private val externalScope: CoroutineScope? = null,
    private val providerFetcher: (suspend (FirestoreEndingStatsProvider) -> EndingStatsFeedResult)? = null,
) : ViewModel() {

    constructor() : this(externalScope = null, providerFetcher = null)

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _feedResult = MutableStateFlow<EndingStatsFeedResult?>(null)
    val feedResult: StateFlow<EndingStatsFeedResult?> = _feedResult.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var loadJob: Job? = null
    private var currentAccountUid: String? = null
    private var requestGeneration = 0L

    /**
     * Binds or updates the current account context. If account UID or dev session changes,
     * cancels active fetch and clears cached results.
     */
    fun updateAccountContext(uid: String?, isDevSession: Boolean) {
        val effectiveUid = if (isDevSession) null else uid
        if (currentAccountUid != effectiveUid) {
            currentAccountUid = effectiveUid
            requestGeneration++
            loadJob?.cancel()
            loadJob = null
            _feedResult.value = null
            _isLoading.value = false
        }
    }

    /**
     * Cancels any active loading job without clearing previously completed cached result.
     * Used when leaving the ending screen to prevent background task leaks.
     */
    fun cancelActiveFetch() {
        if (loadJob?.isActive == true) {
            requestGeneration++
            loadJob?.cancel()
            loadJob = null
            _isLoading.value = false
        }
    }

    /**
     * Loads stats if not already loaded or loading for the current account context.
     */
    fun loadStatsIfNeeded(
        provider: FirestoreEndingStatsProvider?,
        uid: String?,
        isDevSession: Boolean,
    ) {
        updateAccountContext(uid, isDevSession)
        val reqUid = if (isDevSession) null else uid
        if (reqUid == null || provider == null) return

        if (_feedResult.value is EndingStatsFeedResult.Available ||
            _feedResult.value is EndingStatsFeedResult.NoDiscoveries ||
            _feedResult.value is EndingStatsFeedResult.Unavailable
        ) {
            return
        }

        fetchInternal(provider, reqUid)
    }

    /**
     * Forces a retry load for the current account context.
     */
    fun retryStats(
        provider: FirestoreEndingStatsProvider?,
        uid: String?,
        isDevSession: Boolean,
    ) {
        updateAccountContext(uid, isDevSession)
        val reqUid = if (isDevSession) null else uid
        if (reqUid == null || provider == null) return

        fetchInternal(provider, reqUid)
    }

    private fun fetchInternal(provider: FirestoreEndingStatsProvider, reqUid: String) {
        if (loadJob?.isActive == true) return

        val reqGen = ++requestGeneration
        _isLoading.value = true
        loadJob = scope.launch {
            try {
                val result = if (providerFetcher != null) {
                    providerFetcher.invoke(provider)
                } else {
                    provider.load()
                }
                if (currentAccountUid == reqUid && requestGeneration == reqGen) {
                    _feedResult.value = result
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (currentAccountUid == reqUid && requestGeneration == reqGen) {
                    _feedResult.value = EndingStatsFeedResult.Failed
                }
            } finally {
                if (currentAccountUid == reqUid && requestGeneration == reqGen) {
                    _isLoading.value = false
                }
            }
        }
    }

    /**
     * Calculates the UI EndingStatsState for a target ending given current state.
     * Accepts explicit feedResult and isLoading parameters to ensure Compose StateFlow observation.
     */
    fun statsStateFor(
        endingId: EndingId,
        isConnected: Boolean,
        result: EndingStatsFeedResult? = _feedResult.value,
        loading: Boolean = _isLoading.value,
    ): EndingStatsState {
        if (!isConnected || currentAccountUid == null) {
            return EndingStatsState.Unconnected
        }

        if (loading && result == null) {
            return EndingStatsState.Loading
        }

        return when (result) {
            null -> if (loading) EndingStatsState.Loading else EndingStatsState.Unconnected
            is EndingStatsFeedResult.Available -> EndingStatsCalculator.calculateStats(result.endingPlayerCounts, endingId)
            EndingStatsFeedResult.NoDiscoveries -> EndingStatsState.NoDiscoveries
            EndingStatsFeedResult.Unavailable -> EndingStatsState.Unavailable
            EndingStatsFeedResult.Failed -> EndingStatsState.Error("Unable to load statistics")
        }
    }
}
