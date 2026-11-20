package com.example.containment.judge

data class P3JudgeState(
    val currentStage: Int = 0, // 0: REMEMBER, 1: OUR, 2: DAYS, 3: SOLVED
    val collectedClues: Set<Int> = emptySet(), // indices collected for current stage
    val activePhotoIndex: Int = 0, // currently inspected photo automatically driven by ambient light
    val currentHoldProgress: Float = 0.0f, // 0.0 to 1.0 for active photo hold
    val smoothedLux: Float = 0.0f,
    val isStageCompleted: Boolean = false, // true when all clues for stage collected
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
        HoldJudge(JudgeConfig.P3_HOLD_DURATION_MS),
        HoldJudge(JudgeConfig.P3_HOLD_DURATION_MS),
        HoldJudge(JudgeConfig.P3_HOLD_DURATION_MS)
    )

    private var currentStage = 0
    private val collectedClues = mutableSetOf<Int>()
    private var activePhotoIndex = 0
    private var isPuzzleSolved = false
    private var lastLux: Float = 0.0f
    private var lastTimestampMs: Long = 0L
    private var hasReceivedValidSample = false

    companion object {
        val STAGE_KEYWORDS = listOf("REMEMBER", "OUR", "DAYS")
        val STAGE_FRAGMENTS = listOf(
            listOf("RE", "MEM", "BE", "R"), // 4 photos
            listOf("O", "UR"),             // 2 photos
            listOf("D", "A", "YS")         // 3 photos
        )
    }

    fun setActivePhoto(photoIndex: Int) {
        val maxIndex = (STAGE_FRAGMENTS.getOrNull(currentStage)?.size ?: 3) - 1
        if (photoIndex in 0..maxIndex) {
            if (photoIndex != activePhotoIndex) {
                activePhotoIndex = photoIndex
                movingAverage.clear()
                holdJudges.forEach { it.reset() }
            }
        }
    }

    fun debugCollectCurrentPhoto(photoIndex: Int) {
        val maxIndex = (STAGE_FRAGMENTS.getOrNull(currentStage)?.size ?: 3) - 1
        if (photoIndex in 0..maxIndex) {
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

        // Automatically drive activePhotoIndex based on ambient light (lux)
        val photosCount = currentFragments.size
        val computedPhotoIndex = when (photosCount) {
            4 -> when {
                lastLux <= 30f -> 0
                lastLux in 30f..120f -> 1
                lastLux in 120f..350f -> 2
                else -> 3
            }
            2 -> if (lastLux <= 80f) 0 else 1
            else -> when {
                lastLux <= 40f -> 0
                lastLux in 40f..250f -> 1
                else -> 2
            }
        }

        if (computedPhotoIndex != activePhotoIndex) {
            activePhotoIndex = computedPhotoIndex
            movingAverage.clear()
            holdJudges.forEach { it.reset() }
        }

        val isAlreadyCollected = activePhotoIndex in collectedClues
        var holdProgress = 0.0f
        var event: P3JudgeEvent = P3JudgeEvent.None

        if (!isAlreadyCollected && currentStage < STAGE_KEYWORDS.size) {
            val inTarget = when (photosCount) {
                4 -> when (activePhotoIndex) {
                    0 -> lastLux <= 30f
                    1 -> lastLux in 30f..120f
                    2 -> lastLux in 120f..350f
                    else -> lastLux >= 350f
                }
                2 -> when (activePhotoIndex) {
                    0 -> lastLux <= 80f
                    else -> lastLux >= 80f
                }
                else -> when (activePhotoIndex) {
                    0 -> lastLux <= JudgeConfig.P3_LOW_MAX_LUX
                    1 -> lastLux in JudgeConfig.P3_MID_MIN_LUX..JudgeConfig.P3_MID_MAX_LUX
                    else -> lastLux >= JudgeConfig.P3_HIGH_MIN_LUX
                }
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
