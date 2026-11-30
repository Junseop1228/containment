package com.example.containment.ui

import com.example.containment.navigation.Routes
import com.example.containment.ui.screens.AuthUser
import com.example.containment.ui.screens.LobbyActionStatus
import com.example.containment.ui.screens.SaveCheckStatus
import com.example.containment.ui.screens.SignInStatus
import com.example.containment.ui.screens.TitleLobbyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleLobbyUiStateTest {

    @Test
    fun testTitleLobbyState_InitialDefaults() {
        val state = TitleLobbyState()
        assertFalse(state.isAuthenticated)
        assertEquals(SignInStatus.Idle, state.signInStatus)
        assertEquals(SaveCheckStatus.Loading, state.saveCheckStatus)
        assertEquals(LobbyActionStatus.Idle, state.actionStatus)
        assertFalse(state.showOverwriteDialog)
        assertFalse(state.canContinue)
    }

    @Test
    fun testTitleLobbyState_IsAuthenticated() {
        val user = AuthUser(uid = "user_123", displayName = "Test Operator")
        val state = TitleLobbyState(authUser = user)
        assertTrue(state.isAuthenticated)
    }

    @Test
    fun testTitleLobbyState_CanContinue_OnlyWhenSaveExistsAndNotBusy() {
        val user = AuthUser(uid = "user_123")

        // Case 1: Authenticated but NoSave -> cannot continue
        val noSaveState = TitleLobbyState(
            authUser = user,
            saveCheckStatus = SaveCheckStatus.NoSave
        )
        assertFalse(noSaveState.canContinue)

        // Case 2: Authenticated with HasSave and Idle -> can continue
        val hasSaveState = TitleLobbyState(
            authUser = user,
            isDevelopmentSession = true,
            saveCheckStatus = SaveCheckStatus.HasSave(hasCompletedTutorial = true)
        )
        assertTrue(hasSaveState.canContinue)

        // Case 3: Authenticated with HasSave but Resetting -> cannot continue
        val busyState = TitleLobbyState(
            authUser = user,
            isDevelopmentSession = true,
            saveCheckStatus = SaveCheckStatus.HasSave(hasCompletedTutorial = true),
            actionStatus = LobbyActionStatus.Resetting(isOverwriting = true)
        )
        assertFalse(busyState.canContinue)

        // Case 4: Authenticated with Completed -> cannot continue
        val completedState = TitleLobbyState(
            authUser = user,
            isDevelopmentSession = true,
            saveCheckStatus = SaveCheckStatus.Completed
        )
        assertFalse(completedState.canContinue)
    }

    @Test
    fun testSaveCheckStatusError_NotTreatedAsNoSave() {
        val errorStatus = SaveCheckStatus.Error("Storage error")
        val noSaveStatus = SaveCheckStatus.NoSave

        assertNotEquals(noSaveStatus, errorStatus)
        assertEquals("Storage error", errorStatus.message)
    }

    @Test
    fun testNavigationRoutes_TitleAndLobbyConstants() {
        assertEquals("title_sign_in", Routes.TITLE_SIGN_IN)
        assertEquals("lobby", Routes.LOBBY)
    }
}
