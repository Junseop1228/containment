package com.example.containment.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.containment.ui.screens.FirstContactScreen
import com.example.containment.ui.screens.HomeScreen
import com.example.containment.ui.screens.IntroScreen
import com.example.containment.ui.screens.MessagesScreen
import com.example.containment.ui.screens.RecordDetailScreen
import com.example.containment.ui.screens.ResetErrorScreen
import com.example.containment.ui.screens.TutorialScreen
import com.example.containment.ui.screens.puzzles.P1PuzzleScreen

object Routes {
    const val INTRO = "intro"
    const val RESET_ERROR = "reset_error"
    const val TUTORIAL = "tutorial"
    const val FIRST_CONTACT = "first_contact"
    const val MESSAGES = "messages"
    const val MESSAGES_PATTERN = "messages?conversationId={conversationId}"
    const val HOME = "home"
    const val PUZZLE_P1 = "puzzle/p1"
    const val RECORD_DETAIL = "record_detail/{recordId}"

    fun messagesDetail(conversationId: String) = "messages?conversationId=$conversationId"
    fun recordDetail(recordId: String) = "record_detail/$recordId"
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    var isP1Unlocked by remember { mutableStateOf(false) }
    var isNavigating by remember { mutableStateOf(false) }

    // Helper debounce guard to prevent multi-tap rapid navigation
    fun safeNavigate(action: () -> Unit) {
        if (!isNavigating) {
            isNavigating = true
            action()
            isNavigating = false
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.INTRO
    ) {
        composable(Routes.INTRO) {
            IntroScreen(
                onStartReset = {
                    safeNavigate {
                        navController.navigate(Routes.RESET_ERROR) {
                            popUpTo(Routes.INTRO) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Routes.RESET_ERROR) {
            ResetErrorScreen(
                onRunDiagnostics = {
                    safeNavigate {
                        navController.navigate(Routes.TUTORIAL) {
                            popUpTo(Routes.RESET_ERROR) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Routes.TUTORIAL) {
            TutorialScreen(
                onTutorialComplete = {
                    safeNavigate {
                        navController.navigate(Routes.FIRST_CONTACT) {
                            popUpTo(Routes.TUTORIAL) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Routes.FIRST_CONTACT) {
            FirstContactScreen(
                onOpenMessages = {
                    safeNavigate {
                        navController.navigate(Routes.messagesDetail("UNKNOWN")) {
                            popUpTo(Routes.FIRST_CONTACT) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(
            route = Routes.MESSAGES_PATTERN,
            arguments = listOf(
                navArgument("conversationId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val conversationId = backStackEntry.arguments?.getString("conversationId")
            MessagesScreen(
                initialConversationId = conversationId,
                onFirstMessageRead = {
                    isP1Unlocked = true
                },
                onNavigateToHome = {
                    safeNavigate {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                isP1Unlocked = isP1Unlocked,
                onOpenMessages = {
                    safeNavigate {
                        navController.navigate(Routes.MESSAGES)
                    }
                },
                onOpenP1Puzzle = {
                    safeNavigate {
                        navController.navigate(Routes.PUZZLE_P1)
                    }
                }
            )
        }

        composable(Routes.PUZZLE_P1) {
            P1PuzzleScreen(
                onAbort = {
                    safeNavigate {
                        navController.popBackStack()
                    }
                },
                onPuzzleSuccess = { recordId ->
                    safeNavigate {
                        navController.navigate(Routes.recordDetail(recordId)) {
                            popUpTo(Routes.PUZZLE_P1) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(
            route = Routes.RECORD_DETAIL,
            arguments = listOf(navArgument("recordId") { type = NavType.StringType })
        ) { backStackEntry ->
            val recordId = backStackEntry.arguments?.getString("recordId") ?: "CR-9092-B"
            RecordDetailScreen(
                recordId = recordId,
                onClose = {
                    safeNavigate {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}
