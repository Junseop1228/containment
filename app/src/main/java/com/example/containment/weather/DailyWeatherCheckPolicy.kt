package com.example.containment.weather

import com.example.containment.judge.WeatherTaskJudge
import com.example.containment.judge.WeatherTaskOutcome

/**
 * Decision outcome for the daily background weather check.
 */
sealed interface DailyCheckDecision {
    data class Notify(val targetC: Int, val currentC: Int) : DailyCheckDecision
    data object Silent : DailyCheckDecision
    data object Retry : DailyCheckDecision
}

/**
 * Pure Kotlin decision policy for daily background weather checks.
 */
object DailyWeatherCheckPolicy {

    /**
     * Evaluates weather fetch result against today's target to produce a [DailyCheckDecision].
     *
     * @param result Fresh weather fetch result.
     * @param judge Weather task judge to evaluate temperature.
     * @return [DailyCheckDecision] determining background notification action.
     */
    fun decide(result: WeatherFetchResult, judge: WeatherTaskJudge): DailyCheckDecision {
        return when (result) {
            is WeatherFetchResult.NoNetwork, is WeatherFetchResult.Timeout -> DailyCheckDecision.Retry
            is WeatherFetchResult.HttpError, is WeatherFetchResult.ParseError -> DailyCheckDecision.Silent
            is WeatherFetchResult.Success -> {
                val eval = judge.evaluate(result.temperatureC)
                when (val outcome = eval.outcome) {
                    is WeatherTaskOutcome.Match -> DailyCheckDecision.Notify(
                        targetC = outcome.targetC,
                        currentC = outcome.roundedCurrentC
                    )
                    is WeatherTaskOutcome.Mismatch, is WeatherTaskOutcome.InvalidInput -> DailyCheckDecision.Silent
                }
            }
        }
    }
}
