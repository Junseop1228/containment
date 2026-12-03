package com.example.containment.save

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.story.AccountEndingConditions
import com.example.containment.story.CurrentRun
import com.example.containment.story.HistoricalRunFixtures
import com.example.containment.story.LocalRunOwner
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunEvidence
import com.example.containment.story.RunFacts
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressCodec
import com.example.containment.story.RunProgressMapping
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PermanentAccountEvidenceTest {
    @get:Rule val folder = TemporaryFolder()

    private val accountA = SaveSession("account-a", development = false)
    private val accountB = SaveSession("account-b", development = false)

    @Test
    fun verifiedEvidenceSurvivesNewGameAndRestartWithoutLeakingToAnotherAccount() = runBlocking {
        val directory = folder.newFolder()
        val saves = AccountLocalSaves(directory)
        val oldRunId: String
        try {
            val ready = saves.ready(accountA)
            val repository = ready.repository
            oldRunId = repository.restoreCommittedRun().currentFacts.runId
            val external = saves.sink(ready, OptionalRunTask.EXTERNAL_RECORD)
            val event = OptionalTaskEvent.ExternalRecordLinked("verified-peer")
            assertEquals(OptionalTaskDelivery.Delivered(false), external.deliver(event))
            assertEquals(OptionalTaskDelivery.Delivered(true), external.deliver(event))
            assertEquals(OptionalTaskDelivery.Delivered(false),
                saves.sink(ready, OptionalRunTask.WEATHER).deliver(OptionalTaskEvent.WeatherClueUnlocked))
            assertEquals(OptionalTaskDelivery.Delivered(false),
                saves.sink(ready, OptionalRunTask.LOCATION).deliver(OptionalTaskEvent.LocationClueCompleted))

            val earned = repository.restoreCommittedRun()
            assertEquals(AccountEndingConditions(true, true), earned.accountEvidence)
            assertEquals(RunEvidence(true, true, true), earned.currentFacts.evidence)
            assertTrue(repository.execute(RunCommand.Start("start", oldRunId, "next")) is RunCommandResult.Committed)
            assertTrue(external.deliver(event) is OptionalTaskDelivery.Rejected)
            assertEquals(RunEvidence(true, true), repository.restoreCommittedRun().currentFacts.evidence)
            assertEquals(OptionalTaskDelivery.Delivered(true),
                saves.sink(ready, OptionalRunTask.EXTERNAL_RECORD).deliver(event))
            assertEquals(earned.revision + 1, repository.restoreCommittedRun().revision)

            val other = saves.ready(accountB)
            assertEquals(AccountEndingConditions(), other.repository.restoreCommittedRun().accountEvidence)
            assertEquals(RunEvidence(), other.repository.restoreCommittedRun().currentFacts.evidence)
            assertNull(saves.specialChoices(ready, "next"))
        } finally {
            saves.close()
        }

        val reopened = AccountLocalSaves(directory)
        try {
            val restored = reopened.ready(accountA).repository.restoreCommittedRun()
            assertEquals("next", restored.currentFacts.runId)
            assertEquals(AccountEndingConditions(true, true), restored.accountEvidence)
            assertEquals(RunEvidence(true, true), restored.currentFacts.evidence)
            assertFalse(restored.currentFacts.evidence.locationTaskCompleted)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun legacyEvidenceIsNotPromotedAndOldBackupWireShapeIsStable() {
        val source = RunProgress(
            LocalRunOwner("owner"),
            CurrentRun.Active(RunFacts("run", evidence = RunEvidence(true, true, true))),
        )
        val encoded = RunProgressCodec.encode(source)
        val legacy = HistoricalRunFixtures.v6(source)
        val restored = RunProgressCodec.decode(legacy)
        assertEquals(AccountEndingConditions(), restored.accountEvidence)
        assertEquals(source.currentFacts.evidence, restored.currentFacts.evidence)
        assertEquals(RunProgressMapping.store(restored), RunProgressMapping.store(RunProgressCodec.decode(encoded)))

        val identity = BackupSource("user", "owner", "source")
        val unchanged = GameBackupPayload(identity, restored)
        assertEquals(6L, unchanged.current["local_schema_version"])
        assertFalse("account_evidence" in unchanged.current)
        val upgraded = GameBackupPayload(identity, RunProgress(
            restored.owner, restored.current, accountEvidence = AccountEndingConditions(true, true),
        ))
        assertEquals(7L, upgraded.current["local_schema_version"])
        assertEquals(mapOf("weather_clue" to true, "other_record_linked" to true),
            upgraded.current["account_evidence"])
        assertEquals(unchanged.current["active_facts"], upgraded.current["active_facts"])
        assertEquals(unchanged.history, upgraded.history)
    }

    private suspend fun AccountLocalSaves.ready(session: SaveSession): AccountSaveState.Ready {
        select(session)
        return state.value as AccountSaveState.Ready
    }

    private suspend fun AccountLocalSaves.sink(
        ready: AccountSaveState.Ready,
        task: OptionalRunTask,
    ): AccountOptionalTaskEventSink {
        val runId = ready.repository.restoreCommittedRun().currentFacts.runId
        return checkNotNull(AccountOptionalTaskEventSink.begin(this, ready, runId, task) { true })
    }
}
