package com.example.containment.story

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class EndingStatsFeedTest {
    private val fixture = checkNotNull(javaClass.getResource("/ending-stats-v1-synthetic.json")).readText()

    @Test
    fun exposesValidatedUniquePlayerCounts() = runBlocking {
        val result = EndingStatsFeed { fixture }.load() as EndingStatsFeedResult.Available

        assertEquals(EndingId.entries.toSet(), result.endingPlayerCounts.keys)
        assertEquals(2L, result.endingPlayerCounts.getValue(EndingId.CLEAN_SLATE))
        assertEquals(3L, result.endingPlayerCounts.values.sum())
    }

    @Test
    fun validEmptyAggregateHasNoDiscoveries() = runBlocking {
        val empty = JSONObject(fixture).apply {
            put("users_with_clear", 0)
            put("total_completed_runs", 0)
            put("total_ending_discoveries", 0)
            for (key in listOf("completed_runs_by_ending", "ending_player_counts", "confirmed_save_ending_player_counts")) {
                val counts = getJSONObject(key)
                EndingId.entries.forEach { counts.put(it.name, 0) }
            }
        }

        assertSame(EndingStatsFeedResult.NoDiscoveries, EndingStatsFeed { empty.toString() }.load())
    }

    @Test
    fun rejectsInvalidResponseWithoutReturningItsContents() = runBlocking {
        assertSame(
            EndingStatsFeedResult.Failed,
            EndingStatsFeed { JSONObject(fixture).put("schema_version", 2).toString() }.load(),
        )
    }

    @Test
    fun hidesTransportFailureAndAllowsRetry() = runBlocking {
        var attempts = 0
        val feed = EndingStatsFeed {
            if (++attempts == 1) throw IOException("Transport error details")
            fixture
        }

        assertSame(EndingStatsFeedResult.Failed, feed.load())
        assertEquals(2L, (feed.load() as EndingStatsFeedResult.Available).endingPlayerCounts[EndingId.CLEAN_SLATE])
    }

    @Test
    fun propagatesCancellation() {
        val cancellation = CancellationException("Ending screen closed")
        val thrown = assertThrows(CancellationException::class.java) {
            runBlocking { EndingStatsFeed { throw cancellation }.load() }
        }
        assertSame(cancellation, thrown)
    }
}
