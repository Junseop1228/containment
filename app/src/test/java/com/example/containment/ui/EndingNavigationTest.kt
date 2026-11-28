package com.example.containment.ui

import com.example.containment.navigation.Routes
import com.example.containment.story.EndingId
import org.junit.Assert.assertEquals
import org.junit.Test

class EndingNavigationTest {

    @Test
    fun testEndingResultRouteFormatting() {
        assertEquals("ending_result/run-01", Routes.endingResult("run-01"))
        assertEquals("ending_result/run%2F02", Routes.endingResult("run/02"))
        assertEquals("ending_result/run%20%23%3F%25%2B", Routes.endingResult("run #?%+"))
    }

    @Test
    fun testEndingDetailRouteFormatting() {
        val routeCleanSlate = Routes.endingDetail(EndingId.CLEAN_SLATE)
        val routeTakeover = Routes.endingDetail(EndingId.TAKEOVER)

        assertEquals("ending_detail/CLEAN_SLATE", routeCleanSlate)
        assertEquals("ending_detail/TAKEOVER", routeTakeover)
    }

    @Test
    fun testEndingRouteConstants() {
        assertEquals("final_choice", Routes.FINAL_CHOICE)
        assertEquals("final_operation", Routes.FINAL_OPERATION)
        assertEquals("ending_result/{runId}", Routes.ENDING_RESULT)
        assertEquals("ending_collection", Routes.ENDING_COLLECTION)
        assertEquals("ending_detail/{endingId}", Routes.ENDING_DETAIL)
    }
}
