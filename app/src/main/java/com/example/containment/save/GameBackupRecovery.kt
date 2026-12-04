package com.example.containment.save

import com.example.containment.story.AccountEndingConditions
import com.example.containment.story.CurrentRun
import com.example.containment.story.LocalRunOwner
import com.example.containment.story.ProgressStorageConflictException
import com.example.containment.story.RunEvidence
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressData
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.RunStartReceipt
import com.example.containment.story.StoredChatChoice
import com.example.containment.story.StoredCompletedRun
import com.example.containment.story.StoredRunFacts

internal data class RecoveredGameBackup(
    val source: BackupSource,
    val snapshot: RunProgress,
    val serverVersion: Long,
    val requestId: String,
    val digest: String,
)

internal interface GameBackupRecoveryRemote {
    suspend fun readRecovery(uid: String, isCurrent: () -> Boolean): RecoveredGameBackup?
}

/** Strict inverse of the existing backup writer. No local ownership is inferred from a server document. */
internal fun decodeGameBackup(
    uid: String,
    current: Map<String, Any?>,
    history: Map<String, Map<String, Any?>>,
): RecoveredGameBackup {
    val source = BackupSource(uid, current.text("local_owner_id"), current.text("source_id"))
    require(source.sourceId.isNotBlank() && source.sourceId.length <= 128)
    val version = current.number("server_version")
    val requestId = current.text("last_backup_request_id")
    val digest = current.text("request_digest")
    require(version > 0 && requestId.isNotBlank() && digest.matches(Regex("[a-f0-9]{64}")))
    val schema = current.number("local_schema_version")
    require(schema == 6L || schema == 7L)
    val evidence = if (schema == 7L) {
        val fields = current.obj("account_evidence")
        AccountEndingConditions(fields.flag("weather_clue"), fields.flag("other_record_linked"))
    } else AccountEndingConditions()
    val active = when (current.text("current_state")) {
        "active" -> current.obj("active_facts").facts()
        "completed" -> null
        else -> invalidBackup()
    }
    val receipt = if (current["last_start"] == null) null else current.obj("last_start").let {
        RunStartReceipt(it.text("request_id"), it.text("expected_run_id"), it.text("new_run_id"))
    }
    val snapshot = RunProgressMapping.restore(RunProgressData(
        localOwnerId = source.localOwnerId,
        activeRun = active,
        completedRunReference = if (active == null) current.text("completed_run_id") else null,
        completedRuns = history.map { (id, document) ->
            val facts = document.obj("facts").facts()
            require(facts.runId == id)
            StoredCompletedRun(facts, document.int("trust_score"), document.int("control_score"),
                document.text("ending_id"), document.number("completed_at_ms"))
        },
        revision = current.number("local_revision"),
        lastStart = receipt,
        accountEvidence = evidence,
    ))
    // Round-trip equality also checks UID, owner, schema, and the exact nested wire fields.
    val canonical = GameBackupPayload(source, snapshot)
    require(canonical.current == current - backupServerFields && canonical.history == history)
    return RecoveredGameBackup(source, snapshot, version, requestId, digest)
}

internal val backupServerFields = setOf("server_version", "last_backup_request_id", "request_digest", "updated_at")

/** Recover a pristine installation or combine immutable archives while retaining local play. */
internal fun mergeRecoveredBackup(
    local: RunProgress,
    server: RunProgress,
    retainLocalCurrent: Boolean = false,
): RunProgress {
    val localData = RunProgressMapping.store(local)
    val serverData = RunProgressMapping.store(server)
    val pristine = local.revision == 0L && localData.activeRun == StoredRunFacts(local.currentFacts.runId) &&
        local.completedRuns.isEmpty() && local.lastStart == null && local.accountEvidence == AccountEndingConditions()
    val archivedLocal = localData.completedRuns.associateBy { it.facts.runId }
    val archivedRemote = serverData.completedRuns.associateBy { it.facts.runId }
    for ((id, remote) in archivedRemote) {
        if (archivedLocal[id]?.let { it != remote } == true) throw ProgressStorageConflictException()
    }
    if (!pristine && !retainLocalCurrent && server.current is CurrentRun.Active &&
        localData.activeRun != serverData.activeRun
    ) {
        throw ProgressStorageConflictException()
    }

    val archive = local.completedRuns + server.completedRuns
    val evidence = AccountEndingConditions(
        local.accountEvidence.weatherClueOwned || server.accountEvidence.weatherClueOwned,
        local.accountEvidence.otherRecordLinked || server.accountEvidence.otherRecordLinked,
    )
    // Android can restore an old installation after this run was completed on the server.
    // Keep genuinely newer local play, but do not reopen a verified completed ancestor.
    val completedAncestor = retainLocalCurrent && localData.activeRun?.let { active ->
        archivedRemote[active.runId]?.facts?.let(active::isPrefixOf) == true
    } == true
    val useServerCurrent = pristine || completedAncestor
    val selected = if (useServerCurrent) server.current else local.current
    val current = if (selected is CurrentRun.Active) {
        val facts = selected.facts
        if (facts.runId in archive) throw ProgressStorageConflictException()
        CurrentRun.Active(facts.copy(evidence = facts.evidence.copy(
            weatherClue = facts.evidence.weatherClue || evidence.weatherClueOwned,
            otherRecordLinked = facts.evidence.otherRecordLinked || evidence.otherRecordLinked,
        )))
    } else selected
    return RunProgress(local.owner, current, archive, local.revision,
        if (useServerCurrent) server.lastStart else local.lastStart, evidence)
}

/** Queue acknowledgements are presentation state; confirmed choices and progress cannot regress. */
private fun StoredRunFacts.isPrefixOf(completed: StoredRunFacts): Boolean =
    runId == completed.runId && scoreRulesVersion == completed.scoreRulesVersion &&
        endingRulesVersion == completed.endingRulesVersion &&
        discoveredAtStart.toSet() == completed.discoveredAtStart.toSet() &&
        completed.choices.containsAll(choices) && completed.specialChoices.containsAll(specialChoices) &&
        (finalChoice == null || finalChoice == completed.finalChoice) &&
        confirmedFlags().zip(completed.confirmedFlags()).all { (before, after) -> !before || after }

private fun StoredRunFacts.confirmedFlags(): List<Boolean> = listOf(
    tutorialCompleted, introMessageRead, p1Completed, firstRecordViewed,
    p2Completed, secondRecordViewed, p3Completed, thirdRecordViewed, p4Completed,
    evidence.weatherClue, evidence.otherRecordLinked, evidence.locationTaskCompleted,
    evidence.requiredProgressCompleted, evidence.finalOperationCompleted,
)

internal fun RunProgress.backupSnapshot(ownerId: String, revision: Long): RunProgress =
    RunProgress(LocalRunOwner(ownerId), current, completedRuns, revision, lastStart, accountEvidence)

private fun Map<String, Any?>.facts(): StoredRunFacts {
    val evidence = obj("evidence")
    return StoredRunFacts(
        runId = text("run_id"),
        tutorialCompleted = flag("tutorial_completed"),
        p1Completed = flag("p1_completed"),
        firstRecordViewed = flag("first_record_viewed"),
        pendingMessages = strings("pending_messages"),
        choices = list("choices").map {
            val choice = it.stringMap()
            StoredChatChoice(choice.text("dialogue_id"), choice.text("choice_id"))
        },
        specialChoices = strings("special_choices"),
        discoveredAtStart = strings("discovered_at_start"),
        evidence = RunEvidence(
            evidence.flag("weather_clue"), evidence.flag("other_record_linked"),
            evidence.flag("location_task_completed"), evidence.flag("required_progress_completed"),
            evidence.flag("final_operation_completed"),
        ),
        finalChoice = this["final_choice"]?.let { it as? String ?: invalidBackup() },
        scoreRulesVersion = int("score_rules_version"),
        endingRulesVersion = int("ending_rules_version"),
        introMessageRead = flag("intro_message_read"),
        p2Completed = flag("p2_completed"),
        secondRecordViewed = flag("second_record_viewed"),
        p3Completed = flag("p3_completed"),
        thirdRecordViewed = flag("third_record_viewed"),
        p4Completed = if ("p4_completed" in this) flag("p4_completed") else false,
    )
}

private fun invalidBackup(): Nothing = throw IllegalArgumentException("Invalid game backup.")
private fun Map<String, Any?>.text(key: String) = this[key] as? String ?: invalidBackup()
private fun Map<String, Any?>.number(key: String) = this[key] as? Long ?: invalidBackup()
private fun Map<String, Any?>.int(key: String) = Math.toIntExact(number(key))
private fun Map<String, Any?>.flag(key: String) = this[key] as? Boolean ?: invalidBackup()
private fun Map<String, Any?>.list(key: String) = this[key] as? List<*> ?: invalidBackup()
private fun Map<String, Any?>.strings(key: String) = list(key).map { it as? String ?: invalidBackup() }
private fun Map<String, Any?>.obj(key: String) = this[key].stringMap()
private fun Any?.stringMap(): Map<String, Any?> =
    (this as? Map<*, *>)?.entries?.associate { (key, value) -> (key as? String ?: invalidBackup()) to value }
        ?: invalidBackup()
