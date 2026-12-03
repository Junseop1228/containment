package com.example.containment.story

import org.junit.Assert.*
import org.junit.Test

class RunProgressCodecTest {
    private fun active() = StoredRunFacts(
        runId = "run-2",
        tutorialCompleted = true,
        p1Completed = true,
        firstRecordViewed = true,
        pendingMessages = listOf(MessageId.FIRST_UNKNOWN_MESSAGE.name),
        choices = DialogueId.entries.map { StoredChatChoice(it.name, ChoiceId.A.name) },
        specialChoices = listOf(SpecialChoice.LEAVE_TRACE.name),
        discoveredAtStart = listOf(EndingId.CLEAN_SLATE.name),
        evidence = RunEvidence(weatherClue = true),
        finalChoice = FinalChoice.RESET.name,
    )

    private fun completion() = StoredCompletedRun(
        facts = active().copy(
            runId = "run-1",
            specialChoices = emptyList(),
            discoveredAtStart = emptyList(),
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
        ),
        trust = 7,
        control = 10,
        ending = EndingId.LAST_WORDS.name,
        completedAtMillis = 1234L,
    )

    private fun data() = RunProgressData(
        localOwnerId = "local-owner",
        activeRun = active(),
        completedRuns = listOf(completion()),
    )

    private fun reject(reason: RunDataError, data: RunProgressData) {
        val error = assertThrows(InvalidRunDataException::class.java) {
            RunProgressMapping.restore(data)
        }
        assertEquals(reason, error.reason)
    }

    @Test
    fun v4IntroFactsRoundTripAndOldDtoCannotClaimMissingFacts() {
        val stored = data().copy(
            activeRun = active().copy(introMessageRead = true),
            completedRuns = listOf(completion().copy(facts = completion().facts.copy(introMessageRead = true))),
        )
        val progress = RunProgressMapping.restore(stored)
        assertEquals(stored, RunProgressMapping.store(
            RunProgressCodec.decode(RunProgressCodec.encode(progress))))
        for (version in listOf(2, 3)) {
            reject(RunDataError.INVALID_PROGRESS, stored.copy(schemaVersion = version))
        }
        reject(RunDataError.INVALID_PROGRESS, stored.copy(
            activeRun = active().copy(tutorialCompleted = false, introMessageRead = true),
        ))
    }

    @Test
    fun activeAndArchiveRoundTripPreservesFactsAndRecalculatesScore() {
        val stored = data()
        val restored = RunProgressCodec.decode(RunProgressCodec.encode(RunProgressMapping.restore(stored)))
        assertEquals(stored, RunProgressMapping.store(restored))
        assertEquals(ChatScore(7, 10), ChatScoreRules.calculate(restored.currentFacts.record))
        assertEquals(ProgressState(true, true, true), restored.currentFacts.wip.progress)
        assertEquals(listOf(MessageId.FIRST_UNKNOWN_MESSAGE), restored.currentFacts.wip.pendingMessages)
        assertEquals("local-owner", restored.owner.id)
        assertEquals(1234L, restored.completedRuns.getValue("run-1").completedAtMillis)
    }

    @Test
    fun completedCurrentContainsOnlyReferenceToArchiveOutcome() {
        val stored = data().copy(activeRun = null, completedRunReference = "run-1")
        val restored = RunProgressCodec.decode(RunProgressCodec.encode(RunProgressMapping.restore(stored)))
        assertEquals(CurrentRun.Completed("run-1"), restored.current)
        assertSame(restored.completedRuns.getValue("run-1").facts, restored.currentFacts)
        assertEquals(stored, RunProgressMapping.store(restored))
    }

    @Test
    fun missingAndContradictorySpecialEvidenceIsRejected() {
        for (facts in listOf(
            active().copy(evidence = RunEvidence()),
            active().copy(discoveredAtStart = emptyList()),
            active().copy(
                specialChoices = listOf(SpecialChoice.AGREE_MUTUAL_TERMS.name),
                evidence = RunEvidence(locationTaskCompleted = false),
            ),
            active().copy(
                specialChoices = listOf(SpecialChoice.LEAVE_EXTERNAL_EVIDENCE.name),
                evidence = RunEvidence(otherRecordLinked = false),
            ),
            active().copy(
                choices = DialogueId.entries.map { StoredChatChoice(it.name, ChoiceId.B.name) },
                specialChoices = listOf(SpecialChoice.AGREE_MUTUAL_TERMS.name),
                evidence = RunEvidence(locationTaskCompleted = true),
            ),
        )) reject(RunDataError.INVALID_SPECIAL, data().copy(activeRun = facts))
    }

    @Test
    fun conflictingOrRepeatedRawEntriesAreRejectedBeforeCollectionConversion() {
        val first = active().choices.first()
        for (duplicate in listOf(first, first.copy(choice = ChoiceId.B.name))) {
            reject(RunDataError.DUPLICATE_ENTRY,
                data().copy(activeRun = active().copy(choices = active().choices + duplicate)))
        }
        reject(RunDataError.DUPLICATE_ENTRY,
            data().copy(activeRun = active().copy(specialChoices = active().specialChoices + active().specialChoices)))
        reject(RunDataError.DUPLICATE_ENTRY,
            data().copy(activeRun = active().copy(discoveredAtStart = listOf("CLEAN_SLATE", "CLEAN_SLATE"))))
        reject(RunDataError.DUPLICATE_ENTRY,
            data().copy(activeRun = active().copy(pendingMessages = listOf("FIRST_UNKNOWN_MESSAGE", "FIRST_UNKNOWN_MESSAGE"))))
        reject(RunDataError.DUPLICATE_ENTRY, data().copy(completedRuns = listOf(completion(), completion())))
    }

    @Test
    fun unknownIdsAreNeverSilentlyDropped() {
        val candidates = listOf(
            active().copy(choices = listOf(StoredChatChoice("D6", "A"))),
            active().copy(choices = listOf(StoredChatChoice("D1", "Z"))),
            active().copy(specialChoices = listOf("FUTURE_SPECIAL")),
            active().copy(discoveredAtStart = listOf("FUTURE_ENDING")),
            active().copy(pendingMessages = listOf("FUTURE_MESSAGE")),
            active().copy(finalChoice = "FUTURE_FINAL"),
            active().copy(runId = ""),
        )
        candidates.forEach { reject(RunDataError.INVALID_ID, data().copy(activeRun = it)) }
        reject(RunDataError.INVALID_ID,
            data().copy(completedRuns = listOf(completion().copy(ending = "FUTURE_ENDING"))))
        reject(RunDataError.INVALID_ID, data().copy(localOwnerId = " "))
    }

    @Test
    fun unsupportedSchemaAndEitherRuleVersionAreExplicit() {
        for (version in listOf(-1, 0, 1, RunProgressData.SCHEMA_VERSION + 1, 999)) {
            reject(RunDataError.UNSUPPORTED_SCHEMA, data().copy(schemaVersion = version))
        }
        for (version in listOf(0, 2)) {
            reject(RunDataError.UNSUPPORTED_RULES,
                data().copy(activeRun = active().copy(scoreRulesVersion = version)))
            reject(RunDataError.UNSUPPORTED_RULES,
                data().copy(completedRuns = listOf(completion().copy(
                    facts = completion().facts.copy(endingRulesVersion = version)))))
        }
    }

    @Test
    fun completedReferenceAndArchiveKeysMustBeConsistent() {
        reject(RunDataError.INVALID_REFERENCE, data().copy(completedRunReference = "run-1"))
        reject(RunDataError.INVALID_REFERENCE, data().copy(activeRun = null))
        reject(RunDataError.INVALID_REFERENCE,
            data().copy(activeRun = null, completedRunReference = "missing"))
        reject(RunDataError.INVALID_REFERENCE,
            data().copy(activeRun = active().copy(runId = "run-1")))
        val restored = RunProgressMapping.restore(data())
        val wrongKey = RunProgress(restored.owner, restored.current,
            mapOf("wrong" to restored.completedRuns.getValue("run-1")))
        val error = assertThrows(InvalidRunDataException::class.java) { RunProgressMapping.store(wrongKey) }
        assertEquals(RunDataError.INVALID_REFERENCE, error.reason)
    }

    @Test
    fun completionMustMatchSupportedRulesAndConfirmedReadiness() {
        val saved = completion()
        val invalid = listOf(
            saved.copy(trust = 8),
            saved.copy(control = 8),
            saved.copy(ending = EndingId.CLEAN_SLATE.name),
            saved.copy(completedAtMillis = -1),
            saved.copy(facts = saved.facts.copy(choices = emptyList())),
            saved.copy(facts = saved.facts.copy(evidence = saved.facts.evidence.copy(requiredProgressCompleted = false))),
            saved.copy(facts = saved.facts.copy(evidence = saved.facts.evidence.copy(finalOperationCompleted = false))),
            saved.copy(facts = saved.facts.copy(finalChoice = null)),
        )
        invalid.forEach {
            reject(RunDataError.INVALID_COMPLETION, data().copy(completedRuns = listOf(it)))
        }
        reject(RunDataError.INVALID_COMPLETION,
            data().copy(activeRun = active().copy(evidence = active().evidence.copy(finalOperationCompleted = true))))
    }

    @Test
    fun wipInconsistencyAndUnjustifiedPendingMessageAreRejected() {
        for (facts in listOf(
            active().copy(tutorialCompleted = false),
            active().copy(p1Completed = false),
            active().copy(firstRecordViewed = false),
            active().copy(
                firstRecordViewed = false, pendingMessages = emptyList(),
                evidence = RunEvidence(requiredProgressCompleted = true),
            ),
        )) reject(RunDataError.INVALID_PROGRESS, data().copy(activeRun = facts))
    }

    @Test
    fun sourceAndExposedCollectionsCannotAlterDomainSnapshot() {
        val choices = active().choices.toMutableList()
        val special = active().specialChoices.toMutableList()
        val history = active().discoveredAtStart.toMutableList()
        val pending = active().pendingMessages.toMutableList()
        val archive = mutableListOf(completion())
        val dto = data().copy(
            activeRun = active().copy(choices = choices, specialChoices = special,
                discoveredAtStart = history, pendingMessages = pending),
            completedRuns = archive,
        )
        val domain = RunProgressMapping.restore(dto)
        choices.clear(); special.clear(); history.clear(); pending.clear(); archive.clear()
        assertEquals(5, domain.currentFacts.record.choices.size)
        assertEquals(1, domain.currentFacts.record.specialChoices.size)
        assertEquals(1, domain.currentFacts.runStartHistory.discoveredEndings.size)
        assertEquals(1, domain.currentFacts.wip.pendingMessages.size)
        assertEquals(1, domain.completedRuns.size)
        assertThrows(UnsupportedOperationException::class.java) {
            (domain.completedRuns as MutableMap).clear()
        }
        val source = domain.completedRuns.toMutableMap()
        val copy = RunProgress(domain.owner, domain.current, source)
        source.clear()
        assertEquals(1, copy.completedRuns.size)
        assertThrows(UnsupportedOperationException::class.java) {
            (domain.currentFacts.record.choices as MutableMap).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (domain.currentFacts.record.specialChoices as MutableSet).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (domain.currentFacts.runStartHistory.discoveredEndings as MutableSet).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (domain.currentFacts.wip.pendingMessages as MutableList).clear()
        }
    }

    @Test
    fun v1ConversionPreservesEveryValidWipStateWithoutInventingNewFacts() {
        for (flags in listOf(
            ProgressState(), ProgressState(true, false, false),
            ProgressState(true, true, false), ProgressState(true, true, true),
        )) {
            val queues = if (flags.firstRecordViewed) {
                listOf(emptyList(), listOf("FIRST_UNKNOWN_MESSAGE"))
            } else listOf(emptyList())
            for (queue in queues) {
                val old = ProgressData(1, flags.tutorialCompleted, flags.p1Completed, flags.firstRecordViewed, queue)
                val converted = RunProgressMapping.fromV1(old, "provided-run", "provided-owner")
                val facts = converted.currentFacts
                assertEquals(flags, facts.wip.progress)
                assertEquals(queue, facts.wip.pendingMessages.map { it.name })
                assertEquals("provided-run", facts.runId)
                assertEquals("provided-owner", converted.owner.id)
                assertTrue(facts.record.choices.isEmpty())
                assertTrue(facts.record.specialChoices.isEmpty())
                assertTrue(facts.runStartHistory.discoveredEndings.isEmpty())
                assertEquals(RunEvidence(), facts.evidence)
                assertNull(facts.finalChoice)
                assertTrue(converted.completedRuns.isEmpty())
                assertArrayEquals(RunProgressCodec.encode(converted),
                    RunProgressCodec.encode(RunProgressMapping.fromV1(old, "provided-run", "provided-owner")))
            }
        }
    }

    @Test
    fun v1InvalidVersionIdsQueuesAndFactsAreNotRepaired() {
        val bad = listOf(
            ProgressData(version = 2) to RunDataError.UNSUPPORTED_SCHEMA,
            ProgressData(version = 0) to RunDataError.UNSUPPORTED_SCHEMA,
            ProgressData(p1Completed = true) to RunDataError.INVALID_PROGRESS,
            ProgressData(pendingMessages = listOf("FUTURE")) to RunDataError.INVALID_ID,
            ProgressData(firstRecordViewed = true) to RunDataError.INVALID_PROGRESS,
        )
        // Explicit cases below avoid relying on the old lenient v1 parser.
        bad.forEach { (old, reason) ->
                val error = assertThrows(InvalidRunDataException::class.java) {
                    RunProgressMapping.fromV1(old, "run", "owner")
                }
                assertEquals(reason, error.reason)
            }
        val repeated = ProgressData(tutorialCompleted = true, p1Completed = true, firstRecordViewed = true,
            pendingMessages = listOf("FIRST_UNKNOWN_MESSAGE", "FIRST_UNKNOWN_MESSAGE"))
        val error = assertThrows(InvalidRunDataException::class.java) {
            RunProgressMapping.fromV1(repeated, "run", "owner")
        }
        assertEquals(RunDataError.DUPLICATE_ENTRY, error.reason)
    }

    @Test
    fun codecRejectsOversizedInputAndDeclaredStringLengths() {
        assertEquals(RunDataError.MALFORMED_FORMAT,
            assertThrows(InvalidRunDataException::class.java) {
                RunProgressCodec.decode(ByteArray(1_048_577))
            }.reason)

        fun ownerPayload(byteCount: Int, payload: ByteArray): ByteArray {
            val bytes = java.io.ByteArrayOutputStream()
            java.io.DataOutputStream(bytes).use {
                it.writeInt(0x4354524E)
                it.writeInt(2)
                it.writeShort(byteCount)
                it.write(payload)
            }
            return bytes.toByteArray()
        }
        for (count in listOf(769, 65_535)) {
            assertEquals(RunDataError.MALFORMED_FORMAT,
                assertThrows(InvalidRunDataException::class.java) {
                    RunProgressCodec.decode(ownerPayload(count, byteArrayOf()))
                }.reason)
        }
        // A byte length within the UTF bound can still exceed the 256-character bound.
        assertEquals(RunDataError.MALFORMED_FORMAT,
            assertThrows(InvalidRunDataException::class.java) {
                RunProgressCodec.decode(ownerPayload(257, ByteArray(257) { 65 }))
            }.reason)
        assertEquals(RunDataError.MALFORMED_FORMAT,
            assertThrows(InvalidRunDataException::class.java) {
                RunProgressCodec.decode(ownerPayload(10, byteArrayOf(65)))
            }.reason)

        // Valid three-byte modified UTF-8 remains compatible with the original format.
        val unicode = RunProgressMapping.restore(data().copy(localOwnerId = "\u0800".repeat(128)))
        assertEquals(unicode.owner,
            RunProgressCodec.decode(RunProgressCodec.encode(unicode)).owner)
    }

    @Test
    fun codecChecksListCountsBeforeAllocationAndWriting() {
        for (count in listOf(-1, Int.MIN_VALUE, 1_001, Int.MAX_VALUE)) {
            val bytes = java.io.ByteArrayOutputStream()
            java.io.DataOutputStream(bytes).use {
                it.writeInt(0x4354524E)
                it.writeInt(2)
                it.writeUTF("owner")
                it.writeBoolean(false)
                it.writeUTF("completed")
                it.writeInt(count)
            }
            assertEquals(RunDataError.MALFORMED_FORMAT,
                assertThrows(InvalidRunDataException::class.java) {
                    RunProgressCodec.decode(bytes.toByteArray())
                }.reason)
        }
        val archived = (0 until 1_001).map { index ->
            completion().copy(facts = completion().facts.copy(runId = "completed-$index"))
        }
        val atLimit = RunProgressMapping.restore(data().copy(completedRuns = archived.take(1_000)))
        assertEquals(1_000,
            RunProgressCodec.decode(RunProgressCodec.encode(atLimit)).completedRuns.size)
        val overLimit = RunProgressMapping.restore(data().copy(completedRuns = archived))
        assertEquals(RunDataError.MALFORMED_FORMAT,
            assertThrows(InvalidRunDataException::class.java) {
                RunProgressCodec.encode(overLimit)
            }.reason)
    }

    @Test
    fun binaryFormatRejectsTruncationTrailingBytesUnknownVersionAndInvalidFlags() {
        val bytes = RunProgressCodec.encode(RunProgressMapping.restore(data()))
        for (size in listOf(0, 1, 7, bytes.size - 1)) {
            assertThrows(InvalidRunDataException::class.java) { RunProgressCodec.decode(bytes.copyOf(size)) }
        }
        assertThrows(InvalidRunDataException::class.java) { RunProgressCodec.decode(bytes + 0) }
        val future = bytes.copyOf().also { it[7] = (RunProgressData.SCHEMA_VERSION + 1).toByte() }
        assertEquals(RunDataError.UNSUPPORTED_SCHEMA,
            assertThrows(InvalidRunDataException::class.java) { RunProgressCodec.decode(future) }.reason)
        val corrupt = bytes.copyOf().also { it[0] = 0 }
        assertThrows(InvalidRunDataException::class.java) { RunProgressCodec.decode(corrupt) }
        val flag = bytes.copyOf().also { it[8 + 2 + "local-owner".length] = 2 }
        assertEquals(RunDataError.MALFORMED_FORMAT,
            assertThrows(InvalidRunDataException::class.java) { RunProgressCodec.decode(flag) }.reason)
    }
}
