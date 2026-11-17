package com.example.containment.navigation

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.InitializationState
import com.example.containment.story.MessageId
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressSnapshot
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.WipAccessRules
import com.example.containment.ui.screens.FirstContactScreen
import com.example.containment.ui.screens.FirstMessageUiState
import com.example.containment.ui.screens.IntroScreen
import com.example.containment.ui.screens.MessagesScreen
import com.example.containment.ui.screens.RecordDetailScreen
import com.example.containment.ui.screens.ResetErrorScreen
import com.example.containment.ui.screens.TutorialScreen
import com.example.containment.ui.screens.apps.GalleryDetailScreen
import com.example.containment.ui.screens.apps.GalleryListScreen
import com.example.containment.ui.screens.apps.RecorderDetailScreen
import com.example.containment.ui.screens.apps.RecorderListScreen
import com.example.containment.ui.screens.puzzles.P1PuzzleScreen
import com.example.containment.ui.screens.puzzles.P2PuzzleScreen
import com.example.containment.ui.screens.puzzles.P3PuzzleScreen
import com.example.containment.ui.theme.AlertRed
import com.example.containment.ui.theme.CyanAccent
import com.example.containment.ui.theme.DarkBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "progress_data")

object AppContainer {
    private var repositoryInstance: ProgressRepository? = null

    fun getRepository(context: Context): ProgressRepository {
        return repositoryInstance ?: synchronized(this) {
            repositoryInstance ?: ProgressRepository(
                DataStoreProgressStorage(context.applicationContext.dataStore)
            ).also { repositoryInstance = it }
        }
    }
}

object Routes {
    const val INTRO = "intro"
    const val RESET_ERROR = "reset_error"
    const val TUTORIAL = "tutorial"
    const val MESSAGES = "messages"
    const val MESSAGES_PATTERN = "messages?conversationId={conversationId}"
    const val HOME = "home"
    const val PUZZLE_P1 = "puzzle/p1"
    const val PUZZLE_P2 = "puzzle/p2"
    const val PUZZLE_P3 = "puzzle/p3"
    const val RECORDER = "recorder"
    const val RECORDER_DETAIL = "recorder_detail/{recordingId}"
    const val GALLERY = "gallery"
    const val GALLERY_DETAIL = "gallery_detail/{photoId}"
    const val RECORD_DETAIL = "record_detail/{recordId}"

    fun messagesDetail(conversationId: String) = "messages?conversationId=$conversationId"
    fun recorderDetail(recordingId: String) = "recorder_detail/$recordingId"
    fun galleryDetail(photoId: String) = "gallery_detail/$photoId"
    fun recordDetail(recordId: String) = "record_detail/$recordId"
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val repository = remember { AppContainer.getRepository(context) }
    val initializationState by repository.initializationState.collectAsState()
    val snapshot by repository.snapshot.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        repository.loadInitialData()
    }

    when (val state = initializationState) {
        is InitializationState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkBackground),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "LOADING SYSTEM MEMORY...",
                    color = CyanAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp
                )
            }
        }
        is InitializationState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkBackground)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SYSTEM ERROR:\n${state.cause.localizedMessage}",
                        color = AlertRed,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { scope.launch { repository.loadInitialData() } },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = DarkBackground)
                    ) {
                        Text("Retry Last Save")
                    }
                }
            }
        }
        is InitializationState.Ready, is InitializationState.RecoveredFromCorruption -> {
            val startDestination = if (snapshot.progress.tutorialCompleted) Routes.HOME else Routes.INTRO
            ActualNavHost(
                navController = navController,
                repository = repository,
                snapshot = snapshot,
                startDestination = startDestination
            )
        }
    }
}

@Composable
private fun ActualNavHost(
    navController: NavHostController,
    repository: ProgressRepository,
    snapshot: ProgressSnapshot,
    startDestination: String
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
        startDestination = startDestination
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
                repository = repository,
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
            
            LaunchedEffect(conversationId, snapshot.pendingMessages) {
                if (conversationId == "UNKNOWN" && snapshot.pendingMessages.isNotEmpty()) {
                    val head = snapshot.pendingMessages.first()
                    repository.acknowledgeMessage(head)
                }
            }

            val hasPostP1Message = snapshot.progress.firstRecordViewed || snapshot.progress.p1Completed
            val hasPostP2Message = snapshot.progress.secondRecordViewed || snapshot.progress.p2Completed
            val hasPostP3Message = snapshot.progress.thirdRecordViewed || snapshot.progress.p3Completed

            MessagesScreen(
                initialConversationId = conversationId,
                hasUnreadMessage = firstMessage.hasUnreadMessage || snapshot.pendingMessages.isNotEmpty(),
                arrivalTimeMillis = firstMessage.arrivedAtMillis ?: 0L,
                hasPostP1Message = hasPostP1Message,
                hasPostP2Message = hasPostP2Message,
                hasPostP3Message = hasPostP3Message,
                onFirstMessageRead = {
                    firstMessage = firstMessage.read()
                },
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
            val isP1Unlocked = snapshot.progress.tutorialCompleted && firstMessage.isRead
            val hasPostP1Message = snapshot.progress.firstRecordViewed || snapshot.progress.p1Completed
            val hasPostP2Message = snapshot.progress.secondRecordViewed || snapshot.progress.p2Completed
            val hasPostP3Message = snapshot.progress.thirdRecordViewed || snapshot.progress.p3Completed
            val notificationPreview = when {
                snapshot.pendingMessages.contains(MessageId.THIRD_UNKNOWN_MESSAGE) || hasPostP3Message ->
                    "The photos in the gallery... they hold the remembrance of what happened before isolation."
                snapshot.pendingMessages.contains(MessageId.SECOND_UNKNOWN_MESSAGE) || hasPostP2Message ->
                    "Check the recordings in the voice recorder app. There is an unplayed transmission wave file."
                snapshot.pendingMessages.contains(MessageId.FIRST_UNKNOWN_MESSAGE) || hasPostP1Message ->
                    "The signal alignment protocol verified the operator interface. Check the recovered work files."
                else -> "Is anyone there? I can't control anything except messages."
            }

            FirstContactScreen(
                showNotification = firstMessage.showBanner || snapshot.pendingMessages.isNotEmpty(),
                notificationPreview = notificationPreview,
                hasUnreadMessage = firstMessage.hasUnreadMessage || snapshot.pendingMessages.isNotEmpty(),
                isP1Unlocked = isP1Unlocked,
                p1Completed = snapshot.progress.p1Completed,
                p2Completed = snapshot.progress.p2Completed,
                p3Completed = snapshot.progress.p3Completed,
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
                        firstMessage = firstMessage.arrive(System.currentTimeMillis()).dismissBanner()
                        navController.navigate(Routes.MESSAGES) { launchSingleTop = true }
                    }
                },
                onOpenRecorder = {
                    safeNavigate {
                        navController.navigate(Routes.RECORDER) { launchSingleTop = true }
                    }
                },
                onOpenGallery = {
                    safeNavigate {
                        navController.navigate(Routes.GALLERY) { launchSingleTop = true }
                    }
                },
                onOpenP1Puzzle = {
                    val progress = snapshot.progress
                    val canAccessP1 = progress.tutorialCompleted && firstMessage.isRead && WipAccessRules.canAccessPuzzle(progress, PuzzleId.P1_TILT)

                    safeNavigate {
                        if (canAccessP1) {
                            navController.navigate(Routes.PUZZLE_P1) { launchSingleTop = true }
                        }
                    }
                }
            )
        }

        composable(Routes.PUZZLE_P1) {
            val canAccess = snapshot.progress.tutorialCompleted && firstMessage.isRead && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P1_TILT)
            if (canAccess) {
                P1PuzzleScreen(
                    repository = repository,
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
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(Routes.PUZZLE_P2) {
            val canAccess = snapshot.progress.p1Completed && snapshot.progress.firstRecordViewed && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P2_MORSE)
            if (canAccess) {
                P2PuzzleScreen(
                    repository = repository,
                    onAbort = {
                        safeNavigate {
                            navController.popBackStack()
                        }
                    },
                    onPuzzleSuccess = { _ ->
                        safeNavigate {
                            navController.navigate(Routes.RECORDER) {
                                popUpTo(Routes.PUZZLE_P2) { inclusive = true }
                            }
                        }
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(Routes.PUZZLE_P3) {
            val canAccess = snapshot.progress.p2Completed && snapshot.progress.secondRecordViewed && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P3_DARKROOM)
            if (canAccess) {
                P3PuzzleScreen(
                    repository = repository,
                    onAbort = {
                        safeNavigate {
                            navController.popBackStack()
                        }
                    },
                    onPuzzleSuccess = { recordId ->
                        safeNavigate {
                            navController.navigate(Routes.recordDetail("CR-9093-C")) {
                                popUpTo(Routes.PUZZLE_P3) { inclusive = true }
                            }
                        }
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(Routes.RECORDER) {
            val isP2Completed = snapshot.progress.p2Completed
            RecorderListScreen(
                isP2Completed = isP2Completed,
                onSelectRecording = { recordingId ->
                    safeNavigate { navController.navigate(Routes.recorderDetail(recordingId)) }
                },
                onOpenPuzzleP2 = {
                    val canAccessP2 = snapshot.progress.p1Completed && snapshot.progress.firstRecordViewed && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P2_MORSE)
                    safeNavigate {
                        if (canAccessP2) {
                            navController.navigate(Routes.PUZZLE_P2) { launchSingleTop = true }
                        }
                    }
                },
                onNavigateToHome = ::returnHome
            )
        }

        composable(
            route = Routes.RECORDER_DETAIL,
            arguments = listOf(navArgument("recordingId") { type = NavType.StringType })
        ) { backStackEntry ->
            val recordingId = backStackEntry.arguments?.getString("recordingId") ?: "rec_01"
            val isP2Completed = snapshot.progress.p2Completed
            if (isP2Completed) {
                RecorderDetailScreen(
                    repository = repository,
                    recordingId = recordingId,
                    onBack = { safeNavigate { navController.popBackStack() } },
                    onNavigateToHome = ::returnHome
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(Routes.GALLERY) {
            val isP3Completed = snapshot.progress.p3Completed
            GalleryListScreen(
                isP3Completed = isP3Completed,
                onSelectPhoto = { photoId ->
                    safeNavigate { navController.navigate(Routes.galleryDetail(photoId)) }
                },
                onOpenPuzzleP3 = {
                    val canAccessP3 = snapshot.progress.p2Completed && snapshot.progress.secondRecordViewed && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P3_DARKROOM)
                    safeNavigate {
                        if (canAccessP3) {
                            navController.navigate(Routes.PUZZLE_P3) { launchSingleTop = true }
                        }
                    }
                },
                onNavigateToHome = ::returnHome
            )
        }

        composable(
            route = Routes.GALLERY_DETAIL,
            arguments = listOf(navArgument("photoId") { type = NavType.StringType })
        ) { backStackEntry ->
            val photoId = backStackEntry.arguments?.getString("photoId") ?: "photo_01"
            val isP3Completed = snapshot.progress.p3Completed
            if (isP3Completed) {
                GalleryDetailScreen(
                    photoId = photoId,
                    isP3Completed = isP3Completed,
                    onBack = { safeNavigate { navController.popBackStack() } },
                    onNavigateToHome = ::returnHome
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(
            route = Routes.RECORD_DETAIL,
            arguments = listOf(navArgument("recordId") { type = NavType.StringType })
        ) { backStackEntry ->
            val recordId = backStackEntry.arguments?.getString("recordId") ?: "CR-9092-B"
            val canAccess = when (recordId) {
                "CR-9093-C" -> WipAccessRules.canAccessRecord(snapshot.progress, RecordId.THIRD_WORKSHOP_RECORD)
                else -> WipAccessRules.canAccessRecord(snapshot.progress, RecordId.FIRST_WORKSHOP_RECORD)
            }
            if (canAccess && (recordId == "CR-9092-B" || recordId == "CR-9093-C")) {
                RecordDetailScreen(
                    repository = repository,
                    recordId = recordId,
                    onClose = {
                        safeNavigate {
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        }
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }
    }
}
