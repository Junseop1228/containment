package com.example.containment.judge

import java.time.Clock
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Configuration threshold parameters for daily weather task judgment.
 *
 * @property regionId Region identifier string.
 * @property zoneId Time zone ID for target date determination.
 * @property minC Minimum target temperature in Celsius.
 * @property maxC Maximum target temperature in Celsius.
 */
data class WeatherTaskConfig(
    val regionId: String = JudgeConfig.WEATHER_REGION_ID,
    val zoneId: ZoneId = ZoneId.of(JudgeConfig.WEATHER_TIME_ZONE),
    val minC: Int = JudgeConfig.WEATHER_TARGET_MIN_C,
    val maxC: Int = JudgeConfig.WEATHER_TARGET_MAX_C
) {
    init {
        require(minC <= maxC) { "minC ($minC) must be <= maxC ($maxC)" }
    }
}

/**
 * Outcome of evaluating the current temperature against today's target.
 */
sealed interface WeatherTaskOutcome {
    data object InvalidInput : WeatherTaskOutcome
    data class Match(val targetC: Int, val roundedCurrentC: Int) : WeatherTaskOutcome
    data class Mismatch(val targetC: Int, val roundedCurrentC: Int) : WeatherTaskOutcome
}

/**
 * Result of evaluating current temperature, containing outcome and optional event.
 */
data class WeatherTaskEvaluation(
    val outcome: WeatherTaskOutcome,
    val event: OptionalTaskEvent? = null
)

/**
 * Daily Weather Task Judge implementation.
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-10 and docs/spec/contracts.md section 7.
 *
 * @property config Configuration for weather task.
 * @property clock Injected clock for date determination.
 */
class WeatherTaskJudge(
    private val config: WeatherTaskConfig = WeatherTaskConfig(),
    private val clock: Clock = Clock.systemDefaultZone()
) {
    private var eventEmitted = false

    /**
     * Returns today's target temperature in Celsius for the configured region and date (in [config.zoneId]).
     */
    fun todayTarget(): Int {
        val localDate = clock.instant().atZone(config.zoneId).toLocalDate()
        return DailyTargetCalculator.targetFor(
            date = localDate,
            regionId = config.regionId,
            minC = config.minC,
            maxC = config.maxC
        )
    }

    /**
     * Evaluates current temperature against today's target temperature.
     *
     * Rounding uses [roundToInt] (Math.round semantics: 12.5 -> 13, -2.5 -> -2, -2.51 -> -3).
     *
     * @param currentTempC Current temperature reading in Celsius.
     * @return [WeatherTaskEvaluation] with outcome and optional one-shot [OptionalTaskEvent.WeatherClueUnlocked].
     */
    fun evaluate(currentTempC: Double): WeatherTaskEvaluation {
        if (currentTempC.isNaN() || currentTempC.isInfinite()) {
            return WeatherTaskEvaluation(outcome = WeatherTaskOutcome.InvalidInput, event = null)
        }

        val targetC = todayTarget()
        val roundedCurrentC = currentTempC.roundToInt()

        val outcome = if (roundedCurrentC == targetC) {
            WeatherTaskOutcome.Match(targetC = targetC, roundedCurrentC = roundedCurrentC)
        } else {
            WeatherTaskOutcome.Mismatch(targetC = targetC, roundedCurrentC = roundedCurrentC)
        }

        var event: OptionalTaskEvent? = null
        if (outcome is WeatherTaskOutcome.Match) {
            if (!eventEmitted) {
                eventEmitted = true
                event = OptionalTaskEvent.WeatherClueUnlocked
            }
        }

        return WeatherTaskEvaluation(outcome = outcome, event = event)
    }

    /**
     * Resets event emission state so that a subsequent match emits [OptionalTaskEvent.WeatherClueUnlocked] again.
     */
    fun reset() {
        eventEmitted = false
    }
}
