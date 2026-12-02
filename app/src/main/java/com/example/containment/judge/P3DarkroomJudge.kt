package com.example.containment.judge

data class P3JudgeState(
    val currentStage: Int = 0, // 0: REMEMBER, 1: OUR, 2: DAYS, 3: SOLVED
    val collectedClues: Set<Int> = emptySet(), // 0: Dark clue, 1: Light clue
    val activePhotoIndex: Int = 0, // 0: Dark state, 1: Light state
    val currentHoldProgress: Float = 0.0f, // 0.0 to 1.0 for active light state hold
    val smoothedLux: Float = 0.0f,
    val isStageCompleted: Boolean = false, // true when both dark and light clues collected
    val isPuzzleSolved: Boolean = false,
    val validity: SensorSample.Validity = SensorSample.Validity.UNSUPPORTED
)

sealed class P3JudgeEvent {
    object None : P3JudgeEvent()
    data class ClueCollected(val stage: Int, val photoIndex: Int) : P3JudgeEvent()
    data class StageSolved(val stage: Int) : P3JudgeEvent()
    object PuzzleSolved : P3JudgeEvent()
}

data class P3JudgeResult(
    val state: P3JudgeState,
    val event: P3JudgeEvent
)

class P3DarkroomJudge {
    private val movingAverage = MovingAverage(JudgeConfig.P3_MOVING_AVERAGE_WINDOW_MS)
    private val holdJudges = arrayOf(
        HoldJudge(JudgeConfig.P3_HOLD_DURATION_MS),
        HoldJudge(JudgeConfig.P3_HOLD_DURATION_MS)
    )

    private var currentStage = 0
    private val collectedClues = mutableSetOf<Int>()
    private var activePhotoIndex = 0 // 0 = DARK, 1 = LIGHT
    private var isPuzzleSolved = false
    private var lastLux: Float = 0.0f
    private var lastTimestampMs: Long = 0L
    private var hasReceivedValidSample = false

    companion object {
        val STAGE_KEYWORDS = listOf("REMEMBER", "OUR", "DAYS")
        val STAGE_FRAGMENTS = listOf(
            listOf("R E M E", "M B E R"), // Stage 0: REMEMBER (0: Dark, 1: Light)
            listOf("O U", "R"),           // Stage 1: OUR (0: Dark, 1: Light)
            listOf("D A", "Y S")          // Stage 2: DAYS (0: Dark, 1: Light)
        )
    }

    fun setActivePhoto(photoIndex: Int) {
        if (photoIndex in 0..1) {
            if (photoIndex != activePhotoIndex) {
                activePhotoIndex = photoIndex
                movingAverage.clear()
                holdJudges.forEach { it.reset() }
            }
        }
    }

    fun debugCollectCurrentPhoto(photoIndex: Int) {
        if (photoIndex in 0..1) {
            collectedClues.add(photoIndex)
        }
    }

    fun onSample(sample: SensorSample): P3JudgeResult {
        if (sample.validity == SensorSample.Validity.UNSUPPORTED) {
            val currentFragments = STAGE_FRAGMENTS.getOrNull(currentStage) ?: emptyList()
            return P3JudgeResult(
                P3JudgeState(
                    currentStage = currentStage,
                    collectedClues = collectedClues.toSet(),
                    activePhotoIndex = activePhotoIndex,
                    currentHoldProgress = 0.0f,
                    smoothedLux = 0.0f,
                    isStageCompleted = collectedClues.size == currentFragments.size && currentFragments.isNotEmpty(),
                    isPuzzleSolved = isPuzzleSolved,
                    validity = SensorSample.Validity.UNSUPPORTED
                ),
                P3JudgeEvent.None
            )
        }

        if (sample.validity == SensorSample.Validity.OK || sample.validity == SensorSample.Validity.RESTARTED) {
            hasReceivedValidSample = true
        }

        if (sample.validity == SensorSample.Validity.RESTARTED) {
            movingAverage.clear()
            holdJudges.forEach { it.reset() }
        }

        lastTimestampMs = sample.timestampMs
        lastLux = movingAverage.add(sample.timestampMs, sample.lux)

        return tick(sample.timestampMs)
    }

    fun tick(timestampMs: Long): P3JudgeResult {
        val currentFragments = STAGE_FRAGMENTS.getOrNull(currentStage) ?: emptyList()

        if (!hasReceivedValidSample || isPuzzleSolved) {
            return P3JudgeResult(
                P3JudgeState(
                    currentStage = currentStage,
                    collectedClues = collectedClues.toSet(),
                    activePhotoIndex = activePhotoIndex,
                    currentHoldProgress = 0.0f,
                    smoothedLux = lastLux,
                    isStageCompleted = collectedClues.size == currentFragments.size && currentFragments.isNotEmpty(),
                    isPuzzleSolved = isPuzzleSolved,
                    validity = if (hasReceivedValidSample) SensorSample.Validity.OK else SensorSample.Validity.UNSUPPORTED
                ),
                P3JudgeEvent.None
            )
        }

        // Hysteresis boundary check for binary light levels (0 = DARK, 1 = LIGHT)
        val computedPhotoIndex = when {
            lastLux <= JudgeConfig.P3_DARK_MAX_LUX -> 0
            lastLux >= JudgeConfig.P3_LIGHT_MIN_LUX -> 1
            else -> activePhotoIndex // Maintain current state in hysteresis gap
        }

        if (computedPhotoIndex != activePhotoIndex) {
            activePhotoIndex = computedPhotoIndex
            holdJudges.forEach { it.reset() }
        }

        val isAlreadyCollected = activePhotoIndex in collectedClues
        var holdProgress = 0.0f
        var event: P3JudgeEvent = P3JudgeEvent.None

        if (!isAlreadyCollected && currentStage < STAGE_KEYWORDS.size) {
            val inTarget = when (activePhotoIndex) {
                0 -> lastLux <= JudgeConfig.P3_DARK_MAX_LUX + JudgeConfig.P3_HYSTERESIS_MARGIN_LUX
                else -> lastLux >= JudgeConfig.P3_LIGHT_MIN_LUX - JudgeConfig.P3_HYSTERESIS_MARGIN_LUX
            }

            for (i in holdJudges.indices) {
                if (i != activePhotoIndex) {
                    holdJudges[i].reset()
                }
            }

            val holdResult = holdJudges[activePhotoIndex].update(inTarget, timestampMs)
            holdProgress = holdResult.progress

            if (holdResult.completed && !isAlreadyCollected) {
                collectedClues.add(activePhotoIndex)
                event = P3JudgeEvent.ClueCollected(currentStage, activePhotoIndex)
            }
        } else {
            for (j in holdJudges.indices) {
                holdJudges[j].reset()
            }
        }

        val isStageCompleted = collectedClues.size == currentFragments.size && currentFragments.isNotEmpty()

        val state = P3JudgeState(
            currentStage = currentStage,
            collectedClues = collectedClues.toSet(),
            activePhotoIndex = activePhotoIndex,
            currentHoldProgress = holdProgress,
            smoothedLux = lastLux,
            isStageCompleted = isStageCompleted,
            isPuzzleSolved = isPuzzleSolved,
            validity = SensorSample.Validity.OK
        )

        return P3JudgeResult(state, event)
    }

    fun submitAnswer(answer: String): Boolean {
        if (isPuzzleSolved) return false
        val currentFragments = STAGE_FRAGMENTS.getOrNull(currentStage) ?: return false
        if (collectedClues.size < currentFragments.size) return false

        val normalizedInput = answer.trim().uppercase()
        val expectedKeyword = STAGE_KEYWORDS.getOrNull(currentStage) ?: return false

        if (normalizedInput == expectedKeyword) {
            currentStage++
            collectedClues.clear()
            activePhotoIndex = 0
            movingAverage.clear()
            holdJudges.forEach { it.reset() }

            if (currentStage >= STAGE_KEYWORDS.size) {
                isPuzzleSolved = true
            }
            return true
        }
        return false
    }

    fun reset() {
        movingAverage.clear()
        holdJudges.forEach { it.reset() }
        currentStage = 0
        collectedClues.clear()
        activePhotoIndex = 0
        isPuzzleSolved = false
        lastLux = 0.0f
        lastTimestampMs = 0L
        hasReceivedValidSample = false
    }
}
