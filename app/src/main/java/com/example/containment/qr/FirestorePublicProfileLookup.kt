package com.example.containment.qr

import com.example.containment.ui.auth.awaitResult
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

class FirestorePublicProfileLookup(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : PublicProfileLookup {

    override suspend fun find(uid: String): PublicProfileLookupResult {
        return try {
            withTimeout(10_000L) {
                val snapshot = firestore
                    .collection("public_profiles")
                    .document(uid)
                    .get(Source.SERVER)
                    .awaitResult()

                if (snapshot.exists() && snapshot.getString("user_id") == uid) {
                    val displayName = snapshot.getString("display_name")
                    PublicProfileLookupResult.Found(PublicProfile(uid, displayName))
                } else {
                    PublicProfileLookupResult.NotFound
                }
            }
        } catch (e: TimeoutCancellationException) {
            PublicProfileLookupResult.Unavailable
        } catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> PublicProfileLookupResult.Unavailable
                else -> PublicProfileLookupResult.Failed(e.code.name)
            }
        } catch (e: CancellationException) {
            throw e
        }
    }
}
