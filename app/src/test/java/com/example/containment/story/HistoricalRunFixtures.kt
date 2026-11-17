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

    /** No P2 facts; v4 ends before the v5 P2 list. */
    fun v4(progress: RunProgress): ByteArray {
        require(!progress.currentFacts.wip.progress.p2Completed)
        require(progress.completedRuns.values.none { it.facts.wip.progress.p2Completed })
        val bytes = RunProgressCodec.encode(progress)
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
