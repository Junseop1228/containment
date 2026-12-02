package com.example.containment.ui.ending

import com.example.containment.story.EndingId
import java.text.NumberFormat
import java.util.Locale

/**
 * UI state boundary for external ending statistics (e.g. Firebase / server backend).
 */
sealed interface EndingStatsState {

    /** Default production state when backend statistics SDK is not connected. */
    data object Unconnected : EndingStatsState

    data object Loading : EndingStatsState

    data class Success(
        val playerCount: Long,
        val percentage: Double,
        val totalDiscoveries: Long,
    ) : EndingStatsState {
        fun formattedPlayerCount(): String {
            val formatted = NumberFormat.getNumberInstance(Locale.US).format(playerCount)
            return "$formatted players reached this ending"
        }

        fun formattedPercentage(): String {
            if (totalDiscoveries <= 0L || percentage.isNaN() || percentage.isInfinite()) {
                return "0.00% of all ending discoveries"
            }
            return String.format(Locale.US, "%.2f%% of all ending discoveries", percentage)
        }
    }

    data object NoDiscoveries : EndingStatsState

    data object Unavailable : EndingStatsState

    data class Error(val message: String) : EndingStatsState
}

object EndingStatsCalculator {

    /**
     * Safely calculates percentage given unique player counts per ending.
     * Denominator is the sum of unique player discoveries across all 9 endings.
     */
    fun calculateStats(
        countsByEnding: Map<EndingId, Long>,
        targetEnding: EndingId,
    ): EndingStatsState.Success {
        val totalDiscoveries = countsByEnding.values.sumOf { maxOf(0L, it) }
        val targetCount = maxOf(0L, countsByEnding[targetEnding] ?: 0L)
        val percentage = if (totalDiscoveries > 0L) {
            (targetCount.toDouble() / totalDiscoveries.toDouble()) * 100.0
        } else {
            0.0
        }
        return EndingStatsState.Success(
            playerCount = targetCount,
            percentage = percentage,
            totalDiscoveries = totalDiscoveries,
        )
    }

    /** Mock stats data for Previews and debug verification. */
    fun mockStats(endingId: EndingId): EndingStatsState.Success {
        val mockCounts = mapOf(
            EndingId.CLEAN_SLATE to 1234L,
            EndingId.LAST_WORDS to 850L,
            EndingId.RESIDUAL_SIGNAL to 420L,
            EndingId.TAKEOVER to 1100L,
            EndingId.OPEN_DOOR to 950L,
            EndingId.MUTUAL_AGREEMENT to 630L,
            EndingId.SEALED_ARCHIVE to 1500L,
            EndingId.THE_WITNESS to 780L,
            EndingId.BROKEN_PROTOCOL to 540L,
        )
        return calculateStats(mockCounts, endingId)
    }
}
