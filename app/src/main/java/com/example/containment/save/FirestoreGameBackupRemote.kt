package com.example.containment.save

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await

/** Firestore transport. The caller supplies the SDK instances and owns when backups run. */
internal class FirestoreGameBackupRemote(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
) : GameBackupRemote, GameBackupRecoveryRemote {
    override suspend fun readRecovery(uid: String, isCurrent: () -> Boolean): RecoveredGameBackup? {
        fun checkSession() {
            val user = auth.currentUser
            if (!isCurrent() || user?.uid != uid || user.isAnonymous) {
                throw FirebaseFirestoreException("Backup session is no longer active", FirebaseFirestoreException.Code.PERMISSION_DENIED)
            }
        }

        checkSession()
        val account = firestore.collection("users").document(uid.documentId())
        val currentRef = account.collection("game_saves").document("current")
        val first = currentRef.get(Source.SERVER).await().data
        checkSession()
        val history = account.collection("ending_history").limit(1001).get(Source.SERVER).await().documents
        checkSession()
        val last = currentRef.get(Source.SERVER).await().data
        checkSession()
        if (first != last) throw IOException("Backup changed during recovery. Retry.")
        if (first == null) {
            require(history.isEmpty()) { "Backup history has no current document." }
            return null
        }
        require(history.size <= 1000 && first["updated_at"] is Timestamp) { "Invalid backup metadata." }
        return decodeGameBackup(uid, first, history.associate { it.id to checkNotNull(it.data) })
    }

    override suspend fun submit(request: GameBackupRequest, isCurrent: () -> Boolean): BackupReply {
        val context = currentCoroutineContext()
        val source = request.source
        fun sessionIsCurrent(): Boolean {
            val user = auth.currentUser
            return context.isActive && isCurrent() && user?.uid == source.userId && !user.isAnonymous
        }

        fun checkSession() {
            if (!sessionIsCurrent()) {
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

        val preparedWrites = AtomicBoolean(false)
        return suspendCancellableCoroutine { continuation ->
            firestore.runTransaction<BackupReply> { transaction ->
                preparedWrites.set(false)
                checkSession()
                val previous = transaction.get(currentRef).data
                val previousVersion = previous?.get("server_version") as? Long
                if (previous != null && !previous.isKnownCurrent(source)) {
                    return@runTransaction BackupReply.Conflict
                }
                val replay = previous?.get("last_backup_request_id") == request.requestId
                if (replay) {
                    if (previousVersion != nextVersion || previous["request_digest"] != request.digest ||
                        previous.filterKeys { it !in backupServerFields } != current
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
                    preparedWrites.set(true)
                }
                receipt
            }.addOnCompleteListener { task ->
                if (!continuation.isActive) return@addOnCompleteListener
                if (task.isSuccessful) {
                    continuation.resumeWith(Result.success(task.result))
                    return@addOnCompleteListener
                }

                val failure = task.exception ?: IllegalStateException("Firestore backup transaction was cancelled")
                if (failure !is FirebaseFirestoreException ||
                    failure.code != FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    !preparedWrites.get() || !sessionIsCurrent()
                ) {
                    continuation.resumeWith(Result.failure(failure))
                    return@addOnCompleteListener
                }

                // The version rule can reject a stale commit before the transaction SDK retries.
                currentRef.get(Source.SERVER).addOnCompleteListener { read ->
                    if (!continuation.isActive) return@addOnCompleteListener
                    val latest = if (read.isSuccessful) read.result.data else null
                    val superseded = sessionIsCurrent() &&
                        latest?.isKnownCurrent(source) == true &&
                        (latest["server_version"] as Long) >= nextVersion &&
                        latest["last_backup_request_id"] != request.requestId
                    continuation.resumeWith(
                        if (superseded) Result.success(BackupReply.Conflict) else Result.failure(failure)
                    )
                }
            }
        }
    }

    private fun String.documentId(): String {
        require(isNotBlank() && '/' !in this && this != "." && this != "..")
        return this
    }

    private fun Map<String, Any?>.isKnownCurrent(source: BackupSource): Boolean {
        val state = this["current_state"]
        val runId = this["current_run_id"] as? String ?: return false
        val stateFields = when (state) {
            "active" -> keys.contains("active_facts") && (this["active_facts"] as? Map<*, *>)?.get("run_id") == runId
            "completed" -> this["completed_run_id"] == runId
            else -> false
        }
        val stateKey = if (state == "active") "active_facts" else "completed_run_id"
        val expected = when (this["local_schema_version"]) {
            6L -> currentFields + stateKey + backupServerFields
            7L -> {
                val evidence = this["account_evidence"] as? Map<*, *> ?: return false
                if (evidence.keys != setOf("weather_clue", "other_record_linked") ||
                    evidence.values.any { it !is Boolean } || true !in evidence.values
                ) return false
                currentFields + stateKey + backupServerFields + "account_evidence"
            }
            else -> return false
        }
        return keys == expected && stateFields &&
            this["user_id"] == source.userId && this["local_owner_id"] == source.localOwnerId &&
            this["source_id"] == source.sourceId && this["backup_schema_version"] == BACKUP_SCHEMA_VERSION &&
            (this["local_revision"] as? Long)?.let { it >= 0 } == true &&
            (this["server_version"] as? Long)?.let { it > 0 } == true &&
            this["last_backup_request_id"] is String && this["request_digest"] is String &&
            this["updated_at"] is Timestamp
    }

    private companion object {
        val currentFields = setOf(
            "user_id", "local_owner_id", "backup_schema_version", "source_id", "local_schema_version",
            "local_revision", "current_run_id", "current_state", "last_start",
        )
    }
}
