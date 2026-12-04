package com.example.containment.ui

import com.example.containment.save.*
import com.example.containment.story.*
import com.example.containment.ui.screens.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SpecialChoiceViewModelTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun recreationKeepsAcceptedRequestAndActualSaveReopensConfirmed() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            saves.select(SaveSession("player", development = false))
            val ready = saves.state.value as AccountSaveState.Ready
            val runId = ready.repository.runProgress.value!!.currentFacts.runId
            ready.repository.playThroughRequiredRecordsAndChoices(runId, List(5) { ChoiceId.A })
            val location = checkNotNull(saves.beginOptionalTask(ready, OptionalRunTask.LOCATION))
            assertTrue(saves.confirmOptionalTask(location) is RunCommandResult.Committed)
            val owner = SpecialChoiceViewModel(this)
            val visits = SpecialChoiceVisits(folder.newFolder())
            val holder = owner.holder(saves, ready, runId, SpecialChoice.AGREE_MUTUAL_TERMS, visits)
            holder.completeAnimation()
            holder.submit()
            assertTrue(holder.state.value.saving)
            // The replacement destination gets the same request/state, not a new scope.
            val recreated = owner.holder(saves, ready, runId, SpecialChoice.AGREE_MUTUAL_TERMS, visits)
            assertSame(holder, recreated)
            assertTrue(recreated.state.value.saving)
            val settled = withTimeout(10000) { recreated.state.first { !it.saving } }
            assertTrue(settled.error.orEmpty(), settled.confirmed)
            val reopened = SpecialChoiceViewModel(this).holder(
                saves, ready, runId, SpecialChoice.AGREE_MUTUAL_TERMS, visits,
            )
            assertTrue(reopened.state.value.confirmed)
            assertFalse(reopened.state.value.isAnimating)
            val revision = ready.repository.runProgress.value!!.revision
            reopened.submit()
            yield()
            assertEquals(revision, ready.repository.runProgress.value!!.revision)
        } finally { saves.close() }
    }

    @Test fun leavingWithoutChoicePersistsVisitButNotGameProgress() = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            saves.select(SaveSession("player", development = false))
            val ready = saves.state.value as AccountSaveState.Ready
            val runId = ready.repository.runProgress.value!!.currentFacts.runId
            val directory = folder.newFolder()
            val before = ready.repository.runProgress.value!!.revision
            val owner = SpecialChoiceViewModel(this)
            val first = owner.holder(saves, ready, runId,
                SpecialChoice.LEAVE_TRACE, SpecialChoiceVisits(directory))
            first.updateAnimationProgress(0.2f)
            val sameActivity = owner.holder(saves, ready, runId,
                SpecialChoice.LEAVE_TRACE, SpecialChoiceVisits(directory))
            assertSame(first, sameActivity)
            assertFalse(sameActivity.state.value.isAnimating)
            val second = SpecialChoiceViewModel(this).holder(saves, ready, runId,
                SpecialChoice.LEAVE_TRACE, SpecialChoiceVisits(directory))
            assertFalse(second.state.value.isAnimating)
            assertFalse(second.state.value.confirmed)
            assertEquals(before, ready.repository.runProgress.value!!.revision)
            assertTrue(saves.specialChoices(ready, runId)!!.confirmed.isEmpty())
        } finally { saves.close() }
    }
}
