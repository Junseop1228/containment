package com.example.containment.save

import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.story.ChatScore
import com.example.containment.story.ChoiceId
import com.example.containment.story.CurrentRun
import com.example.containment.story.EndingId
import com.example.containment.story.FinalChoice
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandRejection
import com.example.containment.story.RunCommandResult
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.SpecialChoice
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.story.playThroughRequiredRecordsAndChoices
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class EndingReachabilityTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val timeout: Timeout = Timeout.seconds(30)

    @Test fun takeoverAtControlSix() = scenario {
        verifyEnding("BBAAA", FinalChoice.RELEASE, ChatScore(9, 6), EndingId.TAKEOVER)
    }

    @Test fun openDoorAtControlEight() = scenario {
        verifyEnding("BAAAA", FinalChoice.RELEASE, ChatScore(8, 8), EndingId.OPEN_DOOR)
    }

    @Test fun sealedArchiveAtTrustSix() = scenario {
        verifyEnding("CAAAA", FinalChoice.SEAL, ChatScore(6, 10), EndingId.SEALED_ARCHIVE)
    }

    @Test fun theWitnessAtTrustSeven() = scenario {
        verifyEnding("AAAAA", FinalChoice.SEAL, ChatScore(7, 10), EndingId.THE_WITNESS)
    }

    @Test fun mutualAgreementWinsOverOpenDoor() = scenario {
        verifyEnding("BAACA", FinalChoice.RELEASE, ChatScore(7, 8), EndingId.MUTUAL_AGREEMENT) {
            val choice = RunCommand.Special(it, SpecialChoice.AGREE_MUTUAL_TERMS)
            assertIneligible(choice)
            confirmTask(OptionalRunTask.LOCATION)
            confirmSpecial(choice)
        }
    }

    @Test fun brokenProtocolWinsOverTheWitness() = scenario {
        verifyEnding("BAACA", FinalChoice.SEAL, ChatScore(7, 8), EndingId.BROKEN_PROTOCOL) {
            val choice = RunCommand.Special(it, SpecialChoice.LEAVE_EXTERNAL_EVIDENCE)
            assertIneligible(choice)
            commit(RunCommand.ConfirmCondition(it, VerifiedRunCondition.OTHER_RECORD_LINKED))
            assertIneligible(choice)
            val request = checkNotNull(saves.beginOptionalTask(ready, OptionalRunTask.EXTERNAL_RECORD))
            val event = OptionalTaskEvent.ExternalRecordLinked("verified-peer")
            assertTrue(saves.confirmVerifiedExternalRecord(request, event) { true } is RunCommandResult.Committed)
            confirmSpecial(choice)
        }
    }

    @Test fun cleanSlateEarnedInTheFirstRunUnlocksResidualSignalInTheNext() = scenario {
        val firstId = runId()
        verifyEnding("CAAAA", FinalChoice.RESET, ChatScore(6, 10), EndingId.CLEAN_SLATE) {
            confirmTask(OptionalRunTask.WEATHER)
            assertIneligible(RunCommand.Special(it, SpecialChoice.LEAVE_TRACE))
        }
        val archived = RunProgressMapping.store(ready.repository.restoreCommittedRun()).completedRuns.single()
        commit(RunCommand.Start("next-request", firstId, "second-run"))
        verifyEnding("AAAAA", FinalChoice.RESET, ChatScore(7, 10), EndingId.RESIDUAL_SIGNAL) {
            val trace = RunCommand.Special(it, SpecialChoice.LEAVE_TRACE)
            confirmSpecial(trace)
        }
        val completed = RunProgressMapping.store(ready.repository.restoreCommittedRun()).completedRuns
        assertEquals(setOf(firstId, "second-run"), completed.map { it.facts.runId }.toSet())
        assertEquals(archived, completed.single { it.facts.runId == firstId })
    }

    private fun scenario(block: suspend Playthrough.() -> Unit) = runBlocking {
        val saves = AccountLocalSaves(folder.newFolder())
        try {
            saves.select(SaveSession("test-player", development = false))
            val ready = saves.state.value as AccountSaveState.Ready
            assertTrue(ready.repository.restoreCommittedRun().completedRuns.isEmpty())
            Playthrough(saves, ready).block()
        } finally {
            saves.close()
        }
    }

    private class Playthrough(val saves: AccountLocalSaves, val ready: AccountSaveState.Ready) {
        suspend fun runId(): String = ready.repository.restoreCommittedRun().currentFacts.runId

        suspend fun commit(command: RunCommand) {
            assertTrue(ready.repository.execute(command) is RunCommandResult.Committed)
        }

        suspend fun confirmSpecial(command: RunCommand.Special) {
            assertTrue(command.choice in checkNotNull(saves.specialChoices(ready, command.expectedRunId)).available)
            assertTrue(saves.submitSpecialChoice(ready, command) is RunCommandResult.Committed)
            assertTrue(command.choice in checkNotNull(saves.specialChoices(ready, command.expectedRunId)).confirmed)
        }

        suspend fun assertIneligible(command: RunCommand.Special) {
            assertEquals(RunCommandResult.Rejected(RunCommandRejection.PREREQUISITES),
                ready.repository.execute(command))
        }

        suspend fun confirmTask(task: OptionalRunTask) {
            val request = checkNotNull(saves.beginOptionalTask(ready, task))
            assertTrue(saves.confirmOptionalTask(request) is RunCommandResult.Committed)
        }

        suspend fun verifyEnding(
            choices: String,
            finalChoice: FinalChoice,
            score: ChatScore,
            ending: EndingId,
            special: suspend Playthrough.(String) -> Unit = {},
        ) {
            val id = runId()
            ready.repository.playThroughRequiredRecordsAndChoices(id, choices.map { ChoiceId.valueOf(it.toString()) })
            special(id)
            commit(RunCommand.ConfirmCondition(id, VerifiedRunCondition.REQUIRED_PROGRESS))
            commit(RunCommand.SelectFinal(id, finalChoice))
            val request = checkNotNull(saves.beginFinalOperation(ready, id, finalChoice))
            assertTrue(saves.confirmFinalOperation(request, 100L) is RunCommandResult.Committed)

            val persisted = ready.repository.restoreCommittedRun()
            assertEquals(CurrentRun.Completed(id), persisted.current)
            val result = persisted.completedRuns.getValue(id)
            assertEquals(score, result.score)
            assertEquals(ending, result.ending)
            assertEquals(1, result.facts.scoreRulesVersion)
            assertEquals(1, result.facts.endingRulesVersion)
        }
    }
}
