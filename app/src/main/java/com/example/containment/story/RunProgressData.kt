package com.example.containment.story

/** Raw storage DTOs retain lists so conflicting duplicates cannot disappear in a Map/Set. */
data class StoredChatChoice(val dialogue: String, val choice: String)

data class StoredRunFacts(
    val runId: String,
    val tutorialCompleted: Boolean = false,
    val p1Completed: Boolean = false,
    val firstRecordViewed: Boolean = false,
    val pendingMessages: List<String> = emptyList(),
    val choices: List<StoredChatChoice> = emptyList(),
    val specialChoices: List<String> = emptyList(),
    val discoveredAtStart: List<String> = emptyList(),
    val evidence: RunEvidence = RunEvidence(),
    val finalChoice: String? = null,
    val scoreRulesVersion: Int = ChatScoreRules.VERSION,
    val endingRulesVersion: Int = EndingRules.VERSION,
    val introMessageRead: Boolean = false,
    val p2Completed: Boolean = false,
    val secondRecordViewed: Boolean = false,
    val p3Completed: Boolean = false,
    val thirdRecordViewed: Boolean = false,
    val p4Completed: Boolean = false,
    val p4ResultViewed: Boolean = false,
    val notificationMask: Int = 0,
)

data class StoredCompletedRun(
    val facts: StoredRunFacts,
    val trust: Int,
    val control: Int,
    val ending: String,
    val completedAtMillis: Long,
)

data class RunProgressData(
    val schemaVersion: Int = SCHEMA_VERSION,
    val localOwnerId: String,
    val activeRun: StoredRunFacts? = null,
    val completedRunReference: String? = null,
    val completedRuns: List<StoredCompletedRun> = emptyList(),
    val revision: Long = 0,
    val lastStart: RunStartReceipt? = null,
    val accountEvidence: AccountEndingConditions = AccountEndingConditions(),
) {
    companion object {
        /** Active binary format; v2 preparation payloads remain readable. */
        const val SCHEMA_VERSION = 9
    }
}

enum class RunDataError {
    UNSUPPORTED_SCHEMA, UNSUPPORTED_RULES, INVALID_ID, DUPLICATE_ENTRY,
    INVALID_PROGRESS, INVALID_SPECIAL, INVALID_REFERENCE, INVALID_COMPLETION,
    MALFORMED_FORMAT, UNSUPPORTED_PROGRESS,
}

class InvalidRunDataException(val reason: RunDataError) :
    IllegalArgumentException("Invalid run data: $reason")

/** Strict conversion boundary. Domain construction alone does not validate imported data. */
object RunProgressMapping {
    private fun invalid(reason: RunDataError): Nothing = throw InvalidRunDataException(reason)

    private fun id(value: String) {
        if (value.isBlank() || value.length > 128) invalid(RunDataError.INVALID_ID)
    }

    private inline fun <reified T : Enum<T>> enumId(value: String): T =
        enumValues<T>().firstOrNull { it.name == value } ?: invalid(RunDataError.INVALID_ID)

    private fun <T> unique(values: List<T>) {
        if (values.distinct().size != values.size) invalid(RunDataError.DUPLICATE_ENTRY)
    }

    private fun restoreFacts(data: StoredRunFacts): RunFacts {
        id(data.runId)
        if (data.scoreRulesVersion != ChatScoreRules.VERSION ||
            data.endingRulesVersion != EndingRules.VERSION
        ) invalid(RunDataError.UNSUPPORTED_RULES)
        // Inspect raw entries before constructing maps or sets.
        unique(data.choices.map { it.dialogue })
        unique(data.specialChoices)
        unique(data.discoveredAtStart)
        unique(data.pendingMessages)
        val choices = data.choices.map {
            enumId<DialogueId>(it.dialogue) to enumId<ChoiceId>(it.choice)
        }.toMap()
        val special = data.specialChoices.map { enumId<SpecialChoice>(it) }.toSet()
        val history = data.discoveredAtStart.map { enumId<EndingId>(it) }.toSet()
        val pending = data.pendingMessages.map { enumId<MessageId>(it) }
        if ((data.introMessageRead && !data.tutorialCompleted) ||
            (data.p1Completed && !data.tutorialCompleted) ||
            (data.firstRecordViewed && !data.p1Completed) ||
            (pending.isNotEmpty() && !data.firstRecordViewed) ||
            (data.p2Completed && !data.firstRecordViewed) ||
            (data.secondRecordViewed && !data.p2Completed) ||
            (MessageId.SECOND_UNKNOWN_MESSAGE in pending && !data.secondRecordViewed) ||
            (data.p3Completed && !data.secondRecordViewed) ||
            (data.thirdRecordViewed && !data.p3Completed) ||
            (data.p4Completed && !data.thirdRecordViewed) ||
            (MessageId.THIRD_UNKNOWN_MESSAGE in pending && !data.thirdRecordViewed) ||
            (data.p4ResultViewed && !data.p4Completed) ||
            (MessageId.FOURTH_UNKNOWN_MESSAGE in pending && !data.p4ResultViewed) ||
            (data.evidence.requiredProgressCompleted && !data.firstRecordViewed)
        ) invalid(RunDataError.INVALID_PROGRESS)
        if (data.notificationMask < 0 || data.notificationMask ushr MessageId.entries.size != 0) {
            invalid(RunDataError.INVALID_PROGRESS)
        }
        val facts = RunFacts(
            data.runId,
            ProgressSnapshot(
                ProgressState(
                    data.tutorialCompleted, data.p1Completed, data.firstRecordViewed,
                    data.p2Completed, data.secondRecordViewed,
                    data.p3Completed, data.thirdRecordViewed, data.p4Completed, data.p4ResultViewed,
                ),
                pending,
            ),
            ChatChoiceRecord(choices, special),
            RunStartHistory(history),
            data.evidence,
            data.finalChoice?.let { enumId<FinalChoice>(it) },
            data.scoreRulesVersion,
            data.endingRulesVersion,
            data.introMessageRead,
            data.notificationMask,
        )
        if (MessageId.entries.any { (data.notificationMask and (1 shl it.ordinal)) != 0 &&
                !WipAccessRules.canAccessMessage(facts.wip.progress, it) }) {
            invalid(RunDataError.INVALID_PROGRESS)
        }
        if (special.any { !EndingRules.specialAllowed(it, facts.record, facts.endingConditions()) }) {
            invalid(RunDataError.INVALID_SPECIAL)
        }
        if (facts.evidence.finalOperationCompleted && facts.finalChoice == null) {
            invalid(RunDataError.INVALID_COMPLETION)
        }
        return facts
    }

    fun restore(data: RunProgressData): RunProgress {
        if (data.schemaVersion !in 2..RunProgressData.SCHEMA_VERSION) invalid(RunDataError.UNSUPPORTED_SCHEMA)
        if (data.revision < 0 || (data.schemaVersion == 2 && (data.revision != 0L || data.lastStart != null))) {
            invalid(RunDataError.INVALID_PROGRESS)
        }
        if (data.schemaVersion < 4 &&
            (data.activeRun?.introMessageRead == true || data.completedRuns.any { it.facts.introMessageRead })
        ) invalid(RunDataError.INVALID_PROGRESS)
        if (data.schemaVersion < 5 && (data.activeRun?.let { it.p2Completed || it.secondRecordViewed } == true ||
                data.completedRuns.any { it.facts.p2Completed || it.facts.secondRecordViewed })
        ) invalid(RunDataError.INVALID_PROGRESS)
        if (data.schemaVersion < 6 && (data.activeRun?.let { it.p3Completed || it.thirdRecordViewed } == true ||
                data.completedRuns.any { it.facts.p3Completed || it.facts.thirdRecordViewed })
        ) invalid(RunDataError.INVALID_PROGRESS)
        if (data.schemaVersion < 7 && data.accountEvidence != AccountEndingConditions()) {
            invalid(RunDataError.INVALID_PROGRESS)
        }
        if (data.schemaVersion < 8 && (data.activeRun?.p4Completed == true ||
                data.completedRuns.any { it.facts.p4Completed })
        ) invalid(RunDataError.INVALID_PROGRESS)
        if (data.schemaVersion < 9 && (data.activeRun?.p4ResultViewed == true ||
                data.completedRuns.any { it.facts.p4ResultViewed })
        ) invalid(RunDataError.INVALID_PROGRESS)
        if (data.schemaVersion < 9 && (data.activeRun?.notificationMask?.let { it != 0 } == true ||
                data.completedRuns.any { it.facts.notificationMask != 0 })) invalid(RunDataError.INVALID_PROGRESS)
        id(data.localOwnerId)
        if ((data.activeRun == null) == (data.completedRunReference == null)) {
            invalid(RunDataError.INVALID_REFERENCE)
        }
        unique(data.completedRuns.map { it.facts.runId })
        val completed = data.completedRuns.map { saved ->
            val facts = restoreFacts(saved.facts)
            val result = EndingRules.evaluate(facts.endingInput())
            if (saved.completedAtMillis < 0 || result !is EndingResult.Determined ||
                result.ending != enumId<EndingId>(saved.ending) ||
                result.score != ChatScore(saved.trust, saved.control)
            ) invalid(RunDataError.INVALID_COMPLETION)
            facts.runId to CompletedRun(facts, result.score, result.ending, saved.completedAtMillis)
        }.toMap()
        val current = data.activeRun?.let {
            val facts = restoreFacts(it)
            if (facts.runId in completed) invalid(RunDataError.INVALID_REFERENCE)
            // A completed operation must be committed together with its archive entry.
            if (facts.evidence.finalOperationCompleted) invalid(RunDataError.INVALID_COMPLETION)
            CurrentRun.Active(facts)
        } ?: run {
            val reference = data.completedRunReference!!
            id(reference)
            if (reference !in completed) invalid(RunDataError.INVALID_REFERENCE)
            CurrentRun.Completed(reference)
        }
        data.lastStart?.let {
            id(it.requestId)
            id(it.expectedRunId)
            id(it.newRunId)
            val currentId = when (current) {
                is CurrentRun.Active -> current.facts.runId
                is CurrentRun.Completed -> current.runId
            }
            if (it.expectedRunId == it.newRunId || it.newRunId != currentId) {
                invalid(RunDataError.INVALID_REFERENCE)
            }
        }
        val progress = RunProgress(
            LocalRunOwner(data.localOwnerId), current, completed, data.revision, data.lastStart, data.accountEvidence,
        )
        val runEvidence = progress.currentFacts.evidence
        if (current is CurrentRun.Active &&
            (data.accountEvidence.weatherClueOwned && !runEvidence.weatherClue ||
                data.accountEvidence.otherRecordLinked && !runEvidence.otherRecordLinked)
        ) invalid(RunDataError.INVALID_PROGRESS)
        return progress
    }

    private fun storeFacts(facts: RunFacts) = StoredRunFacts(
        runId = facts.runId,
        tutorialCompleted = facts.wip.progress.tutorialCompleted,
        p1Completed = facts.wip.progress.p1Completed,
        firstRecordViewed = facts.wip.progress.firstRecordViewed,
        pendingMessages = facts.wip.pendingMessages.map { it.name },
        choices = facts.record.choices.entries.sortedBy { it.key.ordinal }
            .map { StoredChatChoice(it.key.name, it.value.name) },
        specialChoices = facts.record.specialChoices.sortedBy { it.ordinal }.map { it.name },
        discoveredAtStart = facts.runStartHistory.discoveredEndings.sortedBy { it.ordinal }.map { it.name },
        evidence = facts.evidence,
        finalChoice = facts.finalChoice?.name,
        scoreRulesVersion = facts.scoreRulesVersion,
        endingRulesVersion = facts.endingRulesVersion,
        introMessageRead = facts.introMessageRead,
        p2Completed = facts.wip.progress.p2Completed,
        secondRecordViewed = facts.wip.progress.secondRecordViewed,
        p3Completed = facts.wip.progress.p3Completed,
        thirdRecordViewed = facts.wip.progress.thirdRecordViewed,
        p4Completed = facts.wip.progress.p4Completed,
        p4ResultViewed = facts.wip.progress.p4ResultViewed,
        notificationMask = facts.notificationMask,
    )

    fun store(progress: RunProgress): RunProgressData {
        val data = RunProgressData(
            localOwnerId = progress.owner.id,
            revision = progress.revision,
            lastStart = progress.lastStart,
            accountEvidence = progress.accountEvidence,
            activeRun = (progress.current as? CurrentRun.Active)?.let { storeFacts(it.facts) },
            completedRunReference = (progress.current as? CurrentRun.Completed)?.runId,
            completedRuns = progress.completedRuns.entries.sortedBy { it.key }.map { (key, value) ->
                if (key != value.facts.runId) invalid(RunDataError.INVALID_REFERENCE)
                StoredCompletedRun(
                    storeFacts(value.facts), value.score.trust, value.score.control,
                    value.ending.name, value.completedAtMillis,
                )
            },
        )
        restore(data)
        return data
    }

    /** Pure v1 candidate conversion: no file access, writes, clock, or random IDs. */
    fun fromV1(data: ProgressData, runId: String, localOwnerId: String): RunProgress {
        if (data.version != 1) invalid(RunDataError.UNSUPPORTED_SCHEMA)
        return restore(RunProgressData(
            localOwnerId = localOwnerId,
            activeRun = StoredRunFacts(
                runId = runId,
                tutorialCompleted = data.tutorialCompleted,
                p1Completed = data.p1Completed,
                firstRecordViewed = data.firstRecordViewed,
                p2Completed = data.p2Completed,
                secondRecordViewed = data.secondRecordViewed,
                p3Completed = data.p3Completed,
                thirdRecordViewed = data.thirdRecordViewed,
                pendingMessages = data.pendingMessages,
            ),
        ))
    }
}
