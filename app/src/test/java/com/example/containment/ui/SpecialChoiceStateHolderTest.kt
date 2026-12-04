package com.example.containment.ui

import com.example.containment.save.SpecialChoiceAvailability
import com.example.containment.story.*
import com.example.containment.ui.screens.*
import java.io.IOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SpecialChoiceStateHolderTest {
    @get:Rule val folder = TemporaryFolder()
    private val choice = SpecialChoice.LEAVE_TRACE
    private val command = RunCommand.Special("run", choice)
    private fun committed(runId: String = "run", choices: Set<SpecialChoice> = setOf(choice)) =
        RunCommandResult.Committed(RunProgress(LocalRunOwner("owner"), CurrentRun.Active(
            RunFacts(runId, record = ChatChoiceRecord(specialChoices = choices)),
        )))

    private class Access {
        var current = true
        var value: SpecialChoiceAvailability? = SpecialChoiceAvailability(setOf(SpecialChoice.LEAVE_TRACE), emptySet())
    }

    private fun holder(
        scope: CoroutineScope,
        access: Access = Access(),
        visited: Boolean = false,
        execute: suspend (RunCommand.Special) -> RunCommandResult,
    ) = SpecialChoiceStateHolder(command, { access.current }, { access.value }, execute, scope, visited)

    @Test fun loadingAndIncompleteAnimationCannotSubmit() = runBlocking {
        var writes = 0
        val holder = holder(this) { writes++; committed() }
        holder.submit()
        holder.updateAnimationProgress(0.999f)
        holder.submit()
        yield()
        assertTrue(holder.state.value.isAnimating)
        assertEquals(0, writes)
        holder.completeAnimation()
        assertFalse(holder.state.value.confirmed)
        assertEquals(0, writes)
    }

    @Test fun duplicateTapsWaitForCommittedAndCannotUndo() = runBlocking {
        val response = CompletableDeferred<RunCommandResult>()
        var writes = 0
        val holder = holder(this, visited = true) { writes++; response.await() }
        holder.submit()
        holder.submit()
        yield()
        assertEquals(1, writes)
        assertTrue(holder.state.value.saving)
        assertFalse(holder.state.value.confirmed)
        response.complete(committed())
        yield()
        assertTrue(holder.state.value.confirmed)
        assertFalse(holder.state.value.saving)
        holder.submit()
        yield()
        assertEquals(1, writes)
    }

    @Test fun retryKeepsOriginalCommandEvenWhenProvisionalAvailabilityIsMissing() = runBlocking {
        val access = Access()
        val commands = mutableListOf<RunCommand.Special>()
        val holder = holder(this, access, visited = true) {
            commands += it
            if (commands.size == 1) RunCommandResult.SaveFailed(IOException("private storage detail")) else committed()
        }
        holder.submit()
        yield()
        assertFalse(holder.state.value.confirmed)
        assertNotNull(holder.state.value.error)
        assertFalse(holder.state.value.error!!.contains("private storage detail"))
        access.value = null
        holder.refresh()
        assertFalse(holder.state.value.confirmed)
        holder.retry()
        yield()
        assertEquals(listOf(command, command), commands)
        assertTrue(holder.state.value.confirmed)
    }

    @Test fun confirmedSnapshotRestoresWithoutSubmitting() = runBlocking {
        val access = Access().apply { value = SpecialChoiceAvailability(emptySet(), setOf(choice)) }
        var writes = 0
        val holder = holder(this, access) { writes++; committed() }
        assertTrue(holder.state.value.confirmed)
        assertFalse(holder.state.value.isAnimating)
        holder.submit()
        yield()
        assertEquals(0, writes)
    }

    @Test fun unavailableChoiceDoesNotSubmit() = runBlocking {
        val access = Access().apply { value = SpecialChoiceAvailability(emptySet(), emptySet()) }
        var writes = 0
        val holder = holder(this, access, visited = true) { writes++; committed() }
        holder.submit()
        yield()
        assertEquals(0, writes)
    }

    @Test fun staleAccountOrRunCannotSubmitOrAcceptLateSuccess() = runBlocking {
        val access = Access()
        val response = CompletableDeferred<RunCommandResult>()
        var writes = 0
        val holder = holder(this, access, visited = true) { writes++; response.await() }
        holder.submit()
        yield()
        access.current = false
        response.complete(committed())
        yield()
        assertFalse(holder.state.value.confirmed)
        holder.submit()
        yield()
        assertEquals(1, writes)
    }

    @Test fun wrongCommittedRunOrMissingChoiceDoesNotConfirm() = runBlocking {
        for (result in listOf(committed("other-run"), committed(choices = emptySet()))) {
            val holder = holder(this, visited = true) { result }
            holder.submit()
            yield()
            assertFalse(holder.state.value.confirmed)
            assertNotNull(holder.state.value.error)
        }
    }

    @Test fun cancellationPropagatesWithoutUserError() = runBlocking {
        var cancelled = false
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val holder = holder(scope, visited = true) {
            try { throw CancellationException("cancel") } finally { cancelled = true }
        }
        holder.submit()
        yield()
        assertTrue(cancelled)
        assertFalse(holder.state.value.saving)
        assertNull(holder.state.value.error)
        scope.cancel()
    }

    @Test fun leavingDuringAnimationAndRecreatingStoreSkipsItWithoutSaving() = runBlocking {
        val directory = folder.newFolder()
        val first = SpecialChoiceVisits(directory)
        val visited = first.enter("owner", "run", choice)
        assertFalse(visited)
        var writes = 0
        holder(this, visited = visited) { writes++; committed() }.updateAnimationProgress(0.2f)
        val recreated = SpecialChoiceVisits(directory)
        val second = holder(this, visited = recreated.enter("owner", "run", choice)) { writes++; committed() }
        assertFalse(second.state.value.isAnimating)
        assertEquals(1f, second.state.value.animationProgress)
        assertFalse(second.state.value.confirmed)
        assertEquals(0, writes)
        assertFalse(recreated.enter("other-owner", "run", choice))
        assertFalse(recreated.enter("owner", "other-run", choice))
        assertFalse(recreated.enter("owner", "run", SpecialChoice.AGREE_MUTUAL_TERMS))
    }
}
