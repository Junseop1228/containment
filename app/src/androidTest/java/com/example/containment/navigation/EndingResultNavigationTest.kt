package com.example.containment.navigation

import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.containment.story.EndingId
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EndingResultNavigationTest {
    @Test fun everyEndingOpensCollectionAndBackReturnsToLobby() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            for (ending in EndingId.entries) {
                for (lobbyRetained in listOf(false, true)) {
                    val store = ViewModelStore()
                    try {
                        val nav = NavHostController(instrumentation.targetContext)
                        nav.setViewModelStore(store)
                        nav.navigatorProvider.addNavigator(ComposeNavigator())
                        nav.graph = nav.createGraph(startDestination = Routes.LOBBY) {
                            composable(Routes.LOBBY) { }
                            composable(Routes.HOME) { }
                            composable(Routes.ENDING_RESULT) { }
                            composable(Routes.ENDING_COLLECTION) { }
                            composable(Routes.ENDING_DETAIL) { }
                        }
                        nav.navigate(Routes.HOME) {
                            if (!lobbyRetained) popUpTo(Routes.LOBBY) { inclusive = true }
                        }
                        nav.navigate(Routes.endingResult("run-${ending.name}")) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }

                        nav.openEndingCollectionFromResult()

                        assertEquals(ending.name, Routes.ENDING_COLLECTION, nav.currentDestination?.route)
                        assertEquals(Routes.LOBBY, nav.previousBackStackEntry?.destination?.route)
                        assertTrue(nav.popBackStack())
                        assertEquals(Routes.LOBBY, nav.currentDestination?.route)
                        assertNull(nav.previousBackStackEntry)
                    } finally {
                        store.clear()
                    }
                }
            }
        }
    }
}
