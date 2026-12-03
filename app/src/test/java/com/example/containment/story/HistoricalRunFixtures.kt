package com.example.containment.story

/** Persisted pre-access-policy records, not a route for new choices through production APIs. */
internal object HistoricalRunFixtures {
    fun active(): RunProgress = RunProgressMapping.restore(RunProgressData(
        localOwnerId = "historical-owner",
        activeRun = StoredRunFacts(
            "historical-run", tutorialCompleted = true, p1Completed = true,
            firstRecordViewed = true,
            choices = DialogueId.entries.map { StoredChatChoice(it.name, ChoiceId.A.name) },
        ),
    ))

    /** No P4 facts; v7 ends before the empty v8 P4 list and v9 P4 result list. */
    fun v7(progress: RunProgress): ByteArray {
        require(!progress.currentFacts.wip.progress.p4Completed)
        require(!progress.currentFacts.wip.progress.p4ResultViewed)
        val bytes = RunProgressCodec.encode(progress)
        return bytes.copyOf(bytes.size - 12).also { it[7] = 7 }
    }

    /** No account ledger; v6 ends before the two v7 evidence flags. */
    fun v6(progress: RunProgress): ByteArray {
        require(progress.accountEvidence == AccountEndingConditions())
        val bytes = v7(progress)
        return bytes.copyOf(bytes.size - 2).also { it[7] = 6 }
    }

    /** No P3 facts; v5 ends before the v6 P3 list. */
    fun v5(progress: RunProgress): ByteArray {
        require(!progress.currentFacts.wip.progress.p3Completed)
        require(progress.completedRuns.values.none { it.facts.wip.progress.p3Completed })
        val bytes = v6(progress)
        return bytes.copyOf(bytes.size - 4).also { it[7] = 5 }
    }

    /** No P2 facts; v4 ends before the v5 P2 list. */
    fun v4(progress: RunProgress): ByteArray {
        require(!progress.currentFacts.wip.progress.p2Completed)
        require(progress.completedRuns.values.none { it.facts.wip.progress.p2Completed })
        val bytes = v5(progress)
        return bytes.copyOf(bytes.size - 4).also { it[7] = 4 }
    }

    /** All facts must have an unconfirmed intro; v3 has no v4 ID-list tail. */
    fun v3(progress: RunProgress): ByteArray {
        require(!progress.currentFacts.introMessageRead)
        require(progress.completedRuns.values.none { it.facts.introMessageRead })
        val bytes = v4(progress)
        return bytes.copyOf(bytes.size - 4).also { it[7] = 3 }
    }
}
