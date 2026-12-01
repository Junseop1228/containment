package com.example.containment.judge

import kotlin.math.abs

/**
 * Status of the final operation gesture judge state machine.
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 */
enum class FinalGestureStatus {
    /** Every input is ignored until start(startTimeMs) is called. */
    NOT_STARTED,
    /** Operation started, but current input is not in target posture/gesture. */
    WAITING,
    /** Current input is in target posture/gesture with a running hold timer. */
    HOLDING,
    /** Hold duration reached. Gesture completed. */
    COMPLETED
}

/**
 * State returned by [FinalGestureJudge.update].
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 *
 * @property status Current [FinalGestureStatus] of the gesture judge.
 * @property progress Float hold progress from 0.0f to 1.0f.
 * @property heldTicks Elapsed whole ticks (elapsedMs / tickIntervalMs) during the hold.
 * @property completedEvent True only on the single update that completes the hold duration.
 */
data class FinalGestureState(
    val status: FinalGestureStatus,
    val progress: Float,
    val heldTicks: Int,
    val completedEvent: Boolean
)

/**
 * Generic judge for final operation gesture holds (RESET, RELEASE, SEAL).
 *
 * Reuses [HoldJudge] internally.
 * Spec reference: docs/spec/c-sensor-judge.md DEC-05.
 *
 * State Machine:
 * 1. NOT_STARTED:
 *    - Initial state or state after [reset].
 *    - Every input is ignored until [start] is called with an operation start timestamp.
 * 2. WAITING:
 *    - [start] has been called, but current input is not within the target gesture.
 *    - Hold timer is inactive (`progress = 0.0f`, `heldTicks = 0`, `completedEvent = false`).
 * 3. HOLDING:
 *    - Input is within target gesture with a running hold timer.
 *    - Calculates progress and elapsed whole ticks (`elapsedMs / tickIntervalMs`).
 *    - If input leaves target before duration, resets timer and transitions back to WAITING.
 * 4. COMPLETED:
 *    - The hold reached [holdDurationMs].
 *    - Returns `completedEvent = true` on the exact update that satisfies completion, and `false` on all subsequent updates.
 *    - Subsequent inputs, including stale samples, return the completed state without a completion event.
 *    - [start] begins a new operation; [reset] returns to NOT_STARTED.
 *
 * Timestamp Filtering Rules:
 * - Inputs with a timestamp earlier than [start]'s `startTimeMs` or earlier than the last processed timestamp are ignored.
 *
 * @param T Input sample type (e.g. [SensorSample] or [EyeSample]).
 * @param holdDurationMs Required hold duration in milliseconds (default 3000ms).
 * @param tickIntervalMs Vibration tick interval in milliseconds (default 1000ms).
 * @param timestampOf Extractor for sample monotonic timestamp in milliseconds.
 * @param isInTarget Evaluates whether the sample meets the target gesture criteria.
 */
class FinalGestureJudge<T>(
    private val holdDurationMs: Long = JudgeConfig.FINAL_HOLD_DURATION_MS,
    private val tickIntervalMs: Long = JudgeConfig.FINAL_TICK_INTERVAL_MS,
    private val timestampOf: (T) -> Long,
    private val isInTarget: (T) -> Boolean
) {
    private val holdJudge = HoldJudge(holdDurationMs)

    private var started: Boolean = false
    private var startOperationTimeMs: Long? = null
    private var lastProcessedTimestampMs: Long? = null
    private var holdStartMs: Long? = null
    private var completedEventSent: Boolean = false
    private var currentState: FinalGestureState = FinalGestureState(
        status = FinalGestureStatus.NOT_STARTED,
        progress = 0.0f,
        heldTicks = 0,
        completedEvent = false
    )

    /**
     * Starts listening for gesture inputs from the given operation start timestamp.
     * Spec: docs/spec/c-sensor-judge.md DEC-05 (only input after start counts).
     */
    fun start(startTimeMs: Long) {
        started = true
        startOperationTimeMs = startTimeMs
        lastProcessedTimestampMs = null
        holdStartMs = null
        completedEventSent = false
        holdJudge.reset()
        currentState = FinalGestureState(
            status = FinalGestureStatus.WAITING,
            progress = 0.0f,
            heldTicks = 0,
            completedEvent = false
        )
    }

    /**
     * Updates the judge with an input sample.
     */
    fun update(input: T): FinalGestureState {
        if (!started) {
            return FinalGestureState(
                status = FinalGestureStatus.NOT_STARTED,
                progress = 0.0f,
                heldTicks = 0,
                completedEvent = false
            )
        }

        if (currentState.status == FinalGestureStatus.COMPLETED) {
            currentState = currentState.copy(completedEvent = false)
            return currentState
        }

        val timestamp = timestampOf(input)
        val opStartMs = startOperationTimeMs ?: return currentState

        if (timestamp < opStartMs) {
            return currentState
        }

        val lastTs = lastProcessedTimestampMs
        if (lastTs != null && timestamp < lastTs) {
            return currentState
        }

        lastProcessedTimestampMs = timestamp
        val targetIn = isInTarget(input)

        if (!targetIn) {
            holdStartMs = null
            holdJudge.update(inTarget = false, timestampMs = timestamp)
            currentState = FinalGestureState(
                status = FinalGestureStatus.WAITING,
                progress = 0.0f,
                heldTicks = 0,
                completedEvent = false
            )
            return currentState
        }

        val startMs = holdStartMs ?: timestamp.also { holdStartMs = it }
        val elapsedMs = timestamp - startMs
        val ticks = if (tickIntervalMs > 0L) (elapsedMs / tickIntervalMs).toInt() else 0

        val holdProgress = holdJudge.update(inTarget = true, timestampMs = timestamp)

        if (holdProgress.completed) {
            val isFirstCompletion = !completedEventSent
            completedEventSent = true
            currentState = FinalGestureState(
                status = FinalGestureStatus.COMPLETED,
                progress = 1.0f,
                heldTicks = ticks,
                completedEvent = isFirstCompletion
            )
        } else {
            currentState = FinalGestureState(
                status = FinalGestureStatus.HOLDING,
                progress = holdProgress.progress,
                heldTicks = ticks,
                completedEvent = false
            )
        }

        return currentState
    }

    /**
     * Resets the gesture judge back to [FinalGestureStatus.NOT_STARTED], discarding timer and completion state.
     * Spec: docs/spec/c-sensor-judge.md DEC-05 and DEC-06.
     */
    fun reset() {
        started = false
        startOperationTimeMs = null
        lastProcessedTimestampMs = null
        holdStartMs = null
        completedEventSent = false
        holdJudge.reset()
        currentState = FinalGestureState(
            status = FinalGestureStatus.NOT_STARTED,
            progress = 0.0f,
            heldTicks = 0,
            completedEvent = false
        )
    }
}

/**
 * Creates a RESET gesture judge: input is [SensorSample], in target when validity == OK and screen face-down.
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 */
fun resetGestureJudge(
    holdDurationMs: Long = JudgeConfig.FINAL_HOLD_DURATION_MS,
    tickIntervalMs: Long = JudgeConfig.FINAL_TICK_INTERVAL_MS
): FinalGestureJudge<SensorSample> = FinalGestureJudge(
    holdDurationMs = holdDurationMs,
    tickIntervalMs = tickIntervalMs,
    timestampOf = { it.timestampMs },
    isInTarget = { sample ->
        sample.validity == SensorSample.Validity.OK && sample.faceDown
    }
)

/**
 * Creates a RELEASE gesture judge: input is [SensorSample], in target when validity == OK, !faceDown,
 * rotationDeg != null, and |rotationDeg - FINAL_RELEASE_TARGET_DEG| <= FINAL_RELEASE_TOLERANCE_DEG.
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 */
fun releaseGestureJudge(
    holdDurationMs: Long = JudgeConfig.FINAL_HOLD_DURATION_MS,
    tickIntervalMs: Long = JudgeConfig.FINAL_TICK_INTERVAL_MS,
    targetDeg: Float = JudgeConfig.FINAL_RELEASE_TARGET_DEG,
    toleranceDeg: Float = JudgeConfig.FINAL_RELEASE_TOLERANCE_DEG
): FinalGestureJudge<SensorSample> = FinalGestureJudge(
    holdDurationMs = holdDurationMs,
    tickIntervalMs = tickIntervalMs,
    timestampOf = { it.timestampMs },
    isInTarget = { sample ->
        sample.validity == SensorSample.Validity.OK &&
                !sample.faceDown &&
                sample.rotationDeg != null &&
                abs(sample.rotationDeg - targetDeg) <= toleranceDeg
    }
)

/**
 * Creates a SEAL gesture judge: input is [EyeSample], in target when faceDetected == true,
 * leftEyeOpenProb and rightEyeOpenProb are non-null and <= FINAL_SEAL_EYE_CLOSED_MAX_PROB.
 * Spec: docs/spec/c-sensor-judge.md DEC-05.
 */
fun sealGestureJudge(
    holdDurationMs: Long = JudgeConfig.FINAL_HOLD_DURATION_MS,
    tickIntervalMs: Long = JudgeConfig.FINAL_TICK_INTERVAL_MS,
    maxEyeOpenProb: Float = JudgeConfig.FINAL_SEAL_EYE_CLOSED_MAX_PROB
): FinalGestureJudge<EyeSample> = FinalGestureJudge(
    holdDurationMs = holdDurationMs,
    tickIntervalMs = tickIntervalMs,
    timestampOf = { it.timestampMs },
    isInTarget = { sample ->
        sample.faceDetected &&
                sample.leftEyeOpenProb != null &&
                sample.rightEyeOpenProb != null &&
                sample.leftEyeOpenProb <= maxEyeOpenProb &&
                sample.rightEyeOpenProb <= maxEyeOpenProb
    }
)
