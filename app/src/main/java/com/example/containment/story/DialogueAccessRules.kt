package com.example.containment.story

enum class DialogueLockReason {
    TUTORIAL_INCOMPLETE, INTRO_MESSAGE_UNCONFIRMED, D1_UNCONFIRMED,
    P1_INCOMPLETE, FIRST_RECORD_UNCONFIRMED, CONTENT_UNASSIGNED, RUN_COMPLETED,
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
            DialogueId.D3, DialogueId.D4, DialogueId.D5 ->
                locked(DialogueLockReason.CONTENT_UNASSIGNED)
        }
    }
}
