package com.example.containment.judge

import kotlin.math.abs

/**
 * P1 Tilt Puzzle Judge implementation.
 *
 * Spec reference: docs/spec/c-sensor-judge.md DEC-01, DEC-06 and docs/spec/contracts.md sections 3 & 4.
 *
 * ### State Machine Specification:
 * - **IDLE (Uninitialized)**:
 *   - Status maps to [JudgeState.Status.IDLE].
 *   - Initial state before any valid sample arrives. `currentStage = 1`, `totalStages = JudgeConfig.P1_STAGE_TARGET_ANGLES_DEG.size`, `progress = 0.0f`, `hint = NONE`, `warning = NONE`.
 *   - Transition -> `EVALUATING` on first valid sample ([SensorSample.Validity.OK]).
 *   - Transition -> `UNSUPPORTED` on sample with [SensorSample.Validity.UNSUPPORTED].
 *   - Transition -> `OUT_OF_TARGET` on sample with [SensorSample.Validity.OFF_POSTURE].
 *
 * - **HOLDING**:
 *   - Status maps to [JudgeState.Status.HOLDING].
 *   - Averaged tilt angle is within current stage target range (`|avgTilt - target| <= tolerance`) and `|avgTilt| <= P1_TILT_MAX_DEG`.
 *   - Hold timer actively counts up.
 *   - Transition -> `OUT_OF_TARGET` when averaged tilt leaves target range or posture is invalid.
 *   - Transition -> Next Stage (`OUT_OF_TARGET`) when hold duration (1.5s) completes for non-final stage.
 *   - Transition -> `SOLVED` when hold duration completes for the final stage.
 *
 * - **OUT_OF_TARGET**:
 *   - Status maps to [JudgeState.Status.OUT_OF_TARGET].
 *   - Averaged tilt angle is outside target range, or posture is invalid ([SensorSample.Validity.OFF_POSTURE]).
 *   - Current stage hold timer is reset to 0; completed stages remain completed.
 *   - Transition -> `HOLDING` when averaged tilt enters target range.
 *
 * - **SOLVED**:
 *   - Status maps to [JudgeState.Status.SUCCESS].
 *   - All stages completed. Emits [JudgeEvent.PuzzleSolved] with `puzzleId = "P1"` **exactly once**.
 *   - All subsequent sensor samples are ignored until [reset] is called.
 *
 * - **UNSUPPORTED**:
 *   - Status maps to [JudgeState.Status.UNSUPPORTED].
 *   - Returned when sensor sample indicates [SensorSample.Validity.UNSUPPORTED]. Resets hold timer.
 *
 * - **RESET**:
 *   - [reset] returns judge to `IDLE`, clears sample buffer, resets timers, hint tracking, and stage progress.
 *
 * ### Assumptions & Conventions:
 * - **OFF_POSTURE**: The spec defines no P1 warning for `OFF_POSTURE` (unlike P3 in DEC-03), so `OFF_POSTURE` is treated as out-of-target (holding timer reset, progress 0.0f, warning NONE).
 * - **Provisional Sign Convention**: Positive tilt angle indicates tilting RIGHT. If `avgTilt < target`, [JudgeState.Hint.RIGHT] is provided; if `avgTilt > target`, [JudgeState.Hint.LEFT] is provided. Marked as pending TASK-C1-01.
 */
class P1TiltJudge {

    private val targetAngles: List<Float> = JudgeConfig.P1_STAGE_TARGET_ANGLES_DEG
    private val tolerances: List<Float> = JudgeConfig.P1_STAGE_TOLERANCES_DEG
    private val totalStagesCount: Int = targetAngles.size

    private val movingAverage = MovingAverage(JudgeConfig.P1_MOVING_AVERAGE_WINDOW_MS)
    private val holdJudge = HoldJudge(JudgeConfig.P1_HOLD_DURATION_MS)

    private var hasStarted: Boolean = false
    private var currentStageIndex: Int = 0
    private var isSolved: Boolean = false
    private var solvedEventEmitted: Boolean = false
    private var lastProcessedTimestampMs: Long? = null

    private var minError: Float = Float.MAX_VALUE
    private var lastImprovedTimestampMs: Long? = null

    private var lastEmittedState: JudgeState = JudgeState(
        status = JudgeState.Status.IDLE,
        currentStage = 1,
        totalStages = totalStagesCount,
        progress = 0.0f,
        hint = JudgeState.Hint.NONE,
        warning = JudgeState.Warning.NONE
    )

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

        // Stale timestamp check: ignore samples older than the timestamp floor
        val lastTs = lastProcessedTimestampMs
        if (lastTs != null && sample.timestampMs < lastTs) {
            return JudgeResult(state = lastEmittedState, event = null)
        }

        if (sample.validity == SensorSample.Validity.UNSUPPORTED) {
            holdJudge.reset()
            resetHintTracking()
            lastProcessedTimestampMs = maxOf(lastProcessedTimestampMs ?: Long.MIN_VALUE, sample.timestampMs)
            val state = JudgeState(
                status = JudgeState.Status.UNSUPPORTED,
                currentStage = currentStageIndex + 1,
                totalStages = totalStagesCount,
                progress = 0.0f,
                hint = JudgeState.Hint.NONE,
                warning = JudgeState.Warning.NONE
            )
            lastEmittedState = state
            return JudgeResult(state = state, event = null)
        }

        if (sample.validity == SensorSample.Validity.RESTARTED) {
            holdJudge.reset()
            movingAverage.clear()
            resetHintTracking()
            lastProcessedTimestampMs = maxOf(lastProcessedTimestampMs ?: Long.MIN_VALUE, sample.timestampMs)
            hasStarted = true
            val state = JudgeState(
                status = JudgeState.Status.OUT_OF_TARGET,
                currentStage = currentStageIndex + 1,
                totalStages = totalStagesCount,
                progress = 0.0f,
                hint = JudgeState.Hint.NONE,
                warning = JudgeState.Warning.NONE
            )
            lastEmittedState = state
            return JudgeResult(state = state, event = null)
        }

        lastProcessedTimestampMs = maxOf(lastProcessedTimestampMs ?: Long.MIN_VALUE, sample.timestampMs)

        if (sample.validity == SensorSample.Validity.OFF_POSTURE) {
            // Treat OFF_POSTURE as out of target (timer reset, progress 0.0f)
            holdJudge.reset()
            resetHintTracking()
            hasStarted = true
            val state = JudgeState(
                status = JudgeState.Status.OUT_OF_TARGET,
                currentStage = currentStageIndex + 1,
                totalStages = totalStagesCount,
                progress = 0.0f,
                hint = JudgeState.Hint.NONE,
                warning = JudgeState.Warning.NONE
            )
            lastEmittedState = state
            return JudgeResult(state = state, event = null)
        }

        // Sample validity is OK
        hasStarted = true
        val avgTilt = movingAverage.add(sample.timestampMs, sample.tiltDeg)
        val target = targetAngles[currentStageIndex]
        val tolerance = tolerances[currentStageIndex]

        val currentError = abs(avgTilt - target)
        val inTarget = (currentError <= tolerance) && (abs(avgTilt) <= JudgeConfig.P1_TILT_MAX_DEG)

        // Track no-progress hint
        val lastImp = lastImprovedTimestampMs
        if (lastImp == null || currentError < minError - 0.0001f) {
            minError = currentError
            lastImprovedTimestampMs = sample.timestampMs
        }

        val hint = if (lastImprovedTimestampMs != null && (sample.timestampMs - lastImprovedTimestampMs!! >= JudgeConfig.P1_HINT_TIMEOUT_MS)) {
            // Provisional sign convention: positive tilt = RIGHT
            if (avgTilt < target) JudgeState.Hint.RIGHT else JudgeState.Hint.LEFT
        } else {
            JudgeState.Hint.NONE
        }

        val holdProgress = holdJudge.update(inTarget, sample.timestampMs)

        if (holdProgress.completed) {
            if (currentStageIndex + 1 < totalStagesCount) {
                // Advance to next stage
                currentStageIndex++
                holdJudge.reset()
                resetHintTracking()
                val state = JudgeState(
                    status = JudgeState.Status.OUT_OF_TARGET,
                    currentStage = currentStageIndex + 1,
                    totalStages = totalStagesCount,
                    progress = 0.0f,
                    hint = JudgeState.Hint.NONE,
                    warning = JudgeState.Warning.NONE
                )
                lastEmittedState = state
                return JudgeResult(state = state, event = null)
            } else {
                // Final stage completed -> SOLVED
                isSolved = true
                var event: JudgeEvent? = null
                if (!solvedEventEmitted) {
                    solvedEventEmitted = true
                    event = JudgeEvent.PuzzleSolved("P1")
                }
                val state = JudgeState(
                    status = JudgeState.Status.SUCCESS,
                    currentStage = totalStagesCount,
                    totalStages = totalStagesCount,
                    progress = 1.0f,
                    hint = JudgeState.Hint.NONE,
                    warning = JudgeState.Warning.NONE
                )
                lastEmittedState = state
                return JudgeResult(state = state, event = event)
            }
        }

        val status = if (inTarget) JudgeState.Status.HOLDING else JudgeState.Status.OUT_OF_TARGET
        val state = JudgeState(
            status = status,
            currentStage = currentStageIndex + 1,
            totalStages = totalStagesCount,
            progress = holdProgress.progress,
            hint = hint,
            warning = JudgeState.Warning.NONE
        )
        lastEmittedState = state
        return JudgeResult(state = state, event = null)
    }

    /**
     * Resets the judge for a fresh puzzle run.
     */
    fun reset() {
        hasStarted = false
        currentStageIndex = 0
        isSolved = false
        solvedEventEmitted = false
        lastProcessedTimestampMs = null
        movingAverage.clear()
        holdJudge.reset()
        resetHintTracking()
        lastEmittedState = JudgeState(
            status = JudgeState.Status.IDLE,
            currentStage = 1,
            totalStages = totalStagesCount,
            progress = 0.0f,
            hint = JudgeState.Hint.NONE,
            warning = JudgeState.Warning.NONE
        )
    }

    private fun resetHintTracking() {
        minError = Float.MAX_VALUE
        lastImprovedTimestampMs = null
    }
}
