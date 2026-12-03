package com.example.containment.qr

import com.example.containment.ui.screens.AuthUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PublicProfileFieldsTest {

    @Test
    fun userIdAlwaysEqualsUid() {
        val user = AuthUser(uid = "user123", displayName = "Alice")
        val fields = publicProfileFields(user)
        assertEquals("user123", fields["user_id"])
    }

    @Test
    fun displayNameIsTrimmed() {
        val user = AuthUser(uid = "user123", displayName = "  Bob  ")
        val fields = publicProfileFields(user)
        assertEquals("Bob", fields["display_name"])
    }

    @Test
    fun blankOrNullDisplayNameIsOmitted() {
        val nullUser = AuthUser(uid = "user123", displayName = null)
        val nullFields = publicProfileFields(nullUser)
        assertFalse("display_name should be omitted for null name", nullFields.containsKey("display_name"))

        val blankUser = AuthUser(uid = "user123", displayName = "   \t\n")
        val blankFields = publicProfileFields(blankUser)
        assertFalse("display_name should be omitted for blank name", blankFields.containsKey("display_name"))
    }

    @Test
    fun displayNameOver40CharsIsCutTo40() {
        val longName = "A".repeat(41)
        val user = AuthUser(uid = "user123", displayName = longName)
        val fields = publicProfileFields(user)
        assertEquals("A".repeat(40), fields["display_name"])
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankUidThrows() {
        publicProfileFields(AuthUser(uid = ""))
    }
}
