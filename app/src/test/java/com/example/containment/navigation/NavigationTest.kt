package com.example.containment.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationTest {

    @Test
    fun testRecordDetailRouteFormatting() {
        val recordId = "CR-9092-B"
        val route = Routes.recordDetail(recordId)
        assertEquals("record_detail/CR-9092-B", route)
    }

    @Test
    fun testRouteConstants() {
        assertEquals("title_sign_in", Routes.TITLE_SIGN_IN)
        assertEquals("lobby", Routes.LOBBY)
        assertEquals("intro", Routes.INTRO)
        assertEquals("reset_error", Routes.RESET_ERROR)
        assertEquals("tutorial", Routes.TUTORIAL)
        assertEquals("messages", Routes.MESSAGES)
        assertEquals("home", Routes.HOME)
        assertEquals("puzzle/p1", Routes.PUZZLE_P1)
        assertEquals("task/location", Routes.TASK_LOCATION)
        assertEquals("task/weather", Routes.TASK_WEATHER)
    }
}
