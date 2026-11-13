package com.example.containment.story

import java.util.Collections

enum class DialogueId { D1, D2, D3, D4, D5 }
enum class ChoiceId { A, B, C }
enum class SpecialChoice { LEAVE_TRACE, AGREE_MUTUAL_TERMS, LEAVE_EXTERNAL_EVIDENCE }

data class ChatScore(val trust: Int, val control: Int)

/** Versioned rules, independent of UI, persistence, and dialogue text. */
object ChatScoreRules {
    const val VERSION = 1
    const val HIGH_SCORE = 7

    fun points(dialogue: DialogueId, choice: ChoiceId): ChatScore = when (choice) {
        ChoiceId.A -> ChatScore(
            if (dialogue == DialogueId.D3 || dialogue == DialogueId.D5) 2 else 1,
            2,
        )
        ChoiceId.B -> ChatScore(2, 0)
        ChoiceId.C -> ChatScore(0, 2)
    }

    fun calculate(record: ChatChoiceRecord): ChatScore =
        record.choices.entries.fold(ChatScore(0, 0)) { total, (dialogue, choice) ->
            val points = points(dialogue, choice)
            ChatScore(total.trust + points.trust, total.control + points.control)
        }
}

/**
 * Immutable facts for a single run. Inputs are defensively copied, including on restoration.
 * This is a pure transition model for already unlocked dialogue, not a UI entry point.
 * The integration owner must serialize accepted transitions and check dialogue access.
 */
class ChatChoiceRecord(
    choices: Map<DialogueId, ChoiceId> = emptyMap(),
    specialChoices: Set<SpecialChoice> = emptySet(),
) {
    val choices: Map<DialogueId, ChoiceId> =
        Collections.unmodifiableMap(LinkedHashMap(choices))
    val specialChoices: Set<SpecialChoice> =
        Collections.unmodifiableSet(LinkedHashSet(specialChoices))

    fun confirm(dialogue: DialogueId, choice: ChoiceId): ChatChoiceResult {
        val previous = choices[dialogue]
        if (previous == choice) return ChatChoiceResult.IgnoredDuplicate
        if (previous != null) return ChatChoiceResult.Rejected(ChatChoiceRejection.ALREADY_CONFIRMED)
        return ChatChoiceResult.Applied(ChatChoiceRecord(choices + (dialogue to choice), specialChoices))
    }

    /** Special facts require independently verified prerequisites, never inferred API success. */
    fun confirmSpecial(choice: SpecialChoice, conditions: EndingConditions): ChatChoiceResult {
        if (!EndingRules.specialAllowed(choice, this, conditions)) {
            return ChatChoiceResult.Rejected(ChatChoiceRejection.SPECIAL_PREREQUISITES)
        }
        if (choice in specialChoices) return ChatChoiceResult.IgnoredDuplicate
        return ChatChoiceResult.Applied(ChatChoiceRecord(choices, specialChoices + choice))
    }
}

enum class ChatChoiceRejection { ALREADY_CONFIRMED, SPECIAL_PREREQUISITES }

sealed interface ChatChoiceResult {
    data class Applied(val record: ChatChoiceRecord) : ChatChoiceResult
    data object IgnoredDuplicate : ChatChoiceResult
    data class Rejected(val reason: ChatChoiceRejection) : ChatChoiceResult
}
