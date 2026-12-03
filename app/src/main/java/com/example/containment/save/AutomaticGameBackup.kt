package com.example.containment.save

import com.google.firebase.firestore.FirebaseFirestoreException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

private const val INITIAL_RETRY_MS = 1_000L
private const val MAX_RETRY_MS = 60_000L

internal fun AccountGameBackup.startAutomatic(
    scope: CoroutineScope,
    state: StateFlow<AccountSaveState>,
): Job = scope.launch {
    state.collectLatest { account ->
        if (account !is AccountSaveState.Ready || account.session.development) return@collectLatest

        // The first emission resumes the journal. While a send is running, newer
        // revisions conflate, and the next scan reads the actual disk state.
        account.repository.committedRevision.takeWhile { drainAccount(account) }.collect()
    }
}

/** Return false to stop automatic attempts until a new Ready account is selected. */
private suspend fun AccountGameBackup.drainAccount(account: AccountSaveState.Ready): Boolean {
    var retryMs = INITIAL_RETRY_MS
    while (true) {
        val result = try {
            syncOnce(account)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (!error.isTransientBackupFailure()) return false
            delay(retryMs)
            retryMs = (retryMs * 2).coerceAtMost(MAX_RETRY_MS)
            continue
        }

        when (result) {
            BackupSyncResult.INACTIVE, BackupSyncResult.CONFLICT -> return false
            BackupSyncResult.UP_TO_DATE -> return true
            BackupSyncResult.CONFIRMED -> retryMs = INITIAL_RETRY_MS
        }
    }
}

internal fun Exception.isTransientBackupFailure(): Boolean = when (this) {
    is FirebaseFirestoreException -> code in setOf(
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
        FirebaseFirestoreException.Code.ABORTED,
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
    )
    is IOException -> true
    else -> false
}
