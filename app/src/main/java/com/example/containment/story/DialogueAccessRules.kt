package com.example.containment.story

enum class DialogueLockReason {
    TUTORIAL_INCOMPLETE, INTRO_MESSAGE_UNCONFIRMED, D1_UNCONFIRMED,
    P1_INCOMPLETE, FIRST_RECORD_UNCONFIRMED,
    D2_UNCONFIRMED, P2_INCOMPLETE, SECOND_RECORD_UNCONFIRMED,
    D3_UNCONFIRMED, P3_INCOMPLETE, THIRD_RECORD_UNCONFIRMED,
    D4_UNCONFIRMED, RUN_COMPLETED,
    P4_INCOMPLETE, P4_RESULT_UNCONFIRMED,
}

sealed interface DialogueAccess {
    data class Locked(val reason: DialogueLockReason) : DialogueAccess
    data object Available : DialogueAccess
    data class Confirmed(val choice: ChoiceId) : DialogueAccess
}

/** Current input policy only. Historical choices are retained without reapplying these gates. */
object DialogueAccessRules {
    fun status(progress: RunProgress, dialogue: DialogueId): DialogueAccess =
        status(progress.currentFacts, dialogue, progress.current is CurrentRun.Completed)

    fun status(facts: RunFacts, dialogue: DialogueId, completed: Boolean = false): DialogueAccess {
        facts.record.choices[dialogue]?.let { return DialogueAccess.Confirmed(it) }
        fun locked(reason: DialogueLockReason) = DialogueAccess.Locked(reason)
        if (completed) return locked(DialogueLockReason.RUN_COMPLETED)
        val wip = facts.wip.progress
        return when (dialogue) {
            DialogueId.D1 -> when {
                !wip.tutorialCompleted -> locked(DialogueLockReason.TUTORIAL_INCOMPLETE)
                !facts.introMessageRead -> locked(DialogueLockReason.INTRO_MESSAGE_UNCONFIRMED)
                else -> DialogueAccess.Available
            }
            DialogueId.D2 -> when {
                DialogueId.D1 !in facts.record.choices -> locked(DialogueLockReason.D1_UNCONFIRMED)
                !wip.p1Completed -> locked(DialogueLockReason.P1_INCOMPLETE)
                !wip.firstRecordViewed -> locked(DialogueLockReason.FIRST_RECORD_UNCONFIRMED)
                else -> DialogueAccess.Available
            }
            DialogueId.D3 -> when {
                DialogueId.D2 !in facts.record.choices -> locked(DialogueLockReason.D2_UNCONFIRMED)
                !wip.p2Completed -> locked(DialogueLockReason.P2_INCOMPLETE)
                !wip.secondRecordViewed -> locked(DialogueLockReason.SECOND_RECORD_UNCONFIRMED)
                else -> DialogueAccess.Available
            }
            DialogueId.D4 -> when {
                DialogueId.D3 !in facts.record.choices -> locked(DialogueLockReason.D3_UNCONFIRMED)
                !wip.p3Completed -> locked(DialogueLockReason.P3_INCOMPLETE)
                !wip.thirdRecordViewed -> locked(DialogueLockReason.THIRD_RECORD_UNCONFIRMED)
                else -> DialogueAccess.Available
            }
            DialogueId.D5 -> when {
                DialogueId.D4 !in facts.record.choices -> locked(DialogueLockReason.D4_UNCONFIRMED)
                !wip.p4Completed -> locked(DialogueLockReason.P4_INCOMPLETE)
                !wip.p4ResultViewed -> locked(DialogueLockReason.P4_RESULT_UNCONFIRMED)
                else -> DialogueAccess.Available
            }
        }
    }
}
