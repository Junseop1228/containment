package com.example.containment.judge

/**
 * Progress and completion status for hold duration judgment.
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-01 and docs/spec/contracts.md section 4.
 *
 * @property progress Float progress from 0.0 to 1.0.
 * @property completed True if hold requirement is satisfied.
 */
data class HoldProgress(
    val progress: Float,
    val completed: Boolean
)

/**
 * Generic hold duration judge component.
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-01 (target hold duration) and docs/spec/contracts.md section 4.
 *
 * Boundary Rule:
 * Completion occurs when elapsed held time `heldMs = timestampMs - startTimeMs` >= `holdDurationMs` (inclusive lower bound).
 * Note: docs/spec/c-sensor-judge.md DEC-01 specifies hold duration (e.g. 1.5s) without defining an exact boundary condition (>= vs >),
 * so `>=` is explicitly chosen and documented here.
 *
 * State Machine:
 * 1. NOT_HOLDING: Not inside target range (or after reset). `startTimeMs = null`, `completed = false`.
 *    - On `update(inTarget = true, timestampMs)`: Transitions to HOLDING, sets `startTimeMs = timestampMs`.
 *    - On `update(inTarget = false, timestampMs)`: Stays in NOT_HOLDING (`progress = 0.0f`, `completed = false`).
 * 2. HOLDING: Inside target range with running hold timer.
 *    - On `update(inTarget = true, timestampMs)` when `timestampMs - startTimeMs >= holdDurationMs`: Transitions to COMPLETED (`progress = 1.0f`, `completed = true`).
 *    - On `update(inTarget = true, timestampMs)` when `timestampMs - startTimeMs < holdDurationMs`: Stays in HOLDING (calculates `progress`).
 *    - On `update(inTarget = false, timestampMs)`: Transitions to NOT_HOLDING (resets timer, `progress = 0.0f`, `completed = false`).
 * 3. COMPLETED: Hold duration satisfied.
 *    - On any `update(...)`: Stays in COMPLETED (`progress = 1.0f`, `completed = true`) until `reset()` is called.
 * 4. RESET:
 *    - `reset()` from any state transitions to NOT_HOLDING (`startTimeMs = null`, `completed = false`).
 *
 * @property holdDurationMs Required hold duration in milliseconds.
 */
class HoldJudge(private val holdDurationMs: Long) {

    private var startTimeMs: Long? = null
    private var isCompleted: Boolean = false

    /**
     * Updates hold judge with target presence and timestamp.
     *
     * @param inTarget True if current sensor value is within target.
     * @param timestampMs Monotonic timestamp in milliseconds.
     * @return [HoldProgress] containing current progress (0..1) and completion status.
     */
    fun update(inTarget: Boolean, timestampMs: Long): HoldProgress {
        if (isCompleted) {
            return HoldProgress(progress = 1.0f, completed = true)
        }

        if (!inTarget) {
            startTimeMs = null
            return HoldProgress(progress = 0.0f, completed = false)
        }

        val start = startTimeMs ?: timestampMs.also { startTimeMs = it }
        val elapsedMs = timestampMs - start

        if (holdDurationMs <= 0L || elapsedMs >= holdDurationMs) {
            isCompleted = true
            return HoldProgress(progress = 1.0f, completed = true)
        }

        val progress = (elapsedMs.toFloat() / holdDurationMs.toFloat()).coerceIn(0.0f, 1.0f)
        return HoldProgress(progress = progress, completed = false)
    }

    /**
     * Resets the hold judge, discarding any running timer or completion state.
     */
    fun reset() {
        startTimeMs = null
        isCompleted = false
    }
}
