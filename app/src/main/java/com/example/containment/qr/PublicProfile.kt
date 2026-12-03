package com.example.containment.qr

import com.example.containment.ui.screens.AuthUser

/**
 * Public profile information exposed for QR scanner verification.
 */
data class PublicProfile(
    val uid: String,
    val displayName: String?
)

/**
 * Result of querying a public profile.
 */
sealed interface PublicProfileLookupResult {
    data class Found(val profile: PublicProfile) : PublicProfileLookupResult
    data object NotFound : PublicProfileLookupResult
    data object Unavailable : PublicProfileLookupResult
    data class Failed(val message: String) : PublicProfileLookupResult
}

/**
 * Interface for finding public profiles by UID.
 */
interface PublicProfileLookup {
    suspend fun find(uid: String): PublicProfileLookupResult
}

/**
 * Constructs the field map for a public profile document in Firestore.
 */
fun publicProfileFields(user: AuthUser): Map<String, Any> {
    require(user.uid.isNotBlank()) { "User UID must not be blank" }
    val result = mutableMapOf<String, Any>("user_id" to user.uid)
    val trimmedName = user.displayName?.trim()
    if (!trimmedName.isNullOrBlank()) {
        result["display_name"] = trimmedName.take(40)
    }
    return result
}
