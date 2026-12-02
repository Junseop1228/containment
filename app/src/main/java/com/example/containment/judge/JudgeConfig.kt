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

    /** Minimum valid linear acceleration peak for tutorial shake in m/s² (10.0 m/s²). Spec: docs/spec/c-sensor-judge.md DEC-02 */
    const val SHAKE_MIN_ACCEL: Float = 10.0f

    /** Maximum valid linear acceleration peak before excessive warning in m/s² (25.0 m/s²). Spec: docs/spec/c-sensor-judge.md DEC-02 */
    const val SHAKE_MAX_ACCEL: Float = 25.0f

    /** Refractory window duration after a valid shake peak in ms (400ms). Spec: docs/spec/c-sensor-judge.md DEC-02 */
    const val SHAKE_REFRACTORY_WINDOW_MS: Long = 400L

    /** Stillness threshold for linear acceleration in m/s² (1.0 m/s²). Spec: docs/spec/c-sensor-judge.md DEC-02 */
    const val SHAKE_STILLNESS_THRESHOLD_MS2: Float = 1.0f

    /** Required stillness hold duration after shake count reached in ms (2000ms). Spec: docs/spec/c-sensor-judge.md DEC-02 */
    const val SHAKE_STILLNESS_DURATION_MS: Long = 2000L

    /** Required shake count for tutorial completion (8 shakes). Adjustable for tutorial tuning per DEC-02. Spec: docs/spec/c-sensor-judge.md DEC-02 */
    const val SHAKE_TARGET_COUNT: Int = 8

    /** Target latitude for location task (Frontier Hall 1F, measured on site 2026-11-24). Spec: docs/spec/c-sensor-judge.md DEC-09 */
    const val LOCATION_TARGET_LATITUDE: Double = 37.631549

    /** Target longitude for location task (Frontier Hall 1F, measured on site 2026-11-24). Spec: docs/spec/c-sensor-judge.md DEC-09 */
    const val LOCATION_TARGET_LONGITUDE: Double = 127.076039

    /** Target radius in meters (60.0m placeholder). TODO(user): tune with on-device accuracy readings from TASK-C4-03. Spec: docs/spec/c-sensor-judge.md DEC-09 */
    const val LOCATION_RADIUS_METERS: Double = 60.0

    /** Maximum acceptable accuracy radius in meters (50.0f placeholder). TODO(user): tune with on-device accuracy readings from TASK-C4-03. Spec: docs/spec/c-sensor-judge.md DEC-09 */
    const val LOCATION_MAX_ACCURACY_METERS: Float = 50.0f

    /** Timeout duration for one-shot location fetch in ms (15s = 15000ms). Spec: docs/spec/c-sensor-judge.md DEC-09 */
    const val LOCATION_FETCH_TIMEOUT_MS: Long = 15000L

    /** Maximum allowed age for a cached location fix in ms (10s = 10000ms). Spec: docs/spec/c-sensor-judge.md DEC-09 */
    const val LOCATION_MAX_AGE_MS: Long = 10000L

    /** Default region ID for daily weather task ("SEOUL"). Spec: docs/spec/c-sensor-judge.md DEC-10 */
    const val WEATHER_REGION_ID: String = "SEOUL"

    /** Time zone for daily weather task target date calculation ("Asia/Seoul"). Spec: docs/spec/c-sensor-judge.md DEC-10 */
    const val WEATHER_TIME_ZONE: String = "Asia/Seoul"

    /** Minimum target temperature in Celsius for Nov-Dec (-2°C). Adjustable. Spec: docs/spec/c-sensor-judge.md DEC-10 */
    const val WEATHER_TARGET_MIN_C: Int = -2

    /** Maximum target temperature in Celsius for Nov-Dec (8°C). Adjustable. Spec: docs/spec/c-sensor-judge.md DEC-10 */
    const val WEATHER_TARGET_MAX_C: Int = 8

    /** Max lux threshold to trigger DARK state for P3 light puzzle (30.0f). TODO(user): tune on real device. Spec: P3 darkroom */
    const val P3_DARK_MAX_LUX: Float = 30.0f
    /** Min lux threshold to trigger LIGHT state for P3 light puzzle (50.0f). TODO(user): tune on real device. Spec: P3 darkroom */
    const val P3_LIGHT_MIN_LUX: Float = 50.0f
    /** Hysteresis margin in lux to prevent boundary jitter (10.0f). TODO(user): tune on real device. Spec: P3 darkroom */
    const val P3_HYSTERESIS_MARGIN_LUX: Float = 10.0f
    /** Required hold duration for clue exposure capture in ms (1000ms = 1.0s). Spec: P3 darkroom */
    const val P3_HOLD_DURATION_MS: Long = 1000L
    /** Moving average window for light sensor in ms (300ms). Spec: P3 darkroom */
    const val P3_MOVING_AVERAGE_WINDOW_MS: Long = 300L

    /** Required hold duration for final operation gesture in ms (3000ms = 3.0s). Spec: docs/spec/c-sensor-judge.md DEC-05 */
    const val FINAL_HOLD_DURATION_MS: Long = 3000L

    /** Tick interval for feedback vibration during final operation gesture hold in ms (1000ms = 1.0s). Spec: docs/spec/c-sensor-judge.md DEC-05 */
    const val FINAL_TICK_INTERVAL_MS: Long = 1000L

    /** Target rotation angle for RELEASE final operation gesture in degrees (+90.0f). TODO(user): confirm clockwise sign on device (PostureMath sign is provisional). Spec: docs/spec/c-sensor-judge.md DEC-05 */
    const val FINAL_RELEASE_TARGET_DEG: Float = 90.0f

    /** Angle tolerance for RELEASE gesture in degrees (±10.0f). Spec: docs/spec/c-sensor-judge.md DEC-05 */
    const val FINAL_RELEASE_TOLERANCE_DEG: Float = 10.0f

    /** Maximum eye-open probability threshold for SEAL gesture eyes-closed detection (0.2f). Spec: docs/spec/c-sensor-judge.md DEC-05 */
    const val FINAL_SEAL_EYE_CLOSED_MAX_PROB: Float = 0.2f

    /** Target answer phrase for P4 voice restoration ("remember our days"). TODO(user): confirm final phrase with the P3 wording. Spec: docs/spec/c-sensor-judge.md DEC-04 */
    const val P4_ANSWER_PHRASE: String = "remember our days"

    /** Minimum similarity score threshold for P4 answer match (0.85). Spec: docs/spec/c-sensor-judge.md DEC-04 */
    const val P4_MATCH_THRESHOLD: Double = 0.85

    /** Minimum similarity score threshold for P4 answer close ("almost") match (0.65). Spec: docs/spec/c-sensor-judge.md DEC-04 */
    const val P4_CLOSE_THRESHOLD: Double = 0.65

    init {
        require(P1_STAGE_TARGET_ANGLES_DEG.size == P1_STAGE_TOLERANCES_DEG.size) {
            "P1_STAGE_TARGET_ANGLES_DEG and P1_STAGE_TOLERANCES_DEG must have the same size."
        }
    }
}
