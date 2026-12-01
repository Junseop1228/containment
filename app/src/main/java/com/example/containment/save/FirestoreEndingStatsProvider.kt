package com.example.containment.save

import com.example.containment.story.EndingStatsFeed
import com.example.containment.story.EndingStatsFeedResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Reads the single published aggregate for a signed-in, non-anonymous account. */
class FirestoreEndingStatsProvider internal constructor(
    private val readDocument: suspend () -> Map<String, Any?>?,
) {
    constructor(firestore: FirebaseFirestore, auth: FirebaseAuth) : this({
        val user = auth.currentUser?.takeUnless { it.isAnonymous }
        if (user == null) {
            null
        } else {
            val snapshot = firestore.document(DOCUMENT_PATH).get(Source.SERVER).await()
            snapshot.data.takeIf { auth.currentUser?.takeUnless { it.isAnonymous }?.uid == user.uid }
        }
    })

    suspend fun load(): EndingStatsFeedResult = withTimeoutOrNull(READ_TIMEOUT_MILLIS) {
        EndingStatsFeed { readDocument()?.let { JSONObject(it).toString() } }.load()
    } ?: EndingStatsFeedResult.Failed

    companion object {
        const val DOCUMENT_PATH = "public_stats/ending_summary"
        private const val READ_TIMEOUT_MILLIS = 10_000L
    }
}
