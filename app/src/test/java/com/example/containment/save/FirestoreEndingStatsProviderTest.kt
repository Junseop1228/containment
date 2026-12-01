package com.example.containment.save

import com.example.containment.story.EndingId
import com.example.containment.story.EndingStatsFeedResult
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FirestoreEndingStatsProviderTest {
    private val fixture = checkNotNull(javaClass.getResource("/ending-stats-v1-synthetic.json")).readText()

    @Test
    fun consumesPublishedDocumentWithNativeIntegerFields() = runBlocking {
        val result = FirestoreEndingStatsProvider { JSONObject(fixture).fields() }.load()
            as EndingStatsFeedResult.Available

        assertEquals(2L, result.endingPlayerCounts.getValue(EndingId.CLEAN_SLATE))
        assertEquals(3L, result.endingPlayerCounts.values.sum())
    }

    @Test
    fun distinguishesMissingDocumentFromPublishedEmptyAggregate() = runBlocking {
        assertSame(EndingStatsFeedResult.Unavailable, FirestoreEndingStatsProvider { null }.load())

        val empty = JSONObject(fixture).apply {
            put("users_with_clear", 0)
            put("total_completed_runs", 0)
            put("total_ending_discoveries", 0)
            for (key in listOf("completed_runs_by_ending", "ending_player_counts", "confirmed_save_ending_player_counts")) {
                val counts = getJSONObject(key)
                EndingId.entries.forEach { counts.put(it.name, 0) }
            }
        }
        assertSame(EndingStatsFeedResult.NoDiscoveries, FirestoreEndingStatsProvider { empty.fields() }.load())
    }

    @Test
    fun rejectsMalformedAndNonAggregateFields() = runBlocking {
        val fields = JSONObject(fixture).fields()
        for (invalid in listOf(fields + ("registered_users" to "3"), fields + ("user_id" to "private"))) {
            assertSame(EndingStatsFeedResult.Failed, FirestoreEndingStatsProvider { invalid }.load())
        }
    }

    @Test
    fun networkAndPermissionErrorsReturnSafeFailure() = runBlocking {
        for (error in listOf(IOException("Network unavailable"), SecurityException("Permission denied"))) {
            assertSame(EndingStatsFeedResult.Failed, FirestoreEndingStatsProvider { throw error }.load())
        }
    }

    private fun JSONObject.fields(): Map<String, Any?> = keys().asSequence().associateWith { key ->
        val value = get(key)
        if (value is JSONObject) value.fields() else value
    }
}
