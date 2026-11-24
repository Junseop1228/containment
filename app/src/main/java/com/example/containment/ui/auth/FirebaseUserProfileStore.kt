package com.example.containment.ui.auth

import com.example.containment.ui.screens.AuthUser
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/** Uses the authenticated UID as document ID; merge leaves permanent facts untouched. */
class FirebaseUserProfileStore : UserProfileStore {
    override suspend fun upsert(user: AuthUser) {
        check(FirebaseAuth.getInstance().currentUser?.uid == user.uid)
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(user.uid)
            .set(user.profileFields(), SetOptions.merge())
            .awaitResult()
    }
}
