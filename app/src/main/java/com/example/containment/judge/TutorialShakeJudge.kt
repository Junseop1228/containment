package com.example.containment.judge

/**
 * Tutorial Shake Judge implementation.
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-02, DEC-06 and docs/spec/contracts.md sections 2, 3, & 4.
 *
 * ### State Machine Specification:
 * - **IDLE (Uninitialized / Unstarted)**:
 *   - Status maps to [JudgeState.Status.IDLE].
 *   - Initial state before [start] is called. `currentStage = 1`, `totalStages = JudgeConfig.SHAKE_TARGET_COUNT`, `progress = 0.0f`, `warning = NONE`.
 *   - Samples arriving before [start] are ignored, keeping status [JudgeState.Status.IDLE].
 *   - Exception: [SensorSample.Validity.UNSUPPORTED] transitions state to [JudgeState.Status.UNSUPPORTED] even before [start] is called (DEC-06).
 *   - Transition -> `IN_PROGRESS` on first valid sample ([SensorSample.Validity.OK] or [SensorSample.Validity.RESTARTED]) after [start] is called.
 *
 * - **IN_PROGRESS**:
 *   - Status maps to [JudgeState.Status.IN_PROGRESS].
 *   - Shake count is accumulating (`0 <= shakeCount < SHAKE_TARGET_COUNT`).
 *   - A 400 ms refractory window opens on the first sample where `linearAccel >= 10.0 m/s²`.
 *   - Peaks between 10.0 and 25.0 m/s² increment `shakeCount` by 1 at window end.
 *   - Peaks > 25.0 m/s² set [JudgeState.Warning.OVERSHAKE] without incrementing or decrementing `shakeCount`.
 *   - `currentStage` represents `shakeCount + 1` (1-based, capped at `SHAKE_TARGET_COUNT`).
 *   - `progress` represents `shakeCount / SHAKE_TARGET_COUNT`.
 *   - Stillness before reaching `SHAKE_TARGET_COUNT` does NOT count toward completion.
 *   - Transition -> `HOLDING_STILLNESS` when `shakeCount` reaches `SHAKE_TARGET_COUNT`.
 *
 * - **HOLDING_STILLNESS**:
 *   - Status maps to [JudgeState.Status.HOLDING].
 *   - Shake count has reached `SHAKE_TARGET_COUNT`. Stillness (`linearAccel < 1.0 m/s²`) is monitored for 2000 ms using [HoldJudge].
 *   - `progress` represents stillness hold progress (0.0 to 1.0).
 *   - Transition -> `SUCCESS` when 2000 ms stillness hold completes.
 *   - Transition -> `IN_PROGRESS` if motion resumes (`linearAccel >= 1.0 m/s²`), maintaining `shakeCount = SHAKE_TARGET_COUNT` and `progress = 1.0f` (0 completed hold).
 *
 * - **SUCCESS**:
 *   - Status maps to [JudgeState.Status.SUCCESS].
 *   - Shake count and 2000 ms stillness hold completed.
 *   - Emits [JudgeEvent.TutorialShakeDone] **exactly once**.
 *   - All subsequent samples are ignored until [reset] is called.
 *
 * - **UNSUPPORTED**:
 *   - Status maps to [JudgeState.Status.UNSUPPORTED].
 *   - Returned when sensor sample validity is [SensorSample.Validity.UNSUPPORTED]. Resets active windows and timers.
 *
 * - **RESET**:
 *   - [reset] returns judge to unstarted `IDLE` state, clears shake count, refractory window, stillness hold timer, warning, and timestamp floor.
 *
 * ### Assumptions:
 * - **Peak Detection Assumption**: A 400 ms refractory window opens on the first sample with `linearAccel >= 10.0 m/s²`. The maximum `linearAccel` observed within `[windowStart, windowStart + 400 ms)` is evaluated when a sample at or after `windowStart + 400 ms` arrives. Peak <= 25.0 m/s² increments count by 1; peak > 25.0 m/s² sets [JudgeState.Warning.OVERSHAKE] without changing the count.
 */
class TutorialShakeJudge {

    private val targetCount: Int = JudgeConfig.SHAKE_TARGET_COUNT
    private val stillnessHoldJudge = HoldJudge(JudgeConfig.SHAKE_STILLNESS_DURATION_MS)

    private var _isStarted: Boolean = false

    /**
     * Whether [start] has been called for this judge instance.
     */
    val isStarted: Boolean get() = _isStarted

    private var shakeCount: Int = 0
    private var isSolved: Boolean = false
    private var solvedEventEmitted: Boolean = false
    private var lastProcessedTimestampMs: Long? = null

    private var windowStartMs: Long? = null
    private var windowMaxAccel: Float = 0.0f
    private var currentWarning: JudgeState.Warning = JudgeState.Warning.NONE

    private var lastEmittedState: JudgeState = JudgeState(
        status = JudgeState.Status.IDLE,
        currentStage = 1,
        totalStages = targetCount,
        progress = 0.0f,
        hint = JudgeState.Hint.NONE,
        warning = JudgeState.Warning.NONE
    )

    /**
     * Starts evaluating sensor samples for tutorial shake.
     * Idempotent: subsequent calls while started have no effect and do not reset count or timers.
     */
    fun start() {
        if (_isStarted) return
        _isStarted = true
        resetWindow()
        stillnessHoldJudge.reset()
    }

    /**
     * Evaluates a sensor sample and returns the updated [JudgeResult].
     *
     * @param sample Monotonic sensor sample.
     * @return [JudgeResult] containing updated UI state and optional one-shot event.
     */
    fun onSample(sample: SensorSample): JudgeResult {
        if (isSolved) {
            return JudgeResult(state = lastEmittedState, event = null)
        }

        if (sample.validity == SensorSample.Validity.UNSUPPORTED) {
            resetWindow()
            stillnessHoldJudge.reset()
            lastProcessedTimestampMs = maxOf(lastProcessedTimestampMs ?: Long.MIN_VALUE, sample.timestampMs)
            val state = JudgeState(
                status = JudgeState.Status.UNSUPPORTED,
                currentStage = (shakeCount + 1).coerceAtMost(targetCount),
                totalStages = targetCount,
                progress = calculateProgress(),
                hint = JudgeState.Hint.NONE,
                warning = JudgeState.Warning.NONE
            )
            lastEmittedState = state
            return JudgeResult(state = state, event = null)
        }

        if (!_isStarted) {
            // Ignore samples before start() is called, keeping status IDLE
            lastProcessedTimestampMs = maxOf(lastProcessedTimestampMs ?: Long.MIN_VALUE, sample.timestampMs)
            return JudgeResult(state = lastEmittedState, event = null)
        }

        // Stale timestamp check: ignore samples older than the timestamp floor
        val lastTs = lastProcessedTimestampMs
        if (lastTs != null && sample.timestampMs < lastTs) {
            return JudgeResult(state = lastEmittedState, event = null)
        }

        if (sample.validity == SensorSample.Validity.RESTARTED) {
            resetWindow()
            stillnessHoldJudge.reset()
            currentWarning = JudgeState.Warning.NONE
            lastProcessedTimestampMs = maxOf(lastProcessedTimestampMs ?: Long.MIN_VALUE, sample.timestampMs)
            val state = JudgeState(
                status = JudgeState.Status.IN_PROGRESS,
                currentStage = (shakeCount + 1).coerceAtMost(targetCount),
                totalStages = targetCount,
                progress = calculateProgress(),
                hint = JudgeState.Hint.NONE,
                warning = JudgeState.Warning.NONE
            )
            lastEmittedState = state
            return JudgeResult(state = state, event = null)
        }

        lastProcessedTimestampMs = maxOf(lastProcessedTimestampMs ?: Long.MIN_VALUE, sample.timestampMs)

        val accel = sample.linearAccel

        // Process active refractory window evaluation if window duration (400ms) has elapsed
        val wStart = windowStartMs
        if (wStart != null && sample.timestampMs >= wStart + JudgeConfig.SHAKE_REFRACTORY_WINDOW_MS) {
            evaluatePeak(windowMaxAccel)
            resetWindow()
        }

        // Check if sample should start or update a refractory window
        if (shakeCount < targetCount) {
            if (windowStartMs == null) {
                if (accel >= JudgeConfig.SHAKE_MIN_ACCEL) {
                    windowStartMs = sample.timestampMs
                    windowMaxAccel = accel
                    if (accel > JudgeConfig.SHAKE_MAX_ACCEL) {
                        currentWarning = JudgeState.Warning.OVERSHAKE
                    }
                }
            } else {
                windowMaxAccel = maxOf(windowMaxAccel, accel)
                if (accel > JudgeConfig.SHAKE_MAX_ACCEL) {
                    currentWarning = JudgeState.Warning.OVERSHAKE
                }
            }
        }

        // Stillness evaluation: only active when required shake count is reached
        if (shakeCount >= targetCount) {
            val isStill = accel < JudgeConfig.SHAKE_STILLNESS_THRESHOLD_MS2
            val holdProgress = stillnessHoldJudge.update(isStill, sample.timestampMs)

            if (holdProgress.completed) {
                isSolved = true
                var event: JudgeEvent? = null
                if (!solvedEventEmitted) {
                    solvedEventEmitted = true
                    event = JudgeEvent.TutorialShakeDone
                }
                val state = JudgeState(
                    status = JudgeState.Status.SUCCESS,
                    currentStage = targetCount,
                    totalStages = targetCount,
                    progress = 1.0f,
                    hint = JudgeState.Hint.NONE,
                    warning = JudgeState.Warning.NONE
                )
                lastEmittedState = state
                return JudgeResult(state = state, event = event)
            }

            val status = if (isStill) JudgeState.Status.HOLDING else JudgeState.Status.IN_PROGRESS
            val state = JudgeState(
                status = status,
                currentStage = targetCount,
                totalStages = targetCount,
                progress = holdProgress.progress,
                hint = JudgeState.Hint.NONE,
                warning = currentWarning
            )
            lastEmittedState = state
            return JudgeResult(state = state, event = null)
        }

        val state = JudgeState(
            status = JudgeState.Status.IN_PROGRESS,
            currentStage = (shakeCount + 1).coerceAtMost(targetCount),
            totalStages = targetCount,
            progress = calculateProgress(),
            hint = JudgeState.Hint.NONE,
            warning = currentWarning
        )
        lastEmittedState = state
        return JudgeResult(state = state, event = null)
    }

    private fun evaluatePeak(peakAccel: Float) {
        if (peakAccel > JudgeConfig.SHAKE_MAX_ACCEL) {
            currentWarning = JudgeState.Warning.OVERSHAKE
        } else if (peakAccel >= JudgeConfig.SHAKE_MIN_ACCEL) {
            shakeCount = minOf(targetCount, shakeCount + 1)
            currentWarning = JudgeState.Warning.NONE
        }
    }

    private fun calculateProgress(): Float {
        return (shakeCount.toFloat() / targetCount.toFloat()).coerceIn(0.0f, 1.0f)
    }

    private fun resetWindow() {
        windowStartMs = null
        windowMaxAccel = 0.0f
    }

    /**
     * Resets the judge for a fresh tutorial shake run.
     */
    fun reset() {
        _isStarted = false
        shakeCount = 0
        isSolved = false
        solvedEventEmitted = false
        lastProcessedTimestampMs = null
        currentWarning = JudgeState.Warning.NONE
        resetWindow()
        stillnessHoldJudge.reset()
        lastEmittedState = JudgeState(
            status = JudgeState.Status.IDLE,
            currentStage = 1,
            totalStages = targetCount,
            progress = 0.0f,
            hint = JudgeState.Hint.NONE,
            warning = JudgeState.Warning.NONE
        )
    }
}
