package com.example.containment.ui.screens.puzzles

import com.example.containment.story.CurrentRun
import com.example.containment.story.RunProgress
import com.example.containment.story.WipAccessRules

sealed interface P4ScreenAccess {
    data object Waiting : P4ScreenAccess
    data object Denied : P4ScreenAccess
    data class Allowed(val completed: Boolean) : P4ScreenAccess
}

/** Retain permission from confirmed facts while this screen saves its own result or receipt. */
object P4ScreenAccessRules {
    fun evaluate(
        confirmed: RunProgress?,
        expectedRunId: String,
        sessionCurrent: Boolean,
        resultScreen: Boolean = false,
    ): P4ScreenAccess {
        if (!sessionCurrent) return P4ScreenAccess.Denied
        if (confirmed == null) return P4ScreenAccess.Waiting
        val facts = (confirmed.current as? CurrentRun.Active)?.facts ?: return P4ScreenAccess.Denied
        if (facts.runId != expectedRunId) return P4ScreenAccess.Denied
        val completed = facts.wip.progress.p4Completed
        if (if (resultScreen) !completed else !WipAccessRules.canAccessP4(facts)) return P4ScreenAccess.Denied
        return P4ScreenAccess.Allowed(completed)
    }
}
