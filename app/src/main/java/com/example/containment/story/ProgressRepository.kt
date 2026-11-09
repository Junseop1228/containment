package com.example.containment.story

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * Controller for game progress state, event processing, and local storage.
 *
 * Enforces sequential execution via a Mutex across load, dispatch, acknowledge,
 * retry, and New Game reset. Ensures previous pending save tasks never overwrite
 * a newer New Game state.
 */
class ProgressRepository(
    private val storage: ProgressStorage,
    private val store: ProgressStore = ProgressStore(),
) {
    private val mutex = Mutex()

    private val _initializationState =
        MutableStateFlow<InitializationState>(InitializationState.Loading)
    val initializationState: StateFlow<InitializationState> =
        _initializationState.asStateFlow()

    private val _saveStatus = MutableStateFlow<SaveStatus>(SaveStatus.Idle)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus.asStateFlow()

    val snapshot: StateFlow<ProgressSnapshot> = store.state

    suspend fun loadInitialData(): InitializationState = mutex.withLock {
        if (_initializationState.value is InitializationState.Ready ||
            _initializationState.value is InitializationState.RecoveredFromCorruption
        ) {
            return@withLock _initializationState.value
        }

        _initializationState.value = InitializationState.Loading
        try {
            val data = storage.readData()
            if (data == null) {
                val freshSnapshot = ProgressSnapshot()
                store.resetTo(freshSnapshot)
                storage.writeData(ProgressData.fromSnapshot(freshSnapshot))
                val state = InitializationState.Ready(freshSnapshot)
                _initializationState.value = state
                _saveStatus.value = SaveStatus.Saved
                return@withLock state
            }

            val restoredSnapshot = data.toSnapshot()
            store.resetTo(restoredSnapshot)
            val state = InitializationState.Ready(restoredSnapshot)
            _initializationState.value = state
            _saveStatus.value = SaveStatus.Saved
            return@withLock state
        } catch (e: UnsupportedSchemaVersionException) {
            val state = InitializationState.Error(e)
            _initializationState.value = state
            _saveStatus.value = SaveStatus.SaveFailed(e)
            return@withLock state
        } catch (e: InvalidProgressDataException) {
            val state = InitializationState.Error(e)
            _initializationState.value = state
            _saveStatus.value = SaveStatus.SaveFailed(e)
            return@withLock state
        } catch (e: LegacyDataFormatException) {
            val state = InitializationState.Error(e)
            _initializationState.value = state
            _saveStatus.value = SaveStatus.SaveFailed(e)
            return@withLock state
        } catch (e: IOException) {
            val state = InitializationState.Error(e)
            _initializationState.value = state
            _saveStatus.value = SaveStatus.SaveFailed(e)
            return@withLock state
        } catch (e: Exception) {
            val state = InitializationState.Error(e)
            _initializationState.value = state
            _saveStatus.value = SaveStatus.SaveFailed(e)
            return@withLock state
        }
    }

    suspend fun dispatch(event: ProgressEvent): ProgressEventResult = mutex.withLock {
        if (!isReady()) {
            return@withLock ProgressEventResult.Rejected(
                ProgressEventResult.Prerequisite.NOT_INITIALIZED,
            )
        }

        val result = store.dispatch(event)
        if (result is ProgressEventResult.Applied) {
            performSave(store.state.value)
        }
        return@withLock result
    }

    suspend fun acknowledgeMessage(messageId: MessageId): Boolean = mutex.withLock {
        if (!isReady()) return@withLock false

        val changed = store.acknowledgeMessage(messageId)
        if (changed) {
            performSave(store.state.value)
        }
        return@withLock changed
    }

    suspend fun resetNewGame(): ProgressResetResult = mutex.withLock {
        if (!canReset()) return@withLock ProgressResetResult.NotInitialized

        _saveStatus.value = SaveStatus.Saving
        val freshSnapshot = ProgressSnapshot()
        val data = ProgressData.fromSnapshot(freshSnapshot)
        try {
            storage.writeData(data)
            store.resetTo(freshSnapshot)
            _initializationState.value = InitializationState.Ready(freshSnapshot)
            _saveStatus.value = SaveStatus.Saved
            return@withLock ProgressResetResult.Success
        } catch (e: Exception) {
            _saveStatus.value = SaveStatus.SaveFailed(e)
            return@withLock ProgressResetResult.DiskFailed(e)
        }
    }

    suspend fun retryLastSave(): Boolean = mutex.withLock {
        if (!isReady()) return@withLock false
        if (_saveStatus.value !is SaveStatus.SaveFailed) return@withLock false

        return@withLock performSave(store.state.value)
    }

    private suspend fun performSave(snapshot: ProgressSnapshot): Boolean {
        _saveStatus.value = SaveStatus.Saving
        val data = ProgressData.fromSnapshot(snapshot)
        return try {
            storage.writeData(data)
            _saveStatus.value = SaveStatus.Saved
            true
        } catch (e: Exception) {
            _saveStatus.value = SaveStatus.SaveFailed(e)
            false
        }
    }

    private fun isReady(): Boolean {
        val current = _initializationState.value
        return current is InitializationState.Ready ||
            current is InitializationState.RecoveredFromCorruption
    }

    private fun canReset(): Boolean {
        val current = _initializationState.value
        return current is InitializationState.Ready ||
            current is InitializationState.RecoveredFromCorruption ||
            current is InitializationState.Error
    }
}
