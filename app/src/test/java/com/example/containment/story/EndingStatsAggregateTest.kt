package com.example.containment.story

import com.example.containment.ui.ending.EndingStatsCalculator
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class EndingStatsAggregateTest {
    private val fixture = checkNotNull(javaClass.getResource("/ending-stats-v1-synthetic.json")).readText()

    @Test
    fun parsesJavaScriptAggregateWithAllNineEndings() {
        val aggregate = EndingStatsAggregate.parse(fixture)
        assertEquals(1, aggregate.schemaVersion)
        assertEquals(Instant.parse("2026-11-30T00:00:00Z"), aggregate.generatedAt)
        assertEquals(3L, aggregate.registeredUsers)
        assertEquals(1L, aggregate.usersWithConfirmedSave)
        assertEquals(2L, aggregate.usersWithoutConfirmedSave)
        assertEquals(2L, aggregate.usersWithClear)
        val keys = EndingId.entries.toSet()
        assertEquals(9, keys.size)
        assertEquals(keys, aggregate.completedRunsByEnding.keys)
        assertEquals(keys, aggregate.endingPlayerCounts.keys)
        assertEquals(keys, aggregate.confirmedSaveEndingPlayerCounts.keys)
        assertTrue(aggregate.hasDiscoveries)
    }

    @Test
    fun repeatedRunsStayDistinctFromPlayersInExistingCalculator() {
        val aggregate = EndingStatsAggregate.parse(fixture)
        assertEquals(4L, aggregate.totalCompletedRuns)
        assertEquals(3L, aggregate.completedRunsByEnding.getValue(EndingId.CLEAN_SLATE))
        val stats = EndingStatsCalculator.calculateStats(aggregate.endingPlayerCounts, EndingId.CLEAN_SLATE)
        assertEquals(2L, stats.playerCount)
        assertEquals(3L, stats.totalDiscoveries)
        assertEquals(3L, aggregate.totalEndingDiscoveries)
        assertEquals(200.0 / 3, stats.percentage, 0.000001)
    }

    @Test
    fun preservesHistoricalDiscoveriesWithoutConfirmedSave() {
        val aggregate = EndingStatsAggregate.parse(fixture)
        assertEquals(2L, aggregate.endingPlayerCounts.getValue(EndingId.CLEAN_SLATE))
        assertEquals(1L, aggregate.confirmedSaveEndingPlayerCounts.getValue(EndingId.CLEAN_SLATE))
    }

    @Test
    fun validatedMapsAreImmutable() {
        val aggregate = EndingStatsAggregate.parse(fixture)
        for (map in listOf(aggregate.completedRunsByEnding, aggregate.endingPlayerCounts,
            aggregate.confirmedSaveEndingPlayerCounts)) {
            assertThrows(UnsupportedOperationException::class.java) {
                (map as MutableMap)[EndingId.CLEAN_SLATE] = 0L
            }
        }
    }

    @Test
    fun emptyPopulationHasNoDiscoveries() {
        val aggregate = EndingStatsAggregate.parse(noDiscoveries(0).toString())
        assertEquals(0L, aggregate.registeredUsers)
        assertFalse(aggregate.hasDiscoveries)
    }

    @Test
    fun registeredAccountsWithoutDiscoveriesHaveNoData() {
        val aggregate = EndingStatsAggregate.parse(noDiscoveries(2).toString())
        assertEquals(2L, aggregate.registeredUsers)
        assertEquals(0L, aggregate.totalEndingDiscoveries)
        assertFalse(aggregate.hasDiscoveries)
    }

    @Test
    fun rejectsUnsupportedSchema() {
        reject { put("schema_version", 2) }
    }

    @Test
    fun rejectsMissingRequiredFields() {
        for (key in JSONObject(fixture).keys()) reject { remove(key) }
    }

    @Test
    fun rejectsInvalidOrNonUtcTimestamps() {
        for (value in listOf("private-text", "2026-02-30T00:00:00Z", "2026-11-30T04:00:00+04:00")) {
            val failure = reject { put("generated_at", value) }
            assertFalse(failure.message.orEmpty().contains(value))
        }
    }

    @Test
    fun rejectsMissingOrUnknownEndingKeysInEveryMap() {
        for (map in ENDING_MAPS) {
            reject { getJSONObject(map).remove("CLEAN_SLATE") }
            val failure = reject {
                getJSONObject(map).apply {
                    remove("CLEAN_SLATE")
                    put("private-unknown-ending", 2)
                }
            }
            assertFalse(failure.message.orEmpty().contains("private-unknown-ending"))
        }
    }

    @Test
    fun rejectsNegativeFractionalStringAndNullCounts() {
        for (value in listOf(-1, 1.5, "2", JSONObject.NULL)) {
            reject { put("registered_users", value) }
            for (map in ENDING_MAPS) reject { getJSONObject(map).put("CLEAN_SLATE", value) }
        }
        rejectPayload(fixture.replace("\"registered_users\": 3", "\"registered_users\": 3.0"))
    }

    @Test
    fun rejectsOverflowingCountAndEndingSum() {
        rejectPayload(fixture.replace("\"registered_users\": 3", "\"registered_users\": 9223372036854775808"))
        reject {
            put("total_completed_runs", Long.MAX_VALUE)
            getJSONObject("completed_runs_by_ending").put("CLEAN_SLATE", Long.MAX_VALUE)
        }
    }

    @Test
    fun rejectsInconsistentPopulationAndClearedUsers() {
        reject { put("registered_users", 4) }
        reject { put("users_with_clear", 0) }
        reject { put("users_with_clear", 1) }
        reject { put("users_with_clear", 4) }
        rejectPayload(noDiscoveries(2).put("users_with_clear", 1).toString())
    }

    @Test
    fun rejectsInconsistentRunAndDiscoveryTotals() {
        reject { put("total_completed_runs", 5) }
        reject { put("total_ending_discoveries", 4) }
        reject {
            put("total_ending_discoveries", 0)
            getJSONObject("ending_player_counts").apply {
                put("CLEAN_SLATE", 0)
                put("LAST_WORDS", 0)
            }
        }
    }

    @Test
    fun rejectsEndingsWithoutMatchingRunsOrPlayers() {
        reject {
            getJSONObject("completed_runs_by_ending").put("TAKEOVER", 1)
            put("total_completed_runs", 5)
        }
        reject {
            getJSONObject("completed_runs_by_ending").put("CLEAN_SLATE", 1)
            put("total_completed_runs", 2)
        }
    }

    @Test
    fun rejectsCountsOutsideConfirmedAndUnconfirmedPopulations() {
        reject { getJSONObject("confirmed_save_ending_player_counts").put("CLEAN_SLATE", 2) }
        reject { getJSONObject("confirmed_save_ending_player_counts").put("TAKEOVER", 1) }
        reject {
            put("users_with_confirmed_save", 2)
            put("users_without_confirmed_save", 1)
            getJSONObject("confirmed_save_ending_player_counts").put("CLEAN_SLATE", 0)
        }
    }

    @Test
    fun rejectsMalformedJsonWithoutLeakingPayloadOrCause() {
        val failure = rejectPayload("{ private-payload")
        assertFalse(failure.message.orEmpty().contains("private-payload"))
        assertNull(failure.cause)
        rejectPayload(fixture + "{}")
        rejectPayload("[]")
    }

    @Test
    fun rejectsLenientJsonSyntaxAndDuplicateKeys() {
        for (value in listOf("+3", "03", "0x3", "3e0")) {
            rejectPayload(fixture.replace("\"registered_users\": 3", "\"registered_users\": $value"))
        }
        rejectPayload(fixture.replace("\"registered_users\": 3", "registered_users: 3"))
        rejectPayload(fixture.replace("\"registered_users\": 3", "\"registered_users\": 3, \"registered_users\": 3"))
        rejectPayload(fixture.replace("\"CLEAN_SLATE\": 3", "\"CLEAN_SLATE\": 3, \"CLEAN_SLATE\": 3"))
    }

    private fun reject(edit: JSONObject.() -> Unit) =
        rejectPayload(JSONObject(fixture).apply(edit).toString())

    private fun rejectPayload(payload: String): EndingStatsAggregate.ValidationException =
        assertThrows(EndingStatsAggregate.ValidationException::class.java) {
            EndingStatsAggregate.parse(payload)
        }

    private fun noDiscoveries(registered: Long) = JSONObject(fixture).apply {
        put("registered_users", registered)
        put("users_with_confirmed_save", 0)
        put("users_without_confirmed_save", registered)
        put("users_with_clear", 0)
        put("total_completed_runs", 0)
        put("total_ending_discoveries", 0)
        for (map in ENDING_MAPS) {
            getJSONObject(map).apply { EndingId.entries.forEach { put(it.name, 0) } }
        }
    }

    private companion object {
        val ENDING_MAPS = listOf(
            "completed_runs_by_ending",
            "ending_player_counts",
            "confirmed_save_ending_player_counts",
        )
    }
}
