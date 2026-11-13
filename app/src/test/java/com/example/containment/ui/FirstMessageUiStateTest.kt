package com.example.containment.ui

import com.example.containment.ui.screens.FirstMessageUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstMessageUiStateTest {
    @Test
    fun deliveryShowsUnreadBanner() {
        val state = FirstMessageUiState().arrive(100L)
        assertTrue(state.showBanner)
        assertTrue(state.hasUnreadMessage)
        assertFalse(state.isRead)
    }

    @Test
    fun backDismissalDoesNotReadMessageOrReplayBannerOnReturn() {
        val dismissed = FirstMessageUiState().arrive(100L).dismissBanner()
        val returned = dismissed.arrive(200L)
        assertFalse(returned.showBanner)
        assertTrue(returned.hasUnreadMessage)
        assertFalse(returned.isRead)
        assertEquals(100L, returned.arrivedAtMillis)
    }

    @Test
    fun openingListDismissesBannerButKeepsMessageUnread() {
        val state = FirstMessageUiState().arrive(100L).dismissBanner()
        assertTrue(state.hasUnreadMessage)
        assertFalse(state.isRead)
    }

    @Test
    fun readingDetailFromNotificationClearsBadgeAndDoesNotReplay() {
        val state = FirstMessageUiState().arrive(100L).dismissBanner().read()
        assertTrue(state.isRead)
        assertFalse(state.hasUnreadMessage)
        assertFalse(state.showBanner)
        assertEquals(state, state.arrive(200L).read())
    }

    @Test
    fun readingBeforeDeliveryCannotUnlockPreview() {
        assertEquals(FirstMessageUiState(), FirstMessageUiState().read())
    }

    @Test
    fun restoredPresentationFieldsRetainDismissalAndArrivalTime() {
        val original = FirstMessageUiState().arrive(100L).dismissBanner()
        val restored = FirstMessageUiState(
            original.arrivedAtMillis, original.bannerDismissed, original.isRead
        ).arrive(300L)
        assertEquals(original, restored)
        assertFalse(restored.showBanner)
    }
}
