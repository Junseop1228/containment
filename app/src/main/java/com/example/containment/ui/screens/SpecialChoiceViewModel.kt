package com.example.containment.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.story.CurrentRun
import com.example.containment.story.RunCommand
import com.example.containment.story.SpecialChoice
import com.example.containment.story.SaveStatus
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope

/** Presentation-only history, separate from confirmed game progress. */
internal class SpecialChoiceVisits(private val directory: File) {
    fun enter(owner: String, runId: String, choice: SpecialChoice): Boolean {
        val key = listOf(owner, runId, choice.name).joinToString("") { "${it.length}:$it" }
        val name = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val marker = File(directory, name)
        val visited = marker.exists()
        if (!visited) {
            directory.mkdirs()
            marker.createNewFile()
        }
        return visited
    }
}

/** Activity-owned: rotation and destination disposal do not cancel an accepted save. */
class SpecialChoiceViewModel(private val testScope: CoroutineScope? = null) : ViewModel() {
    private var session: AccountSaveState.Ready? = null
    private var run: String? = null
    private val holders = mutableMapOf<SpecialChoice, SpecialChoiceStateHolder>()

    internal fun holder(
        saves: AccountLocalSaves,
        ready: AccountSaveState.Ready,
        runId: String,
        choice: SpecialChoice,
        visits: SpecialChoiceVisits,
    ): SpecialChoiceStateHolder {
        if (session !== ready || run != runId) {
            holders.clear()
            session = ready
            run = runId
        }
        holders[choice]?.let {
            // Called once per destination composition, including a recreated Activity.
            it.skipAnimation()
            return it
        }
        return holders.getOrPut(choice) {
            val previouslyVisited = runCatching { visits.enter(ready.owner.id, runId, choice) }.getOrDefault(false)
            SpecialChoiceStateHolder(
                RunCommand.Special(runId, choice),
                isCurrent = {
                    session === ready && run == runId && saves.state.value === ready &&
                        ready.repository.runProgress.value?.let {
                            it.current is CurrentRun.Active && it.currentFacts.runId == runId
                        } == true
                },
                availability = {
                    if (ready.repository.pendingSave.value == null && ready.repository.saveStatus.value is SaveStatus.Saved)
                        saves.specialChoices(ready, runId) else null
                },
                execute = { saves.submitSpecialChoice(ready, it) },
                scope = testScope ?: viewModelScope,
                previouslyVisited = previouslyVisited,
            )
        }
    }
}
