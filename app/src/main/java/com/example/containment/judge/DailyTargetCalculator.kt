package com.example.containment.judge

import java.time.LocalDate

/**
 * Deterministic daily target temperature calculator.
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-10 and docs/tasks/C.md TASK-C5-01.
 */
object DailyTargetCalculator {

    /**
     * Calculates a deterministic target temperature in Celsius for a given [date] and [regionId].
     *
     * Formula:
     * 1. Seed = date.toEpochDay() xor regionId.hashCode().toLong()
     * 2. Mixed = SplitMix64 finalizer on seed:
     *    z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
     *    z = (z xor (z ushr 27)) * 0x94D049BB133111EBuL.toLong()
     *    mixed = z xor (z ushr 31)
     * 3. Target = minC + Math.floorMod(mixed, maxC - minC + 1)
     *
     * @param date Date for target calculation.
     * @param regionId Region identifier string.
     * @param minC Minimum target temperature in Celsius.
     * @param maxC Maximum target temperature in Celsius.
     * @return Target temperature integer within [minC, maxC].
     */
    fun targetFor(
        date: LocalDate,
        regionId: String = JudgeConfig.WEATHER_REGION_ID,
        minC: Int = JudgeConfig.WEATHER_TARGET_MIN_C,
        maxC: Int = JudgeConfig.WEATHER_TARGET_MAX_C
    ): Int {
        require(minC <= maxC) { "minC ($minC) must be <= maxC ($maxC)" }

        val seed = date.toEpochDay() xor regionId.hashCode().toLong()
        val mixed = splitMix64(seed)
        val range = maxC - minC + 1
        val offset = Math.floorMod(mixed, range)
        return minC + offset
    }

    private fun splitMix64(seed: Long): Long {
        var z = seed
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBuL.toLong()
        return z xor (z ushr 31)
    }
}
