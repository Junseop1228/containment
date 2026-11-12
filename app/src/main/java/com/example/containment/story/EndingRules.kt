package com.example.containment.story

import java.util.Collections

enum class FinalChoice { RESET, RELEASE, SEAL }
enum class EndingId {
    CLEAN_SLATE, LAST_WORDS, RESIDUAL_SIGNAL,
    TAKEOVER, OPEN_DOOR, MUTUAL_AGREEMENT,
    SEALED_ARCHIVE, THE_WITNESS, BROKEN_PROTOCOL,
}

/** Capture once before the run starts; never replace with the live account collection. */
class RunStartHistory(discoveredEndings: Set<EndingId> = emptySet()) {
    val discoveredEndings: Set<EndingId> =
        Collections.unmodifiableSet(LinkedHashSet(discoveredEndings))
}

/** Verified account facts now, separate from the immutable run-start history. */
data class AccountEndingConditions(
    val weatherClueOwned: Boolean = false,
    val otherRecordLinked: Boolean = false,
)

data class EndingConditions(
    val runStart: RunStartHistory = RunStartHistory(),
    val account: AccountEndingConditions = AccountEndingConditions(),
    val locationTaskCompletedThisRun: Boolean = false,
)

/** Completion flags must come from confirmed progression/operation events in later integration. */
data class EndingInput(
    val record: ChatChoiceRecord,
    val conditions: EndingConditions = EndingConditions(),
    val requiredProgressCompleted: Boolean = false,
    val finalChoice: FinalChoice? = null,
    val finalOperationCompleted: Boolean = false,
)

enum class EndingRejection {
    INCOMPLETE_DIALOGUES, REQUIRED_PROGRESS_INCOMPLETE, MISSING_FINAL_CHOICE,
    FINAL_OPERATION_INCOMPLETE, OPERATION_WITHOUT_CHOICE, INVALID_SPECIAL_CHOICE,
}

sealed interface EndingResult {
    data class Determined(
        val ending: EndingId,
        val score: ChatScore,
        val scoreRulesVersion: Int = ChatScoreRules.VERSION,
        val endingRulesVersion: Int = EndingRules.VERSION,
    ) : EndingResult

    data class Rejected(val reason: EndingRejection) : EndingResult
}

/** Pure narrative outcome calculation, not the physical final-operation judge. */
object EndingRules {
    const val VERSION = 1

    fun specialAllowed(
        choice: SpecialChoice,
        record: ChatChoiceRecord,
        conditions: EndingConditions,
    ): Boolean {
        val score = ChatScoreRules.calculate(record)
        val bothHigh = score.trust >= ChatScoreRules.HIGH_SCORE &&
            score.control >= ChatScoreRules.HIGH_SCORE
        return when (choice) {
            SpecialChoice.LEAVE_TRACE ->
                EndingId.CLEAN_SLATE in conditions.runStart.discoveredEndings &&
                    conditions.account.weatherClueOwned
            SpecialChoice.AGREE_MUTUAL_TERMS ->
                bothHigh && conditions.locationTaskCompletedThisRun
            SpecialChoice.LEAVE_EXTERNAL_EVIDENCE ->
                bothHigh && conditions.account.otherRecordLinked
        }
    }

    fun evaluate(input: EndingInput): EndingResult {
        fun reject(reason: EndingRejection) = EndingResult.Rejected(reason)
        if (input.finalOperationCompleted && input.finalChoice == null) {
            return reject(EndingRejection.OPERATION_WITHOUT_CHOICE)
        }
        if (input.record.specialChoices.any { !specialAllowed(it, input.record, input.conditions) }) {
            return reject(EndingRejection.INVALID_SPECIAL_CHOICE)
        }
        if (!DialogueId.entries.all { it in input.record.choices }) {
            return reject(EndingRejection.INCOMPLETE_DIALOGUES)
        }
        if (!input.requiredProgressCompleted) {
            return reject(EndingRejection.REQUIRED_PROGRESS_INCOMPLETE)
        }
        val choice = input.finalChoice ?: return reject(EndingRejection.MISSING_FINAL_CHOICE)
        if (!input.finalOperationCompleted) {
            return reject(EndingRejection.FINAL_OPERATION_INCOMPLETE)
        }
        val score = ChatScoreRules.calculate(input.record)
        val trustHigh = score.trust >= ChatScoreRules.HIGH_SCORE
        val controlHigh = score.control >= ChatScoreRules.HIGH_SCORE
        val special = input.record.specialChoices
        val ending = when (choice) {
            FinalChoice.RESET -> when {
                SpecialChoice.LEAVE_TRACE in special -> EndingId.RESIDUAL_SIGNAL
                trustHigh -> EndingId.LAST_WORDS
                else -> EndingId.CLEAN_SLATE
            }
            FinalChoice.RELEASE -> when {
                SpecialChoice.AGREE_MUTUAL_TERMS in special -> EndingId.MUTUAL_AGREEMENT
                controlHigh -> EndingId.OPEN_DOOR
                else -> EndingId.TAKEOVER
            }
            FinalChoice.SEAL -> when {
                SpecialChoice.LEAVE_EXTERNAL_EVIDENCE in special -> EndingId.BROKEN_PROTOCOL
                trustHigh -> EndingId.THE_WITNESS
                else -> EndingId.SEALED_ARCHIVE
            }
        }
        return EndingResult.Determined(ending, score)
    }
}
