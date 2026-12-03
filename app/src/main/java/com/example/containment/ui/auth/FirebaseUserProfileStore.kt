package com.example.containment.ui.auth

import com.example.containment.qr.publicProfileFields
import com.example.containment.ui.screens.AuthUser
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException

/** Uses the authenticated UID as document ID; merge leaves permanent facts untouched. */
class FirebaseUserProfileStore : UserProfileStore {
    override suspend fun upsert(user: AuthUser) {
        check(FirebaseAuth.getInstance().currentUser?.uid == user.uid)
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(user.uid)
            .set(user.profileFields(), SetOptions.merge())
            .awaitResult()

        try {
            FirebaseFirestore.getInstance()
                .collection("public_profiles")
                .document(user.uid)
                .set(publicProfileFields(user))
                .awaitResult()
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseFirestoreException) {
            // Public profile document update is best-effort and is retried on the next sign-in.
        }
    }
}
