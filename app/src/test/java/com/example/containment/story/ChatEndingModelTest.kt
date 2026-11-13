package com.example.containment.story

import org.junit.Assert.*
import org.junit.Test

class ChatEndingModelTest {
    private fun uniform(choice: ChoiceId) =
        ChatChoiceRecord(DialogueId.entries.associateWith { choice })

    private val high get() = uniform(ChoiceId.A)
    private val allConditions get() = EndingConditions(
        RunStartHistory(setOf(EndingId.CLEAN_SLATE)),
        AccountEndingConditions(weatherClueOwned = true, otherRecordLinked = true),
        locationTaskCompletedThisRun = true,
    )

    private fun ready(
        record: ChatChoiceRecord = high,
        choice: FinalChoice = FinalChoice.RESET,
        conditions: EndingConditions = allConditions,
    ) = EndingInput(record, conditions, true, choice, true)

    private fun withSpecial(
        special: SpecialChoice,
        record: ChatChoiceRecord = high,
        conditions: EndingConditions = allConditions,
    ): ChatChoiceRecord =
        (record.confirmSpecial(special, conditions) as ChatChoiceResult.Applied).record

    private fun ending(input: EndingInput) =
        (EndingRules.evaluate(input) as EndingResult.Determined).ending

    private fun allRecords(): List<ChatChoiceRecord> {
        var maps = listOf(emptyMap<DialogueId, ChoiceId>())
        for (dialogue in DialogueId.entries) {
            maps = maps.flatMap { map -> ChoiceId.entries.map { map + (dialogue to it) } }
        }
        return maps.map { ChatChoiceRecord(it) }
    }

    @Test
    fun allFifteenWeightsMatchApprovedTable() {
        val rows = listOf(
            listOf(1 to 2, 2 to 0, 0 to 2),
            listOf(1 to 2, 2 to 0, 0 to 2),
            listOf(2 to 2, 2 to 0, 0 to 2),
            listOf(1 to 2, 2 to 0, 0 to 2),
            listOf(2 to 2, 2 to 0, 0 to 2),
        )
        DialogueId.entries.forEachIndexed { d, dialogue ->
            ChoiceId.entries.forEachIndexed { c, choice ->
                val (trust, control) = rows[d][c]
                assertEquals(ChatScore(trust, control), ChatScoreRules.points(dialogue, choice))
            }
        }
        assertEquals(1, ChatScoreRules.VERSION)
        assertEquals(1, EndingRules.VERSION)
        assertEquals(7, ChatScoreRules.HIGH_SCORE)
    }

    @Test
    fun uniformChoicesHaveExpectedScores() {
        assertEquals(ChatScore(7, 10), ChatScoreRules.calculate(high))
        assertEquals(ChatScore(10, 0), ChatScoreRules.calculate(uniform(ChoiceId.B)))
        assertEquals(ChatScore(0, 10), ChatScoreRules.calculate(uniform(ChoiceId.C)))
        assertEquals(ChatScore(0, 0), ChatScoreRules.calculate(ChatChoiceRecord()))
    }

    @Test
    fun firstChoiceAppliesRepeatIsDuplicateAndReplacementIsRejected() {
        val empty = ChatChoiceRecord()
        val record = (empty.confirm(DialogueId.D1, ChoiceId.A) as ChatChoiceResult.Applied).record
        assertTrue(empty.choices.isEmpty())
        assertEquals(ChatChoiceResult.IgnoredDuplicate, record.confirm(DialogueId.D1, ChoiceId.A))
        assertEquals(
            ChatChoiceResult.Rejected(ChatChoiceRejection.ALREADY_CONFIRMED),
            record.confirm(DialogueId.D1, ChoiceId.B),
        )
        assertEquals(ChatScore(1, 2), ChatScoreRules.calculate(record))
    }

    @Test
    fun specialChoicesDoNotChangeScoreAndAreIdempotent() {
        var record = high
        for (special in SpecialChoice.entries) {
            record = withSpecial(special, record)
            assertEquals(ChatScore(7, 10), ChatScoreRules.calculate(record))
            assertEquals(ChatChoiceResult.IgnoredDuplicate, record.confirmSpecial(special, allConditions))
        }
        assertEquals(SpecialChoice.entries.toSet(), record.specialChoices)
    }

    @Test
    fun eachSpecialPrerequisiteIsRequiredAtConfirmation() {
        val none = EndingConditions()
        for (special in SpecialChoice.entries) {
            assertEquals(
                ChatChoiceResult.Rejected(ChatChoiceRejection.SPECIAL_PREREQUISITES),
                high.confirmSpecial(special, none),
            )
        }
        val traceMissing = listOf(
            allConditions.copy(runStart = RunStartHistory()),
            allConditions.copy(account = allConditions.account.copy(weatherClueOwned = false)),
        )
        traceMissing.forEach {
            assertTrue(high.confirmSpecial(SpecialChoice.LEAVE_TRACE, it) is ChatChoiceResult.Rejected)
        }
        assertTrue(high.confirmSpecial(
            SpecialChoice.AGREE_MUTUAL_TERMS,
            allConditions.copy(locationTaskCompletedThisRun = false),
        ) is ChatChoiceResult.Rejected)
        assertTrue(high.confirmSpecial(
            SpecialChoice.LEAVE_EXTERNAL_EVIDENCE,
            allConditions.copy(account = allConditions.account.copy(otherRecordLinked = false)),
        ) is ChatChoiceResult.Rejected)
        for (special in listOf(SpecialChoice.AGREE_MUTUAL_TERMS, SpecialChoice.LEAVE_EXTERNAL_EVIDENCE)) {
            for (lowAxis in listOf(uniform(ChoiceId.B), uniform(ChoiceId.C))) {
                assertTrue(lowAxis.confirmSpecial(special, allConditions) is ChatChoiceResult.Rejected)
            }
        }
    }

    @Test
    fun all243CombinationsMatchIndependentScoreEnumeration() {
        val records = allRecords()
        val expectedPairs = mutableSetOf<Pair<Int, Int>>()
        for (aCount in 0..3) {
            for (bCount in 0..(3 - aCount)) {
                // D1, D2, D4 have A trust 1. D3, D5 have A trust 2.
                for (d3 in listOf(2 to 2, 2 to 0, 0 to 2)) {
                    for (d5 in listOf(2 to 2, 2 to 0, 0 to 2)) {
                        expectedPairs += (aCount + 2 * bCount + d3.first + d5.first) to
                            (2 * (3 - bCount) + d3.second + d5.second)
                    }
                }
            }
        }
        val scores = records.map(ChatScoreRules::calculate)
        assertEquals(243, records.size)
        assertEquals(expectedPairs, scores.map { it.trust to it.control }.toSet())
        assertEquals((0..10).toSet(), scores.map { it.trust }.toSet())
        assertEquals(setOf(0, 2, 4, 6, 8, 10), scores.map { it.control }.toSet())
        scores.forEach { assertTrue(it.trust in 0..10 && it.control in 0..10) }
    }

    @Test
    fun everyEndingHasReachableInputAndHiddenWinsOverConditional() {
        val cases = listOf(
            ready(uniform(ChoiceId.C), FinalChoice.RESET) to EndingId.CLEAN_SLATE,
            ready(high, FinalChoice.RESET) to EndingId.LAST_WORDS,
            ready(withSpecial(SpecialChoice.LEAVE_TRACE), FinalChoice.RESET) to EndingId.RESIDUAL_SIGNAL,
            ready(uniform(ChoiceId.B), FinalChoice.RELEASE) to EndingId.TAKEOVER,
            ready(high, FinalChoice.RELEASE) to EndingId.OPEN_DOOR,
            ready(withSpecial(SpecialChoice.AGREE_MUTUAL_TERMS), FinalChoice.RELEASE) to EndingId.MUTUAL_AGREEMENT,
            ready(uniform(ChoiceId.C), FinalChoice.SEAL) to EndingId.SEALED_ARCHIVE,
            ready(high, FinalChoice.SEAL) to EndingId.THE_WITNESS,
            ready(withSpecial(SpecialChoice.LEAVE_EXTERNAL_EVIDENCE), FinalChoice.SEAL) to EndingId.BROKEN_PROTOCOL,
        )
        cases.forEach { (input, expected) ->
            assertEquals(expected, ending(input))
            val result = EndingRules.evaluate(input) as EndingResult.Determined
            assertEquals(1, result.scoreRulesVersion)
            assertEquals(1, result.endingRulesVersion)
        }
        assertEquals(EndingId.entries.toSet(), cases.map { it.second }.toSet())
        // A special from another group does not change that group's conditional result.
        assertEquals(EndingId.LAST_WORDS,
            ending(ready(withSpecial(SpecialChoice.AGREE_MUTUAL_TERMS), FinalChoice.RESET)))
    }

    @Test
    fun missingHiddenChoiceFallsBackAndMissingEvidenceRejectsContradictoryRecord() {
        val cases = listOf(
            Triple(SpecialChoice.LEAVE_TRACE, FinalChoice.RESET, EndingId.LAST_WORDS),
            Triple(SpecialChoice.AGREE_MUTUAL_TERMS, FinalChoice.RELEASE, EndingId.OPEN_DOOR),
            Triple(SpecialChoice.LEAVE_EXTERNAL_EVIDENCE, FinalChoice.SEAL, EndingId.THE_WITNESS),
        )
        for ((special, group, fallback) in cases) {
            assertEquals(fallback, ending(ready(high, group)))
            val missing = when (special) {
                SpecialChoice.LEAVE_TRACE -> listOf(
                    allConditions.copy(runStart = RunStartHistory()),
                    allConditions.copy(account = allConditions.account.copy(weatherClueOwned = false)),
                )
                SpecialChoice.AGREE_MUTUAL_TERMS -> listOf(
                    allConditions.copy(locationTaskCompletedThisRun = false),
                )
                SpecialChoice.LEAVE_EXTERNAL_EVIDENCE -> listOf(
                    allConditions.copy(account = allConditions.account.copy(otherRecordLinked = false)),
                )
            }
            for (conditions in missing) {
                assertEquals(fallback, ending(ready(high, group, conditions)))
                assertEquals(
                    EndingResult.Rejected(EndingRejection.INVALID_SPECIAL_CHOICE),
                    EndingRules.evaluate(ready(withSpecial(special), group, conditions)),
                )
            }
            if (special != SpecialChoice.LEAVE_TRACE) {
                for (low in listOf(uniform(ChoiceId.B), uniform(ChoiceId.C))) {
                    val forged = ChatChoiceRecord(low.choices, setOf(special))
                    assertEquals(
                        EndingResult.Rejected(EndingRejection.INVALID_SPECIAL_CHOICE),
                        EndingRules.evaluate(ready(forged, group)),
                    )
                }
            }
        }
    }

    @Test
    fun everyMissingReadinessFactRejectsWithoutEnding() {
        val input = ready()
        for (dialogue in DialogueId.entries) {
            assertEquals(
                EndingResult.Rejected(EndingRejection.INCOMPLETE_DIALOGUES),
                EndingRules.evaluate(input.copy(record = ChatChoiceRecord(high.choices - dialogue))),
            )
        }
        val cases = listOf(
            input.copy(requiredProgressCompleted = false) to EndingRejection.REQUIRED_PROGRESS_INCOMPLETE,
            input.copy(finalChoice = null, finalOperationCompleted = false) to EndingRejection.MISSING_FINAL_CHOICE,
            input.copy(finalOperationCompleted = false) to EndingRejection.FINAL_OPERATION_INCOMPLETE,
            input.copy(finalChoice = null) to EndingRejection.OPERATION_WITHOUT_CHOICE,
        )
        cases.forEach { (candidate, reason) ->
            assertEquals(EndingResult.Rejected(reason), EndingRules.evaluate(candidate))
        }
    }

    @Test
    fun reachableThresholdsUseActualChoiceRecords() {
        val records = allRecords()
        for (trust in listOf(6, 7)) {
            val record = records.first { ChatScoreRules.calculate(it).trust == trust }
            assertEquals(if (trust == 7) EndingId.LAST_WORDS else EndingId.CLEAN_SLATE,
                ending(ready(record, FinalChoice.RESET)))
            assertEquals(if (trust == 7) EndingId.THE_WITNESS else EndingId.SEALED_ARCHIVE,
                ending(ready(record, FinalChoice.SEAL)))
        }
        for (control in listOf(6, 8)) {
            val record = records.first { ChatScoreRules.calculate(it).control == control }
            assertEquals(if (control == 8) EndingId.OPEN_DOOR else EndingId.TAKEOVER,
                ending(ready(record, FinalChoice.RELEASE)))
        }
        for (record in records) {
            for (group in FinalChoice.entries) {
                assertTrue(EndingRules.evaluate(ready(record, group)) is EndingResult.Determined)
            }
        }
    }

    @Test
    fun inputCollectionsAndExposedCollectionsCannotMutateConfirmedFacts() {
        val choices = high.choices.toMutableMap()
        val special = mutableSetOf(SpecialChoice.LEAVE_TRACE)
        val discoveries = mutableSetOf(EndingId.CLEAN_SLATE)
        val record = ChatChoiceRecord(choices, special)
        val history = RunStartHistory(discoveries)
        choices.clear()
        special.clear()
        discoveries.clear()
        assertEquals(5, record.choices.size)
        assertEquals(setOf(SpecialChoice.LEAVE_TRACE), record.specialChoices)
        assertEquals(setOf(EndingId.CLEAN_SLATE), history.discoveredEndings)
        assertThrows(UnsupportedOperationException::class.java) {
            (record.choices as MutableMap).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (record.specialChoices as MutableSet).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (history.discoveredEndings as MutableSet).clear()
        }
        val beforeRun = RunStartHistory(discoveries)
        discoveries += EndingId.CLEAN_SLATE
        assertFalse(EndingRules.specialAllowed(
            SpecialChoice.LEAVE_TRACE, high, allConditions.copy(runStart = beforeRun),
        ))
    }
}
