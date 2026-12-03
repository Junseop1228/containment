package com.example.containment.story

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory WIP progress owner, shared by all event producers and one presenter.
 *
 * Pure transition calculation and compare-and-set commit provide atomic updates
 * without holding a store lock while collectors resume. A competing writer causes
 * recalculation against the latest snapshot; it never queues a rejected event.
 * No UI callback, I/O, sensor work, or persistence runs here.
 */
class ProgressStore(
    initialSnapshot: ProgressSnapshot = ProgressSnapshot(),
) {
    private val mutableState = MutableStateFlow(initialSnapshot)

    val state: StateFlow<ProgressSnapshot> = mutableState.asStateFlow()

    fun resetTo(snapshot: ProgressSnapshot) {
        mutableState.value = snapshot
    }

    fun dispatch(event: ProgressEvent): ProgressEventResult {
        while (true) {
            val before = mutableState.value
            val progress = before.progress
            val nextProgress = when (event) {
                ProgressEvent.TutorialCompleted -> {
                    if (progress.tutorialCompleted) {
                        return ProgressEventResult.IgnoredDuplicate
                    }
                    progress.copy(tutorialCompleted = true)
                }

                is ProgressEvent.PuzzleSucceeded -> when (event.puzzleId) {
                    PuzzleId.P1_TILT -> {
                        if (progress.p1Completed) {
                            return ProgressEventResult.IgnoredDuplicate
                        }
                        if (!WipAccessRules.canAccessPuzzle(progress, event.puzzleId)) {
                            return ProgressEventResult.Rejected(
                                ProgressEventResult.Prerequisite.TUTORIAL_COMPLETED,
                            )
                        }
                        progress.copy(p1Completed = true)
                    }
                    PuzzleId.P2_MORSE -> {
                        if (progress.p2Completed) return ProgressEventResult.IgnoredDuplicate
                        if (!progress.tutorialCompleted) return ProgressEventResult.Rejected(
                            ProgressEventResult.Prerequisite.TUTORIAL_COMPLETED,
                        )
                        if (!progress.p1Completed) return ProgressEventResult.Rejected(
                            ProgressEventResult.Prerequisite.P1_COMPLETED,
                        )
                        if (!WipAccessRules.canAccessPuzzle(progress, event.puzzleId)) {
                            return ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.FIRST_RECORD_VIEWED)
                        }
                        progress.copy(p2Completed = true)
                    }
                    PuzzleId.P3_DARKROOM -> {
                        if (progress.p3Completed) return ProgressEventResult.IgnoredDuplicate
                        if (!progress.tutorialCompleted) return ProgressEventResult.Rejected(
                            ProgressEventResult.Prerequisite.TUTORIAL_COMPLETED,
                        )
                        if (!progress.p1Completed) return ProgressEventResult.Rejected(
                            ProgressEventResult.Prerequisite.P1_COMPLETED,
                        )
                        if (!progress.firstRecordViewed) return ProgressEventResult.Rejected(
                            ProgressEventResult.Prerequisite.FIRST_RECORD_VIEWED,
                        )
                        if (!progress.p2Completed) return ProgressEventResult.Rejected(
                            ProgressEventResult.Prerequisite.P2_COMPLETED,
                        )
                        if (!WipAccessRules.canAccessPuzzle(progress, event.puzzleId)) {
                            return ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.SECOND_RECORD_VIEWED)
                        }
                        progress.copy(p3Completed = true)
                    }
                    PuzzleId.P4_VOICE -> return ProgressEventResult.Rejected(
                        ProgressEventResult.Prerequisite.VERIFIED_ANSWER_REQUIRED,
                    )
                }

                is ProgressEvent.RecordViewed -> when (event.recordId) {
                    RecordId.FIRST_WORKSHOP_RECORD -> {
                        if (progress.firstRecordViewed) {
                            return ProgressEventResult.IgnoredDuplicate
                        }
                        if (!progress.tutorialCompleted) {
                            return ProgressEventResult.Rejected(
                                ProgressEventResult.Prerequisite.TUTORIAL_COMPLETED,
                            )
                        }
                        if (!WipAccessRules.canAccessRecord(progress, event.recordId)) {
                            return ProgressEventResult.Rejected(
                                ProgressEventResult.Prerequisite.P1_COMPLETED,
                            )
                        }
                        progress.copy(firstRecordViewed = true)
                    }
                    RecordId.SECOND_WORKSHOP_RECORD -> {
                        if (progress.secondRecordViewed) return ProgressEventResult.IgnoredDuplicate
                        if (!WipAccessRules.canAccessRecord(progress, event.recordId)) {
                            return ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.P2_COMPLETED)
                        }
                        progress.copy(secondRecordViewed = true)
                    }
                    RecordId.THIRD_WORKSHOP_RECORD -> {
                        if (progress.thirdRecordViewed) return ProgressEventResult.IgnoredDuplicate
                        if (!WipAccessRules.canAccessRecord(progress, event.recordId)) {
                            return ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.P3_COMPLETED)
                        }
                        progress.copy(thirdRecordViewed = true)
                    }
                }

                ProgressEvent.P4ResultViewed -> {
                    if (progress.p4ResultViewed) return ProgressEventResult.IgnoredDuplicate
                    if (!progress.p4Completed) {
                        return ProgressEventResult.Rejected(ProgressEventResult.Prerequisite.P4_COMPLETED)
                    }
                    progress.copy(p4ResultViewed = true)
                }
            }
            val pending = when (event) {
                is ProgressEvent.RecordViewed -> before.pendingMessages + when (event.recordId) {
                    RecordId.FIRST_WORKSHOP_RECORD -> MessageId.FIRST_UNKNOWN_MESSAGE
                    RecordId.SECOND_WORKSHOP_RECORD -> MessageId.SECOND_UNKNOWN_MESSAGE
                    RecordId.THIRD_WORKSHOP_RECORD -> MessageId.THIRD_UNKNOWN_MESSAGE
                }
                ProgressEvent.P4ResultViewed -> before.pendingMessages + MessageId.FOURTH_UNKNOWN_MESSAGE
                else -> before.pendingMessages
            }
            val after = ProgressSnapshot(nextProgress, pending)
            if (mutableState.compareAndSet(before, after)) {
                return ProgressEventResult.Applied
            }
        }
    }

    /**
     * Removes the matching queue head after the single presenter has shown it.
     * Returns false for an empty queue or a different head; never changes progress.
     */
    fun acknowledgeMessage(messageId: MessageId): Boolean {
        while (true) {
            val before = mutableState.value
            if (before.pendingMessages.firstOrNull() != messageId) return false
            val after = ProgressSnapshot(before.progress, before.pendingMessages.drop(1))
            if (mutableState.compareAndSet(before, after)) return true
        }
    }
}
