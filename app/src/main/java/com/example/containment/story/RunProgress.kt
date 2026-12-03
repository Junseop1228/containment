package com.example.containment.story

import java.util.Collections

/** Local-only ownership. The integration layer creates this ID once and preserves it. */
data class LocalRunOwner(val id: String)

/** Evidence used by this run, not an authenticated account ledger or live API result. */
data class RunEvidence(
    val weatherClue: Boolean = false,
    val otherRecordLinked: Boolean = false,
    val locationTaskCompleted: Boolean = false,
    val requiredProgressCompleted: Boolean = false,
    val finalOperationCompleted: Boolean = false,
)

data class RunFacts(
    val runId: String,
    val wip: ProgressSnapshot = ProgressSnapshot(),
    val record: ChatChoiceRecord = ChatChoiceRecord(),
    val runStartHistory: RunStartHistory = RunStartHistory(),
    val evidence: RunEvidence = RunEvidence(),
    val finalChoice: FinalChoice? = null,
    val scoreRulesVersion: Int = ChatScoreRules.VERSION,
    val endingRulesVersion: Int = EndingRules.VERSION,
    val introMessageRead: Boolean = false,
    val notificationMask: Int = 0,
) {
    fun endingConditions() = EndingConditions(
        runStartHistory,
        AccountEndingConditions(evidence.weatherClue, evidence.otherRecordLinked),
        evidence.locationTaskCompleted,
    )

    fun endingInput() = EndingInput(
        record, endingConditions(), evidence.requiredProgressCompleted,
        finalChoice, evidence.finalOperationCompleted,
    )
}

sealed interface CurrentRun {
    data class Active(val facts: RunFacts) : CurrentRun
    /** Completed facts and outcome have exactly one source, in the archive. */
    data class Completed(val runId: String) : CurrentRun
}

data class CompletedRun(
    val facts: RunFacts,
    val score: ChatScore,
    val ending: EndingId,
    val completedAtMillis: Long,
)

/**
 * Immutable local snapshot candidate. No storage, new-game command, clock, or ID generation.
 * Abandonment replaces Active with a new run ID without inserting a completion.
 * A completed run stays in completedRuns when another run begins.
 */
data class RunStartReceipt(val requestId: String, val expectedRunId: String, val newRunId: String)

class RunProgress(
    val owner: LocalRunOwner,
    val current: CurrentRun,
    completedRuns: Map<String, CompletedRun> = emptyMap(),
    val revision: Long = 0,
    val lastStart: RunStartReceipt? = null,
    val accountEvidence: AccountEndingConditions = AccountEndingConditions(),
) {
    val completedRuns: Map<String, CompletedRun> =
        Collections.unmodifiableMap(LinkedHashMap(completedRuns))

    /** Eligibility for a new choice uses the account ledger, not legacy run evidence. */
    internal fun specialChoiceConditions(): EndingConditions =
        currentFacts.endingConditions().copy(account = accountEvidence)

    val currentFacts: RunFacts
        get() = when (val run = current) {
            is CurrentRun.Active -> run.facts
            is CurrentRun.Completed -> completedRuns.getValue(run.runId).facts
        }
}
