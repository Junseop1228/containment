package com.example.containment.judge

/**
 * Configuration constants and thresholds for puzzle judgment.
 * All thresholds from spec docs/spec/c-sensor-judge.md.
 */
object JudgeConfig {

    /** Maximum allowed tilt angle magnitude in Float degrees (±30.0°). Spec: docs/spec/c-sensor-judge.md DEC-01 */
    const val P1_TILT_MAX_DEG: Float = 30.0f

    /** Moving-average window duration in Long milliseconds (0.5s = 500ms). Spec: docs/spec/c-sensor-judge.md DEC-01 */
    const val P1_MOVING_AVERAGE_WINDOW_MS: Long = 500L

    /** Required hold duration for each stage in Long milliseconds (1.5s = 1500ms). Spec: docs/spec/c-sensor-judge.md DEC-01 */
    const val P1_HOLD_DURATION_MS: Long = 1500L

    /** Per-stage tolerance angles in Float degrees (±5°, ±4°, ±3°). Spec: docs/spec/c-sensor-judge.md DEC-01 */
    val P1_STAGE_TOLERANCES_DEG: List<Float> = listOf(5.0f, 4.0f, 3.0f)

    /** Per-stage target tilt angles in Float degrees (+15°, -20°, +8°). Spec: docs/spec/c-sensor-judge.md DEC-01 */
    val P1_STAGE_TARGET_ANGLES_DEG: List<Float> = listOf(15.0f, -20.0f, 8.0f)

    /** Timeout duration without minimum error improvement before giving a direction hint (15s = 15000ms). Spec: docs/spec/c-sensor-judge.md DEC-01 */
    const val P1_HINT_TIMEOUT_MS: Long = 15000L

    init {
        require(P1_STAGE_TARGET_ANGLES_DEG.size == P1_STAGE_TOLERANCES_DEG.size) {
            "P1_STAGE_TARGET_ANGLES_DEG and P1_STAGE_TOLERANCES_DEG must have the same size."
        }
    }
}
