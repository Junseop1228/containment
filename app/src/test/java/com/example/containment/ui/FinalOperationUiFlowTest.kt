package com.example.containment.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.example.containment.navigation.FinalOperationFlowOwner
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.save.SaveSession
import com.example.containment.story.CurrentRun
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.FinalChoice
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import com.example.containment.judge.SensorSample
import com.example.containment.ui.screens.FinalChoiceUiStatus
import com.example.containment.ui.screens.FinalOperationInputStateHolder
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FinalOperationUiFlowTest {
    @get:Rule val folder = TemporaryFolder()

    private suspend fun ready(saves: AccountLocalSaves): AccountSaveState.Ready {
        saves.select(SaveSession("final-operation-player", development = false))
        val ready = saves.state.value as AccountSaveState.Ready
        val id = ready.repository.restoreCommittedRun().currentFacts.runId
        ready.repository.playThroughRequiredRecordsAndChoices(id)
        return ready
    }

    @Test fun realJudgeCompletionReachesCommittedEndingAndDeliversOnlyOnce() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = ready(saves)
            val id = ready.repository.restoreCommittedRun().currentFacts.runId
            val owner = FinalOperationFlowOwner()
            val flow = checkNotNull(owner.bind(saves, ready, id) { true })
            flow.prepare(FinalChoice.RESET)
            val request = checkNotNull(flow.request)
            val input = FinalOperationInputStateHolder(request.choice)
            val sample = SensorSample(1000, 0f, null, true, 0f, SensorSample.Validity.OK)
            assertFalse(input.onSample(sample))
            input.start(1000)
            assertFalse(input.onSample(sample))
            assertFalse(input.onSample(sample.copy(timestampMs = 3999)))
            assertTrue(ready.repository.restoreCommittedRun().current is CurrentRun.Active)
            assertTrue(input.onSample(sample.copy(timestampMs = 4000)))
            flow.confirm(request, 12345)
            assertFalse(input.onSample(sample.copy(timestampMs = 5000)))
            assertEquals(FinalChoiceUiStatus.Completed, flow.status)
            assertEquals(CurrentRun.Completed(id), ready.repository.restoreCommittedRun().current)
            var deliveries = 0
            flow.deliver { deliveries++; true }
            flow.deliver { deliveries++; true }
            assertEquals(1, deliveries)
        } finally { saves.close() }
    }

    @Test fun recreatedHostRetriesOriginalRequestAndCompletionTimeAfterSaveFailure() = runBlocking {
        var failNext = false
        val saves = AccountLocalSaves(folder.newFolder()) { file, scope ->
            val real = PreferenceDataStoreFactory.create(scope = scope) { file }
            DataStoreProgressStorage(object : DataStore<Preferences> by real {
                override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                    if (failNext) {
                        failNext = false
                        throw IOException("Simulated final save failure")
                    }
                    return real.updateData(transform)
                }
            })
        }
        try {
            val ready = ready(saves)
            val repo = ready.repository
            val id = repo.restoreCommittedRun().currentFacts.runId
            val owner = FinalOperationFlowOwner()
            val original = checkNotNull(owner.bind(saves, ready, id) { true })
            original.prepare(FinalChoice.RESET)
            val request = checkNotNull(original.request)
            failNext = true
            original.confirm(request, 12345)
            assertTrue(original.status is FinalChoiceUiStatus.Failed)
            assertTrue(original.canRetrySave)
            val rebound = checkNotNull(owner.bind(saves, ready, id) { true })
            assertSame(original, rebound)
            assertSame(request, rebound.request)
            rebound.retrySave()
            val saved = repo.restoreCommittedRun()
            assertEquals(12345L, saved.completedRuns.getValue(id).completedAtMillis)
            assertEquals(FinalChoiceUiStatus.Completed, rebound.status)
        } finally { saves.close() }
    }

    @Test fun returningToChoiceKeepsCommittedDirectionAndRequiresANewInteraction() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = ready(saves)
            val id = ready.repository.restoreCommittedRun().currentFacts.runId
            val owner = FinalOperationFlowOwner()
            val flow = checkNotNull(owner.bind(saves, ready, id) { true })
            flow.prepare(FinalChoice.RELEASE)
            val first = checkNotNull(flow.request)
            flow.cancel()
            assertNull(flow.request)
            flow.prepare(FinalChoice.RESET)
            assertNull(flow.request)
            assertTrue(flow.status is FinalChoiceUiStatus.Failed)
            flow.prepare(FinalChoice.RELEASE)
            assertNotSame(first, flow.request)
            assertEquals(FinalChoice.RELEASE, flow.request?.choice)
            assertFalse(ready.repository.restoreCommittedRun().currentFacts.evidence.finalOperationCompleted)
        } finally { saves.close() }
    }

    @Test fun expiredSessionCannotDeliverAnOldGestureResult() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            val ready = ready(saves)
            val id = ready.repository.restoreCommittedRun().currentFacts.runId
            val owner = FinalOperationFlowOwner()
            val flow = checkNotNull(owner.bind(saves, ready, id) { true })
            flow.prepare(FinalChoice.RESET)
            val request = checkNotNull(flow.request)
            saves.select(SaveSession("other-player", development = false))
            val other = saves.state.value as AccountSaveState.Ready
            val otherId = other.repository.restoreCommittedRun().currentFacts.runId
            owner.bind(saves, other, otherId) { true }
            flow.confirm(request, 9999)
            assertNull(flow.result)
            assertTrue(other.repository.restoreCommittedRun().completedRuns.isEmpty())
        } finally { saves.close() }
    }
}
