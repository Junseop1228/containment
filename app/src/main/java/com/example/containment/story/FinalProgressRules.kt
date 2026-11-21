package com.example.containment.story

enum class FinalProgressMilestone {
    TUTORIAL, P1, FIRST_RECORD, P2, SECOND_RECORD, P3, THIRD_RECORD,
}

sealed interface FinalProgressAccess {
    data object Available : FinalProgressAccess
    data object Completed : FinalProgressAccess
    data class Locked(
        val missingMilestones: List<FinalProgressMilestone>,
        val missingDialogues: List<DialogueId>,
    ) : FinalProgressAccess
}

/** Derives current access from one run snapshot. The repository checks it again before committing. */
object FinalProgressRules {
    fun status(run: RunProgress): FinalProgressAccess {
        val current = run.current as? CurrentRun.Active ?: return FinalProgressAccess.Completed
        val facts = current.facts
        val progress = facts.wip.progress
        val missingMilestones = buildList {
            if (!progress.tutorialCompleted) add(FinalProgressMilestone.TUTORIAL)
            if (!progress.p1Completed) add(FinalProgressMilestone.P1)
            if (!progress.firstRecordViewed) add(FinalProgressMilestone.FIRST_RECORD)
            if (!progress.p2Completed) add(FinalProgressMilestone.P2)
            if (!progress.secondRecordViewed) add(FinalProgressMilestone.SECOND_RECORD)
            if (!progress.p3Completed) add(FinalProgressMilestone.P3)
            if (!progress.thirdRecordViewed) add(FinalProgressMilestone.THIRD_RECORD)
        }
        val missingDialogues = DialogueId.entries.filterNot(facts.record.choices::containsKey)
        return if (missingMilestones.isEmpty() && missingDialogues.isEmpty()) {
            FinalProgressAccess.Available
        } else {
            FinalProgressAccess.Locked(missingMilestones, missingDialogues)
        }
    }
}
