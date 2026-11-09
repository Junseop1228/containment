package com.example.containment.story

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

interface ProgressStorage {
    suspend fun readData(): ProgressData?
    suspend fun writeData(data: ProgressData)
    suspend fun clear()
}

class DataStoreProgressStorage(
    private val dataStore: DataStore<Preferences>,
) : ProgressStorage {
    companion object {
        val KEY_VERSION = intPreferencesKey("schema_version")
        val KEY_TUTORIAL_COMPLETED = booleanPreferencesKey("tutorial_completed")
        val KEY_P1_COMPLETED = booleanPreferencesKey("p1_completed")
        val KEY_FIRST_RECORD_VIEWED = booleanPreferencesKey("first_record_viewed")
        val KEY_PENDING_MESSAGES = stringPreferencesKey("pending_messages")

        // Legacy key detection from unreleased WIP stage
        val KEY_LEGACY_JSON = stringPreferencesKey("progress_data")
    }

    override suspend fun readData(): ProgressData? {
        val prefs = dataStore.data.first()

        // Detect legacy JSON format from unreleased WIP iteration
        if (prefs.contains(KEY_LEGACY_JSON)) {
            throw LegacyDataFormatException(
                "Legacy JSON progress_data key detected from unreleased WIP stage; please reset via New Game",
            )
        }

        if (!prefs.contains(KEY_VERSION) &&
            !prefs.contains(KEY_TUTORIAL_COMPLETED) &&
            !prefs.contains(KEY_P1_COMPLETED) &&
            !prefs.contains(KEY_FIRST_RECORD_VIEWED) &&
            !prefs.contains(KEY_PENDING_MESSAGES)
        ) {
            return null // Fresh run
        }

        val version = prefs[KEY_VERSION] ?: ProgressData.SCHEMA_VERSION
        val tutorial = prefs[KEY_TUTORIAL_COMPLETED] ?: false
        val p1 = prefs[KEY_P1_COMPLETED] ?: false
        val record = prefs[KEY_FIRST_RECORD_VIEWED] ?: false
        val pendingRaw = prefs[KEY_PENDING_MESSAGES]
        val pending = ProgressData.parsePendingMessages(pendingRaw)

        return ProgressData(
            version = version,
            tutorialCompleted = tutorial,
            p1Completed = p1,
            firstRecordViewed = record,
            pendingMessages = pending,
        )
    }

    override suspend fun writeData(data: ProgressData) {
        dataStore.edit { prefs ->
            // Clear legacy key if present during write
            prefs.remove(KEY_LEGACY_JSON)

            prefs[KEY_VERSION] = data.version
            prefs[KEY_TUTORIAL_COMPLETED] = data.tutorialCompleted
            prefs[KEY_P1_COMPLETED] = data.p1Completed
            prefs[KEY_FIRST_RECORD_VIEWED] = data.firstRecordViewed
            prefs[KEY_PENDING_MESSAGES] = ProgressData.serializePendingMessages(data.pendingMessages)
        }
    }

    override suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_LEGACY_JSON)
            prefs.remove(KEY_VERSION)
            prefs.remove(KEY_TUTORIAL_COMPLETED)
            prefs.remove(KEY_P1_COMPLETED)
            prefs.remove(KEY_FIRST_RECORD_VIEWED)
            prefs.remove(KEY_PENDING_MESSAGES)
        }
    }
}
