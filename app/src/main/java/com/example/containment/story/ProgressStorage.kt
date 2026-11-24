package com.example.containment.story

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first

/** One adapter for the existing Preferences file. No second DataStore is created. */
interface ProgressStorage {
    suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress
    /** A no-change serialized DataStore transaction also settles earlier cancelled writes. */
    suspend fun readCurrent(): RunProgress
    suspend fun writeData(data: RunProgress, expectedRevision: Long)
}

class ProgressStorageConflictException : IllegalStateException("Stored revision or format changed")

class DataStoreProgressStorage(
    private val dataStore: DataStore<Preferences>,
) : ProgressStorage {
    companion object {
        val KEY_VERSION = intPreferencesKey("schema_version")
        val KEY_PAYLOAD = byteArrayPreferencesKey("run_progress_payload")
        val KEY_TUTORIAL_COMPLETED = booleanPreferencesKey("tutorial_completed")
        val KEY_P1_COMPLETED = booleanPreferencesKey("p1_completed")
        val KEY_FIRST_RECORD_VIEWED = booleanPreferencesKey("first_record_viewed")
        val KEY_P2_COMPLETED = booleanPreferencesKey("p2_completed")
        val KEY_SECOND_RECORD_VIEWED = booleanPreferencesKey("second_record_viewed")
        val KEY_P3_COMPLETED = booleanPreferencesKey("p3_completed")
        val KEY_THIRD_RECORD_VIEWED = booleanPreferencesKey("third_record_viewed")
        val KEY_PENDING_MESSAGES = stringPreferencesKey("pending_messages")
        val KEY_LEGACY_JSON = stringPreferencesKey("progress_data")
        private val oldKeys = listOf(
            KEY_TUTORIAL_COMPLETED, KEY_P1_COMPLETED, KEY_FIRST_RECORD_VIEWED, KEY_PENDING_MESSAGES,
            KEY_P2_COMPLETED, KEY_SECOND_RECORD_VIEWED, KEY_P3_COMPLETED, KEY_THIRD_RECORD_VIEWED,
        )
    }

    private fun invalid(): Nothing = throw InvalidRunDataException(RunDataError.MALFORMED_FORMAT)

    /** Inspect actual values, including types, instead of silently coercing malformed Preferences. */
    private inline fun <reified T> Preferences.typed(key: Preferences.Key<T>): T? {
        val value = asMap().entries.firstOrNull { it.key.name == key.name }?.value ?: return null
        return value as? T ?: invalid()
    }

    private fun binary(prefs: Preferences): RunProgress? {
        if (prefs.asMap().keys.any { it.name == KEY_LEGACY_JSON.name }) {
            throw LegacyDataFormatException("Legacy JSON requires separate recovery; New Game cannot erase it")
        }
        val version = prefs.typed(KEY_VERSION)
        if (version != null && version !in 1..RunProgressData.SCHEMA_VERSION) {
            throw InvalidRunDataException(RunDataError.UNSUPPORTED_SCHEMA)
        }
        val payload = prefs.typed(KEY_PAYLOAD)
        val hasOld = oldKeys.any { key -> prefs.asMap().keys.any { it.name == key.name } }
        if (payload != null) {
            if (hasOld || version !in 2..RunProgressData.SCHEMA_VERSION) invalid()
            if (payload.size < 8) invalid()
            val internal = java.io.DataInputStream(java.io.ByteArrayInputStream(payload)).use {
                it.readInt()
                it.readInt()
            }
            if (internal != version) invalid()
            return RunProgressCodec.decode(payload)
        }
        if (version != null && version != 1) {
            throw InvalidRunDataException(RunDataError.UNSUPPORTED_SCHEMA)
        }
        return null
    }

    private fun legacy(prefs: Preferences): ProgressData {
        // Preserve raw order/duplicates; Mapping.fromV1 performs strict ID/duplicate checks.
        val raw = prefs.typed(KEY_PENDING_MESSAGES)
        val pending = if (raw == null || raw.isEmpty()) emptyList() else raw.split(',')
        return ProgressData(
            version = 1,
            tutorialCompleted = prefs.typed(KEY_TUTORIAL_COMPLETED) ?: false,
            p1Completed = prefs.typed(KEY_P1_COMPLETED) ?: false,
            firstRecordViewed = prefs.typed(KEY_FIRST_RECORD_VIEWED) ?: false,
            p2Completed = prefs.typed(KEY_P2_COMPLETED) ?: false,
            secondRecordViewed = prefs.typed(KEY_SECOND_RECORD_VIEWED) ?: false,
            p3Completed = prefs.typed(KEY_P3_COMPLETED) ?: false,
            thirdRecordViewed = prefs.typed(KEY_THIRD_RECORD_VIEWED) ?: false,
            pendingMessages = pending,
        )
    }

    override suspend fun loadOrMigrate(runId: String, localOwnerId: String): RunProgress =
        withContext(Dispatchers.IO) {
            var result: RunProgress? = null
            dataStore.edit { prefs ->
                val existing = binary(prefs)
                val run = existing ?: RunProgressMapping.fromV1(legacy(prefs), runId, localOwnerId)
                // No transaction changes are published if encoding/validation or disk writing fails.
                if (existing == null || prefs.typed(KEY_VERSION) != RunProgressData.SCHEMA_VERSION) {
                    prefs[KEY_PAYLOAD] = RunProgressCodec.encode(run)
                    prefs[KEY_VERSION] = RunProgressData.SCHEMA_VERSION
                    oldKeys.forEach { prefs.remove(it) }
                }
                result = run
            }
            result!!
        }

    /** Reads the guest snapshot without upgrading or creating the source file. */
    suspend fun inspect(runId: String, ownerId: String): RunProgress? {
        val prefs = dataStore.data.first()
        if (prefs.asMap().isEmpty()) return null
        return binary(prefs) ?: RunProgressMapping.fromV1(legacy(prefs), runId, ownerId)
    }

    suspend fun installIfEmpty(run: RunProgress) {
        val payload = RunProgressCodec.encode(run)
        dataStore.edit { prefs ->
            if (prefs.asMap().isNotEmpty()) {
                val existing = binary(prefs) ?: throw ProgressStorageConflictException()
                if (!RunProgressCodec.encode(existing).contentEquals(payload)) {
                    throw ProgressStorageConflictException()
                }
                return@edit
            }
            prefs[KEY_VERSION] = RunProgressData.SCHEMA_VERSION
            prefs[KEY_PAYLOAD] = payload
        }
    }

    override suspend fun readCurrent(): RunProgress = withContext(Dispatchers.IO) {
        var result: RunProgress? = null
        dataStore.edit { prefs ->
            result = binary(prefs) ?: throw ProgressStorageConflictException()
            if (prefs.typed(KEY_VERSION) != RunProgressData.SCHEMA_VERSION) {
                throw ProgressStorageConflictException()
            }
        }
        result!!
    }

    override suspend fun writeData(data: RunProgress, expectedRevision: Long) = withContext(Dispatchers.IO) {
        val bytes = RunProgressCodec.encode(data)
        dataStore.edit { prefs ->
            val current = binary(prefs) ?: throw ProgressStorageConflictException()
            if (prefs.typed(KEY_VERSION) != RunProgressData.SCHEMA_VERSION) {
                throw ProgressStorageConflictException()
            }
            val storedBytes = prefs.typed(KEY_PAYLOAD)!!
            if (storedBytes.contentEquals(bytes)) return@edit
            if (current.revision != expectedRevision || data.revision != expectedRevision + 1 ||
                current.owner != data.owner
            ) throw ProgressStorageConflictException()
            prefs[KEY_PAYLOAD] = bytes
            prefs[KEY_VERSION] = RunProgressData.SCHEMA_VERSION
        }
        Unit
    }
}
