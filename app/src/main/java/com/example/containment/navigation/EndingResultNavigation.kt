package com.example.containment.navigation

import androidx.navigation.NavHostController

/** Opens the lobby's archive, removing completed gameplay from the back stack. */
internal fun NavHostController.openEndingCollectionFromResult() {
    navigate(Routes.LOBBY) {
        popUpTo(graph.id) { inclusive = false }
        launchSingleTop = true
    }
    navigate(Routes.ENDING_COLLECTION) { launchSingleTop = true }
}
