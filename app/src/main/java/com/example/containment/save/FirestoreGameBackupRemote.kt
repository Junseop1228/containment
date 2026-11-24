package com.example.containment.save

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine

/** Firestore transport. The caller supplies the SDK instances and owns when backups run. */
internal class FirestoreGameBackupRemote(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
) : GameBackupRemote {
    override suspend fun submit(request: GameBackupRequest, isCurrent: () -> Boolean): BackupReply {
        val context = currentCoroutineContext()
        val source = request.source
        fun checkSession() {
            val user = auth.currentUser
            if (!context.isActive || !isCurrent() || user?.uid != source.userId || user.isAnonymous) {
                throw FirebaseFirestoreException("Backup session is no longer active", FirebaseFirestoreException.Code.PERMISSION_DENIED)
            }
        }

        checkSession()
        val account = firestore.collection("users").document(source.userId.documentId())
        val currentRef = account.collection("game_saves").document("current")
        val historyCollection = account.collection("ending_history")
        val current = request.current
        val history = request.history
        val referenceId = current["completed_run_id"] as? String
        val requiredHistory = if (referenceId == null) history else history +
            (referenceId to checkNotNull(request.completedReference()))
        val historyRefs = requiredHistory.keys.associateWith { historyCollection.document(it.documentId()) }
        val nextVersion = Math.addExact(request.baseServerVersion ?: 0L, 1L)
        val receipt = BackupReply.Confirmed(request.requestId, request.digest, nextVersion)

        return suspendCancellableCoroutine { continuation ->
            firestore.runTransaction<BackupReply> { transaction ->
                checkSession()
                val previous = transaction.get(currentRef).data
                val previousVersion = previous?.get("server_version") as? Long
                if (previous != null && !previous.isKnownCurrent(source, current.keys)) {
                    return@runTransaction BackupReply.Conflict
                }
                val replay = previous?.get("last_backup_request_id") == request.requestId
                if (replay) {
                    if (previousVersion != nextVersion || previous["request_digest"] != request.digest ||
                        previous.filterKeys { it !in serverFields } != current
                    ) return@runTransaction BackupReply.Conflict
                } else if (previousVersion != request.baseServerVersion ||
                    previous != null && (previous["local_revision"] as Long) > (current["local_revision"] as Long)
                ) {
                    return@runTransaction BackupReply.Conflict
                }

                val existing = historyRefs.mapValues { (_, ref) -> transaction.get(ref).data }
                for ((runId, facts) in requiredHistory) {
                    val archived = existing[runId]
                    if (archived == null) {
                        if (replay || runId !in history) return@runTransaction BackupReply.Conflict
                    } else if (archived != facts) {
                        return@runTransaction BackupReply.Conflict
                    }
                }
                checkSession()
                if (!replay) {
                    for ((runId, facts) in history) {
                        if (existing[runId] == null) transaction.set(historyRefs.getValue(runId), facts)
                    }
                    transaction.set(currentRef, current + mapOf(
                        "server_version" to nextVersion,
                        "last_backup_request_id" to request.requestId,
                        "request_digest" to request.digest,
                        "updated_at" to FieldValue.serverTimestamp(),
                    ))
                }
                receipt
            }.addOnCompleteListener { task ->
                val result = if (task.isSuccessful) Result.success(task.result) else Result.failure(
                    task.exception ?: IllegalStateException("Firestore backup transaction was cancelled")
                )
                continuation.resumeWith(result)
            }
        }
    }

    private fun String.documentId(): String {
        require(isNotBlank() && '/' !in this && this != "." && this != "..")
        return this
    }

    private fun Map<String, Any?>.isKnownCurrent(source: BackupSource, payloadKeys: Set<String>): Boolean {
        val state = this["current_state"]
        val runId = this["current_run_id"] as? String ?: return false
        val stateFields = when (state) {
            "active" -> keys.contains("active_facts") && (this["active_facts"] as? Map<*, *>)?.get("run_id") == runId
            "completed" -> this["completed_run_id"] == runId
            else -> false
        }
        val stateKey = if (state == "active") "active_facts" else "completed_run_id"
        val expected = (payloadKeys - "active_facts" - "completed_run_id") + stateKey + serverFields
        return keys == expected && stateFields &&
            this["user_id"] == source.userId && this["local_owner_id"] == source.localOwnerId &&
            this["source_id"] == source.sourceId && this["backup_schema_version"] == BACKUP_SCHEMA_VERSION &&
            this["local_schema_version"] == 6L && (this["local_revision"] as? Long)?.let { it >= 0 } == true &&
            (this["server_version"] as? Long)?.let { it > 0 } == true &&
            this["last_backup_request_id"] is String && this["request_digest"] is String &&
            this["updated_at"] is Timestamp
    }

    private companion object {
        val serverFields = setOf("server_version", "last_backup_request_id", "request_digest", "updated_at")
    }
}
