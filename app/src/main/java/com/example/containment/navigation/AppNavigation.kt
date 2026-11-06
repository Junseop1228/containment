package com.example.containment.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.containment.ui.screens.FirstContactScreen
import com.example.containment.ui.screens.FirstMessageUiState
import com.example.containment.ui.screens.IntroScreen
import com.example.containment.ui.screens.MessagesScreen
import com.example.containment.ui.screens.RecordDetailScreen
import com.example.containment.ui.screens.ResetErrorScreen
import com.example.containment.ui.screens.TutorialScreen
import com.example.containment.ui.screens.puzzles.P1PuzzleScreen
import kotlinx.coroutines.delay

object Routes {
    const val INTRO = "intro"
    const val RESET_ERROR = "reset_error"
    const val TUTORIAL = "tutorial"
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
    var firstMessage by rememberSaveable(
        stateSaver = listSaver<FirstMessageUiState, Any>(
            save = { listOf(it.arrivedAtMillis ?: -1L, it.bannerDismissed, it.isRead) },
            restore = {
                FirstMessageUiState(
                    arrivedAtMillis = (it[0] as Long).takeIf { time -> time >= 0L },
                    bannerDismissed = it[1] as Boolean,
                    isRead = it[2] as Boolean
                )
            }
        )
    ) { mutableStateOf(FirstMessageUiState()) }

    // Outgoing entries stop being RESUMED during the existing fade transition.
    fun safeNavigate(action: () -> Unit) {
        if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
            action()
        }
    }

    fun returnHome() {
        safeNavigate { navController.popBackStack(Routes.HOME, inclusive = false) }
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
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.TUTORIAL) { inclusive = true }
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
                hasUnreadMessage = firstMessage.hasUnreadMessage,
                arrivalTimeMillis = firstMessage.arrivedAtMillis ?: 0L,
                onFirstMessageRead = { firstMessage = firstMessage.read() },
                onNavigateToHome = ::returnHome
            )
        }

        composable(Routes.HOME) { homeEntry ->
            LaunchedEffect(homeEntry) {
                homeEntry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    if (firstMessage.arrivedAtMillis == null) {
                        delay(300)
                        firstMessage = firstMessage.arrive(System.currentTimeMillis())
                    }
                }
            }
            FirstContactScreen(
                showNotification = firstMessage.showBanner,
                hasUnreadMessage = firstMessage.hasUnreadMessage,
                isP1Unlocked = firstMessage.isRead,
                onDismissNotification = { firstMessage = firstMessage.dismissBanner() },
                onOpenNotification = {
                    safeNavigate {
                        firstMessage = firstMessage.dismissBanner()
                        navController.navigate(Routes.messagesDetail("UNKNOWN")) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenMessages = {
                    safeNavigate {
                        // If opened before the banner delay, delivery still occurs exactly once.
                        firstMessage = firstMessage.arrive(System.currentTimeMillis()).dismissBanner()
                        navController.navigate(Routes.MESSAGES) { launchSingleTop = true }
                    }
                },
                onOpenP1Puzzle = {
                    safeNavigate {
                        navController.navigate(Routes.PUZZLE_P1) { launchSingleTop = true }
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
                onClose = ::returnHome
            )
        }
    }
}
