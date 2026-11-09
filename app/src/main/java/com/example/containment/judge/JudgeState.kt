package com.example.containment.judge

/**
 * Judgment state exposed to UI (B2) and progression (A2).
 * Spec: docs/spec/contracts.md section 4.
 */
data class JudgeState(
    /** Overall judgment status. Spec: docs/spec/contracts.md section 4 */
    val status: Status = Status.IDLE,
    /** Current stage index (1-based, e.g. 1, 2, 3). Spec: docs/spec/contracts.md section 4 */
    val currentStage: Int = 1,
    /** Total stages count (e.g. 3 for P1). Spec: docs/spec/contracts.md section 4 */
    val totalStages: Int = 1,
    /** Progress value from 0.0 to 1.0. Spec: docs/spec/contracts.md section 4 */
    val progress: Float = 0.0f,
    /** Direction hint when no progress is made. Spec: docs/spec/contracts.md section 4 */
    val hint: Hint = Hint.NONE,
    /** Warning message state. Spec: docs/spec/contracts.md section 4 */
    val warning: Warning = Warning.NONE
) {
    /**
     * Overall judgment status enum.
     * Spec: docs/spec/contracts.md section 4
     */
    enum class Status {
        IDLE,
        IN_PROGRESS,
        OUT_OF_TARGET,
        HOLDING,
        SUCCESS,
        ABORTED,
        UNSUPPORTED
    }

    /**
     * Direction hint enum.
     * Spec: docs/spec/contracts.md section 4
     */
    enum class Hint {
        NONE,
        LEFT,
        RIGHT
    }

    /**
     * Warning message enum.
     * Spec: docs/spec/contracts.md section 4
     */
    enum class Warning {
        NONE,
        OVERSHAKE,
        HOLD_UPRIGHT
    }
}

/**
 * One-shot judge event emitted to game progression (A2).
 * Spec: docs/spec/contracts.md section 4 and section 2
 */
sealed interface JudgeEvent {
    /** Emitted exactly once when a puzzle is solved. */
    data class PuzzleSolved(val puzzleId: String) : JudgeEvent

    /** Emitted exactly once when tutorial shake is completed. Spec: docs/spec/contracts.md section 2 */
    data object TutorialShakeDone : JudgeEvent
}

/**
 * Combined judgment result returned on evaluation.
 * Spec: docs/spec/contracts.md section 4
 */
data class JudgeResult(
    val state: JudgeState,
    val event: JudgeEvent? = null
)
