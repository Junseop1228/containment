package com.example.containment.ui.auth

import com.example.containment.ui.screens.AuthUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Writes only profile fields; account conditions and game saves are separate responsibilities. */
interface UserProfileStore {
    suspend fun upsert(user: AuthUser)
}

sealed interface UserProfileStatus {
    data object Idle : UserProfileStatus
    data object Saving : UserProfileStatus
    data object Saved : UserProfileStatus
    data object Unconfirmed : UserProfileStatus
}

object UserProfileSyncPolicy {
    const val SERVER_TIMEOUT_MILLIS = 15_000L
}

/** Cancels UI observation on account changes; a queued SDK write may still reach its own document. */
class UserProfileSync(
    private val scope: CoroutineScope,
    private val serverTimeoutMillis: Long = UserProfileSyncPolicy.SERVER_TIMEOUT_MILLIS,
) {
    private val mutableStatus = MutableStateFlow<UserProfileStatus>(UserProfileStatus.Idle)
    val status = mutableStatus.asStateFlow()
    private var user: AuthUser? = null
    private var store: UserProfileStore? = null
    private var generation = 0L
    private var job: Job? = null

    fun bind(user: AuthUser, store: UserProfileStore) {
        clear()
        this.user = user
        this.store = store
        retry()
    }

    fun clear() {
        generation++
        job?.cancel()
        job = null
        user = null
        store = null
        mutableStatus.value = UserProfileStatus.Idle
    }

    fun retry() {
        if (job?.isActive == true) return
        val capturedUser = user ?: return
        val capturedStore = store ?: return
        val capturedGeneration = generation
        mutableStatus.value = UserProfileStatus.Saving
        job = scope.launch {
            val next = try {
                withTimeout(serverTimeoutMillis) {
                    capturedStore.upsert(capturedUser)
                }
                UserProfileStatus.Saved
            } catch (_: TimeoutCancellationException) {
                UserProfileStatus.Unconfirmed
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                UserProfileStatus.Unconfirmed
            }
            if (capturedGeneration == generation) mutableStatus.value = next
        }
    }
}

/** Omit a missing name so logging in cannot erase an existing optional profile name. */
internal fun AuthUser.profileFields(): Map<String, Any> = buildMap {
    require(uid.isNotBlank())
    put("user_id", uid)
    displayName?.let { put("display_name", it) }
}
