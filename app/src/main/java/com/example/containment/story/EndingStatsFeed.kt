package com.example.containment.story

import kotlinx.coroutines.CancellationException

sealed interface EndingStatsFeedResult {
    class Available internal constructor(
        val endingPlayerCounts: Map<EndingId, Long>,
    ) : EndingStatsFeedResult

    data object NoDiscoveries : EndingStatsFeedResult
    data object Unavailable : EndingStatsFeedResult
    data object Failed : EndingStatsFeedResult
}

/** Reads an aggregate-only payload supplied by the app's publication transport. */
class EndingStatsFeed(private val fetchAggregate: suspend () -> String?) {
    suspend fun load(): EndingStatsFeedResult {
        val aggregate = try {
            val payload = fetchAggregate() ?: return EndingStatsFeedResult.Unavailable
            EndingStatsAggregate.parse(payload)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return EndingStatsFeedResult.Failed
        }

        return if (aggregate.hasDiscoveries) {
            EndingStatsFeedResult.Available(aggregate.endingPlayerCounts)
        } else {
            EndingStatsFeedResult.NoDiscoveries
        }
    }
}
