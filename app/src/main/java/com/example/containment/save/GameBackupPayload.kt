package com.example.containment.save

import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.StoredRunFacts
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest

internal const val BACKUP_SCHEMA_VERSION = 1L

internal data class BackupSource(val userId: String, val localOwnerId: String, val sourceId: String)

/** Wire fields for backup schema 1. Server-managed fields are added by the transport. */
internal class GameBackupPayload(source: BackupSource, snapshot: RunProgress) {
    private val stored = RunProgressMapping.store(snapshot)
    private val evidence = stored.accountEvidence
    // Preserve the v6 wire shape and digest for in-flight requests from older app versions.
    private val accountFields = if (evidence.weatherClueOwned || evidence.otherRecordLinked) {
        mapOf("account_evidence" to mapOf(
            "weather_clue" to evidence.weatherClueOwned,
            "other_record_linked" to evidence.otherRecordLinked,
        ))
    } else emptyMap()
    private val identity = mapOf(
        "user_id" to source.userId,
        "local_owner_id" to source.localOwnerId,
        "backup_schema_version" to BACKUP_SCHEMA_VERSION,
    )

    init {
        require(stored.localOwnerId == source.localOwnerId)
    }

    val current: Map<String, Any?> = identity + mapOf(
        "source_id" to source.sourceId,
        "local_schema_version" to if (accountFields.isEmpty()) 6L else 7L,
        "local_revision" to stored.revision,
        "current_run_id" to snapshot.currentFacts.runId,
        "current_state" to if (stored.activeRun != null) "active" else "completed",
        "last_start" to stored.lastStart?.let {
            mapOf("request_id" to it.requestId, "expected_run_id" to it.expectedRunId, "new_run_id" to it.newRunId)
        },
    ) + accountFields + (stored.activeRun?.let { mapOf("active_facts" to it.backupFields()) }
        ?: mapOf("completed_run_id" to checkNotNull(stored.completedRunReference)))

    val history: Map<String, Map<String, Any?>> = stored.completedRuns.associate { run ->
        run.facts.runId to (identity + mapOf(
            "run_id" to run.facts.runId,
            "facts" to run.facts.backupFields(),
            "trust_score" to run.trust.toLong(),
            "control_score" to run.control.toLong(),
            "ending_id" to run.ending,
            "completed_at_ms" to run.completedAtMillis,
        ))
    }
}

private fun StoredRunFacts.backupFields(): Map<String, Any?> = linkedMapOf(
    "run_id" to runId,
    "tutorial_completed" to tutorialCompleted,
    "p1_completed" to p1Completed,
    "first_record_viewed" to firstRecordViewed,
    "p2_completed" to p2Completed,
    "second_record_viewed" to secondRecordViewed,
    "p3_completed" to p3Completed,
    "third_record_viewed" to thirdRecordViewed,
    "intro_message_read" to introMessageRead,
    "pending_messages" to pendingMessages.toList(),
    "choices" to choices.sortedBy { it.dialogue }.map {
        mapOf("dialogue_id" to it.dialogue, "choice_id" to it.choice)
    },
    "special_choices" to specialChoices.sorted(),
    "discovered_at_start" to discoveredAtStart.sorted(),
    "evidence" to mapOf(
        "weather_clue" to evidence.weatherClue,
        "other_record_linked" to evidence.otherRecordLinked,
        "location_task_completed" to evidence.locationTaskCompleted,
        "required_progress_completed" to evidence.requiredProgressCompleted,
        "final_operation_completed" to evidence.finalOperationCompleted,
    ),
    "final_choice" to finalChoice,
    "score_rules_version" to scoreRulesVersion.toLong(),
    "ending_rules_version" to endingRulesVersion.toLong(),
) + (if (p4Completed) mapOf("p4_completed" to true) else emptyMap()) +
    (if (p4ResultViewed) mapOf("p4_result_viewed" to true) else emptyMap()) +
    (if (notificationMask != 0) mapOf("notification_mask" to notificationMask.toLong()) else emptyMap())

/** Canonical schema-1 digest: typed values, UTF-8 strings, sorted map keys, ordered lists. */
internal fun backupDigest(value: Any?): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val sink = object : OutputStream() {
        override fun write(value: Int) = Unit
        override fun write(bytes: ByteArray, offset: Int, length: Int) = Unit
    }
    DataOutputStream(BufferedOutputStream(DigestOutputStream(sink, digest))).use { it.writeBackupValue(value) }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private fun DataOutputStream.writeBackupValue(value: Any?) {
    when (value) {
        null -> writeByte(0)
        is String -> {
            writeByte(1)
            val bytes = value.toByteArray(Charsets.UTF_8)
            writeInt(bytes.size)
            write(bytes)
        }
        is Long -> {
            writeByte(2)
            writeLong(value)
        }
        is Boolean -> {
            writeByte(3)
            writeBoolean(value)
        }
        is List<*> -> {
            writeByte(4)
            writeInt(value.size)
            for (item in value) {
                writeBackupValue(item)
            }
        }
        is Map<*, *> -> {
            writeByte(5)
            val entries = value.entries.toList().sortedBy { (key, _) -> key.toString() }
            writeInt(entries.size)
            for ((key, v) in entries) {
                require(key is String)
                val bytes = key.toByteArray(Charsets.UTF_8)
                writeInt(bytes.size)
                write(bytes)
                writeBackupValue(v)
            }
        }
        else -> throw IllegalArgumentException("Unsupported backup value type: ${value?.javaClass?.name}")
    }
}
