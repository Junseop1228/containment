package com.example.containment.ui

import com.example.containment.navigation.Routes
import com.example.containment.story.EndingId
import com.example.containment.story.FinalChoice
import org.junit.Assert.assertEquals
import org.junit.Test

class EndingNavigationTest {

    @Test
    fun testFinalOperationRouteFormatting() {
        val routeReset = Routes.finalOperation(FinalChoice.RESET)
        val routeRelease = Routes.finalOperation(FinalChoice.RELEASE)
        val routeSeal = Routes.finalOperation(FinalChoice.SEAL)

        assertEquals("final_operation/RESET", routeReset)
        assertEquals("final_operation/RELEASE", routeRelease)
        assertEquals("final_operation/SEAL", routeSeal)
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
        assertEquals("final_operation/{choice}", Routes.FINAL_OPERATION)
        assertEquals("ending_result", Routes.ENDING_RESULT)
        assertEquals("ending_collection", Routes.ENDING_COLLECTION)
        assertEquals("ending_detail/{endingId}", Routes.ENDING_DETAIL)
    }
}
