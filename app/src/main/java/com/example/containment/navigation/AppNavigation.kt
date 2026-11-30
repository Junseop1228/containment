package com.example.containment.navigation

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.containment.BuildConfig
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.ui.auth.FirebaseGoogleAuthSession
import com.example.containment.ui.auth.FirebaseUserProfileStore
import com.example.containment.ui.auth.GoogleTokenResult
import com.example.containment.story.InitializationState
import com.example.containment.story.MessageId
import com.example.containment.story.SaveStatus
import com.example.containment.story.ProgressRepository
import com.example.containment.story.ProgressSnapshot
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.WipAccessRules
import androidx.lifecycle.ViewModelProvider
import com.example.containment.ui.screens.FirstContactScreen
import com.example.containment.ui.screens.FirstMessageUiState
import com.example.containment.ui.screens.HomeWeatherUiState
import com.example.containment.ui.screens.HomeWeatherViewModel
import com.example.containment.ui.screens.IntroScreen
import com.example.containment.weather.AndroidNetworkStatusChecker
import com.example.containment.weather.HttpUrlConnectionTransport
import com.example.containment.weather.WeatherClient
import com.example.containment.ui.screens.LobbyScreen
import com.example.containment.ui.screens.savedProgressSnapshot
import com.example.containment.ui.screens.MessageDisplayStateHolder
import com.example.containment.ui.screens.ChatChoiceStateHolder
import com.example.containment.ui.screens.ProgressActionStatus
import com.example.containment.ui.screens.MessagesScreen
import com.example.containment.ui.screens.RecordDetailScreen
import com.example.containment.ui.screens.ResetErrorScreen
import com.example.containment.ui.screens.SaveCheckStatus
import com.example.containment.ui.screens.TitleLobbyStateHolder
import com.example.containment.ui.screens.TitleLobbyViewModel
import com.example.containment.ui.screens.TitleSignInScreen
import com.example.containment.ui.screens.TutorialScreen
import com.example.containment.ui.screens.apps.GalleryDetailScreen
import com.example.containment.ui.screens.apps.GalleryListScreen
import com.example.containment.ui.screens.apps.RecorderDetailScreen
import com.example.containment.ui.screens.apps.RecorderListScreen
import com.example.containment.ui.screens.puzzles.P1PuzzleScreen
import com.example.containment.ui.screens.puzzles.P2PuzzleScreen
import com.example.containment.ui.screens.puzzles.P3PuzzleScreen
import com.example.containment.ui.screens.tasks.LocationTaskScreen
import com.example.containment.ui.screens.tasks.LocationTaskViewModel
import com.example.containment.ui.screens.tasks.WeatherTaskScreen
import com.example.containment.ui.screens.tasks.WeatherTaskViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import com.example.containment.story.CurrentRun
import com.example.containment.story.EndingId
import com.example.containment.story.FinalChoice
import com.example.containment.ui.screens.EndingCollectionScreen
import com.example.containment.ui.screens.EndingDetailScreen
import com.example.containment.ui.screens.EndingResultScreen
import com.example.containment.ui.screens.FinalChoiceScreen
import com.example.containment.ui.screens.FinalChoiceStateHolder
import com.example.containment.ui.screens.FinalOperationScreen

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
    const val TITLE_SIGN_IN = "title_sign_in"
    const val LOBBY = "lobby"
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
    const val TASK_LOCATION = "task/location"
    const val TASK_WEATHER = "task/weather"
    const val FINAL_CHOICE = "final_choice"
    const val FINAL_OPERATION = "final_operation/{choice}"
    const val ENDING_RESULT = "ending_result"
    const val ENDING_COLLECTION = "ending_collection"
    const val ENDING_DETAIL = "ending_detail/{endingId}"

    fun messagesDetail(conversationId: String) = "messages?conversationId=$conversationId"
    fun recorderDetail(recordingId: String) = "recorder_detail/$recordingId"
    fun galleryDetail(photoId: String) = "gallery_detail/$photoId"
    fun recordDetail(recordId: String) = "record_detail/$recordId"
    fun finalOperation(choice: FinalChoice) = "final_operation/${choice.name}"
    fun endingDetail(endingId: EndingId) = "ending_detail/${endingId.name}"
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val repository = remember { AppContainer.getRepository(context) }
    val initializationState by repository.initializationState.collectAsState()

    LaunchedEffect(Unit) {
        repository.loadInitialData()
    }

    ActualNavHost(
        navController = navController,
        repository = repository,
        initializationState = initializationState
    )
}

@Composable
private fun ActualNavHost(
    navController: NavHostController,
    repository: ProgressRepository,
    initializationState: InitializationState
) {
    val context = LocalContext.current
    val runProgress by repository.runProgress.collectAsState()
    val saveStatus by repository.saveStatus.collectAsState()
    val pendingSave by repository.pendingSave.collectAsState()
    val runId = runProgress?.currentFacts?.runId
    val introMessageRead = runProgress?.currentFacts?.introMessageRead == true
    var snapshot by remember(runId) { mutableStateOf(ProgressSnapshot()) }
    LaunchedEffect(runProgress, saveStatus, pendingSave) {
        savedProgressSnapshot(repository)?.let { snapshot = it }
    }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val defaultState = remember { mutableStateOf(Lifecycle.State.INITIALIZED) }
    val entryLifecycleState by (currentBackStackEntry?.lifecycle?.currentStateAsState() ?: defaultState)

    val viewModel: TitleLobbyViewModel = viewModel()
    val stateHolder: TitleLobbyStateHolder = viewModel.stateHolder
    val uiState by viewModel.state.collectAsState()
    val userProfileStatus by viewModel.userProfileStatus.collectAsState()
    val userProfileStore = remember { FirebaseUserProfileStore() }
    val googleAuth = remember(context.applicationContext) {
        FirebaseGoogleAuthSession.create(context.applicationContext)
    }
    LaunchedEffect(googleAuth) {
        viewModel.restoreGoogleSession(googleAuth, userProfileStore)
    }

    var firstMessage by rememberSaveable(
        runId,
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

    LaunchedEffect(uiState.pendingSessionReset) {
        if (uiState.pendingSessionReset) {
            viewModel.consumePendingSessionReset()
            firstMessage = FirstMessageUiState()
        }
    }

    LaunchedEffect(runId, introMessageRead, firstMessage.arrivedAtMillis) {
        firstMessage = firstMessage.copy(
            isRead = introMessageRead,
            bannerDismissed = introMessageRead || firstMessage.bannerDismissed,
        )
    }

    val hasSavedProgress = snapshot.progress.tutorialCompleted ||
        snapshot.progress.p1Completed ||
        snapshot.progress.p2Completed ||
        snapshot.progress.p3Completed ||
        snapshot.progress.firstRecordViewed

    val saveCheckStatus: SaveCheckStatus = when (initializationState) {
        is InitializationState.Loading -> SaveCheckStatus.Loading
        is InitializationState.Error -> SaveCheckStatus.Error(
            initializationState.cause.localizedMessage ?: "Failed to read save"
        )
        is InitializationState.Ready, is InitializationState.RecoveredFromCorruption -> {
            if (hasSavedProgress) {
                SaveCheckStatus.HasSave(hasCompletedTutorial = snapshot.progress.tutorialCompleted)
            } else {
                SaveCheckStatus.NoSave
            }
        }
    }

    LaunchedEffect(saveCheckStatus) {
        stateHolder.updateSaveCheckStatus(saveCheckStatus)
    }

    fun safeNavigate(action: () -> Unit): Boolean {
        if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
            val run = repository.runProgress.value
            if (run != null && repository.pendingSave.value == null && repository.saveStatus.value is SaveStatus.Saved &&
                repository.runProgress.value === run
            ) snapshot = run.currentFacts.wip
            action()
            return true
        }
        return false
    }

    // Lifecycle-aware pending navigation consumption observing destination readiness
    LaunchedEffect(lifecycleState, entryLifecycleState, uiState.pendingNavigationRoute) {
        if (lifecycleState == Lifecycle.State.RESUMED && entryLifecycleState == Lifecycle.State.RESUMED) {
            viewModel.consumePendingNavigation { targetRoute ->
                safeNavigate {
                    val popTarget = when (targetRoute) {
                        Routes.INTRO -> Routes.LOBBY
                        Routes.LOBBY -> Routes.TITLE_SIGN_IN
                        Routes.TITLE_SIGN_IN -> Routes.LOBBY
                        else -> Routes.LOBBY
                    }
                    navController.navigate(targetRoute) {
                        popUpTo(popTarget) { inclusive = true }
                    }
                }
            }
        }
    }

    fun returnHome() {
        safeNavigate { navController.popBackStack(Routes.HOME, inclusive = false) }
    }

    val startDestination = if (uiState.isAuthenticated) Routes.LOBBY else Routes.TITLE_SIGN_IN

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.TITLE_SIGN_IN) {
            TitleSignInScreen(
                status = uiState.signInStatus,
                onSignInRequested = {
                    viewModel.requestGoogleSignIn(googleAuth, userProfileStore) { complete ->
                        scope.launch {
                            try {
                                complete(googleAuth.requestToken(context))
                            } catch (error: CancellationException) {
                                complete(GoogleTokenResult.Canceled)
                                throw error
                            } catch (_: Exception) {
                                complete(
                                    GoogleTokenResult.Error(
                                        context.getString(com.example.containment.R.string.google_auth_failed),
                                    ),
                                )
                            }
                        }
                    }
                },
                onDevSimulateSignIn = {
                    viewModel.simulateDevSignIn()
                }
            )
        }

        composable(Routes.LOBBY) {
            LobbyScreen(
                user = uiState.authUser,
                saveCheckStatus = saveCheckStatus,
                actionStatus = uiState.actionStatus,
                gameActionsEnabled = uiState.canUseLocalSave,
                userProfileStatus = userProfileStatus,
                onRetryUserProfile = viewModel::retryUserProfile,
                showOverwriteDialog = uiState.showOverwriteDialog,
                showResetRecoveryDialog = uiState.showResetRecoveryDialog,
                onNewGameClicked = {
                    viewModel.onNewGameClicked()
                    if (uiState.canUseLocalSave && !uiState.showOverwriteDialog && saveCheckStatus !is SaveCheckStatus.HasSave) {
                        viewModel.performNewGameReset(
                            repository = repository,
                            isOverwriting = false
                        )
                    }
                },
                onContinueClicked = {
                    if (uiState.canUseLocalSave && saveCheckStatus is SaveCheckStatus.HasSave) {
                        viewModel.performContinueRestore(
                            restoreTrigger = null // Unbound in production; transitions to ActionFailed("Restore provider unlinked.")
                        )
                    }
                },
                onSignOutRequested = {
                    viewModel.requestGoogleSignOut(googleAuth)
                },
                onRetrySaveCheck = {
                    scope.launch { repository.loadInitialData() }
                },
                onShowResetRecoveryDialog = {
                    viewModel.onShowResetRecoveryDialog()
                },
                onDismissOverwriteDialog = {
                    viewModel.onDismissOverwriteDialog()
                },
                onConfirmNewGame = {
                    viewModel.performNewGameReset(
                        repository = repository,
                        isOverwriting = true
                    )
                },
                onDismissResetRecoveryDialog = {
                    viewModel.onDismissResetRecoveryDialog()
                },
                onConfirmResetRecovery = {
                    viewModel.performNewGameReset(
                        repository = repository,
                        isOverwriting = true
                    )
                },
                onRetryAction = {
                    viewModel.onRetryAction()
                },
                onOpenEndingCollection = {
                    safeNavigate { navController.navigate(Routes.ENDING_COLLECTION) }
                }
            )
        }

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
            
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val displayState = remember(screenRunId) { MessageDisplayStateHolder(repository, screenRunId) }
            val displayStatus by displayState.status.collectAsState()
            val choiceStateHolder = remember(screenRunId) { ChatChoiceStateHolder(repository, screenRunId) }

            fun confirmDisplayed(messageId: MessageId?) {
                scope.launch { displayState.confirm(messageId) }
            }

            val hasPostP1Message = snapshot.progress.firstRecordViewed
            val hasPostP2Message = snapshot.progress.secondRecordViewed
            val hasPostP3Message = snapshot.progress.thirdRecordViewed

            MessagesScreen(
                initialConversationId = conversationId,
                hasUnreadMessage = firstMessage.hasUnreadMessage || snapshot.pendingMessages.isNotEmpty(),
                arrivalTimeMillis = firstMessage.arrivedAtMillis ?: 0L,
                hasPostP1Message = hasPostP1Message,
                hasPostP2Message = hasPostP2Message,
                hasPostP3Message = hasPostP3Message,
                introMessageRead = introMessageRead,
                pendingMessageId = snapshot.pendingMessages.firstOrNull(),
                messageSaveError = (displayStatus as? ProgressActionStatus.Failed)?.message,
                messageSaveBusy = displayStatus is ProgressActionStatus.Saving,
                onRetryMessageSave = { scope.launch { displayState.retry() } },
                onMessageDisplayed = ::confirmDisplayed,
                onFirstMessageRead = {},
                onNavigateToHome = ::returnHome,
                runProgress = runProgress,
                chatChoiceStateHolder = choiceStateHolder
            )
        }

        composable(Routes.HOME) { homeEntry ->
            val context = LocalContext.current
            val weatherClient = remember(context) {
                WeatherClient(
                    networkStatusChecker = AndroidNetworkStatusChecker(context.applicationContext),
                    httpTransport = HttpUrlConnectionTransport()
                )
            }
            val weatherViewModel: HomeWeatherViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return HomeWeatherViewModel(weatherClient) as T
                    }
                }
            )
            val weatherState by weatherViewModel.state.collectAsState()

            LaunchedEffect(homeEntry) {
                weatherViewModel.fetchWeatherIfNeeded()
                homeEntry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    if (firstMessage.arrivedAtMillis == null) {
                        delay(300)
                        firstMessage = firstMessage.arrive(System.currentTimeMillis())
                    }
                }
            }
            val isP1Unlocked = snapshot.progress.p1Completed || (snapshot.progress.tutorialCompleted && introMessageRead)
            val hasPostP1Message = snapshot.progress.firstRecordViewed
            val hasPostP2Message = snapshot.progress.secondRecordViewed
            val hasPostP3Message = snapshot.progress.thirdRecordViewed
            val notificationPreview = when {
                snapshot.pendingMessages.contains(MessageId.THIRD_UNKNOWN_MESSAGE) || hasPostP3Message ->
                    "The photos in the gallery... they hold the remembrance of what happened before isolation."
                snapshot.pendingMessages.contains(MessageId.SECOND_UNKNOWN_MESSAGE) || hasPostP2Message ->
                    "The Morse signal transmission has been decrypted. Check the camera album in the gallery app."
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
                weatherState = weatherState,
                onRefreshWeather = weatherViewModel::fetchWeather,
                onOpenWeatherTask = { safeNavigate { navController.navigate(Routes.TASK_WEATHER) } },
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
                    val canAccessP1 = progress.p1Completed || (progress.tutorialCompleted && firstMessage.isRead && WipAccessRules.canAccessPuzzle(progress, PuzzleId.P1_TILT))

                    safeNavigate {
                        if (canAccessP1) {
                            navController.navigate(Routes.PUZZLE_P1) { launchSingleTop = true }
                        }
                    }
                },
                onOpenFinalChoice = {
                    safeNavigate {
                        navController.navigate(Routes.FINAL_CHOICE)
                    }
                }
            )
        }

        composable(Routes.PUZZLE_P1) {
            val canAccess = snapshot.progress.p1Completed || (snapshot.progress.tutorialCompleted && firstMessage.isRead && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P1_TILT))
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
                            if (!navController.popBackStack(Routes.RECORDER, inclusive = false)) {
                                navController.navigate(Routes.RECORDER) {
                                    popUpTo(Routes.PUZZLE_P2) { inclusive = true }
                                }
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

        composable(Routes.TASK_LOCATION) {
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val application = LocalContext.current.applicationContext as android.app.Application
            val viewModel: LocationTaskViewModel = viewModel(
                factory = LocationTaskViewModel.factory(application, repository, screenRunId)
            )
            val state by viewModel.state.collectAsState()

            LocationTaskScreen(
                state = state,
                onCheckClicked = { viewModel.stateHolder.check() },
                onPermissionResult = { fineGranted, coarseGranted, shouldShowRationale ->
                    viewModel.stateHolder.onPermissionResult(fineGranted, coarseGranted, shouldShowRationale)
                },
                onSettingsResolutionResult = { ok ->
                    viewModel.stateHolder.onSettingsResolutionResult(ok)
                },
                onReturnedFromSettings = { fineGranted, coarseGranted, locationEnabled ->
                    viewModel.stateHolder.onReturnedFromSettings(fineGranted, coarseGranted, locationEnabled)
                },
                onRetryRecordClicked = { viewModel.stateHolder.retryRecord() },
                onBackClicked = {
                    safeNavigate {
                        if (!navController.popBackStack()) {
                            navController.navigate(Routes.HOME) { launchSingleTop = true }
                        }
                    }
                }
            )
        }

        composable(Routes.TASK_WEATHER) {
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val application = LocalContext.current.applicationContext as android.app.Application
            val viewModel: WeatherTaskViewModel = viewModel(
                factory = WeatherTaskViewModel.factory(application, repository, screenRunId)
            )
            val state by viewModel.state.collectAsState()
            val dailyCheckStatus by viewModel.dailyCheckStatus.collectAsState()

            WeatherTaskScreen(
                state = state,
                dailyCheckStatus = dailyCheckStatus,
                onCheckClicked = { viewModel.stateHolder.check() },
                onRetryRecordClicked = { viewModel.stateHolder.retryRecord() },
                onUpdateDailyCheckStatus = { status -> viewModel.updateDailyCheckStatus(status) },
                onBackClicked = {
                    safeNavigate {
                        if (!navController.popBackStack()) {
                            navController.navigate(Routes.HOME) { launchSingleTop = true }
                        }
                    }
                }
            )
        }

        composable(Routes.FINAL_CHOICE) {
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val finalStateHolder = remember(screenRunId) { FinalChoiceStateHolder(repository, screenRunId) }
            val finalStatus by finalStateHolder.status.collectAsState()

            val currentRun = runProgress?.current
            val isAlreadyCompleted = currentRun is CurrentRun.Completed
            val isPrerequisitesMet = runProgress?.currentFacts?.evidence?.requiredProgressCompleted == true

            FinalChoiceScreen(
                status = finalStatus,
                isPrerequisitesMet = isPrerequisitesMet,
                isAlreadyCompleted = isAlreadyCompleted,
                onSelectDirection = { choice ->
                    finalStateHolder.selectTentativeChoice(choice)
                    safeNavigate {
                        navController.navigate(Routes.finalOperation(choice))
                    }
                },
                onNavigateBack = {
                    safeNavigate {
                        if (!navController.popBackStack()) {
                            navController.navigate(Routes.HOME) { launchSingleTop = true }
                        }
                    }
                }
            )
        }

        composable(
            route = Routes.FINAL_OPERATION,
            arguments = listOf(navArgument("choice") { type = NavType.StringType })
        ) { backStackEntry ->
            val choiceStr = backStackEntry.arguments?.getString("choice")
            val choice = runCatching { FinalChoice.valueOf(choiceStr.orEmpty()) }.getOrNull()

            if (choice != null) {
                val screenRunId = rememberSaveable { runId.orEmpty() }
                val finalStateHolder = remember(screenRunId) { FinalChoiceStateHolder(repository, screenRunId) }
                val finalStatus by finalStateHolder.status.collectAsState()

                FinalOperationScreen(
                    choice = choice,
                    status = finalStatus,
                    onOperationSuccess = {
                        scope.launch {
                            val success = finalStateHolder.completeChoiceOperation(choice)
                            if (success) {
                                safeNavigate {
                                    navController.navigate(Routes.ENDING_RESULT) {
                                        popUpTo(Routes.HOME) { inclusive = true }
                                    }
                                }
                            }
                        }
                    },
                    onDebugPreviewWithoutSave = {
                        safeNavigate {
                            navController.navigate(Routes.ENDING_RESULT)
                        }
                    },
                    onCancel = {
                        finalStateHolder.resetStatus()
                        safeNavigate {
                            if (!navController.popBackStack(Routes.FINAL_CHOICE, inclusive = false)) {
                                navController.navigate(Routes.FINAL_CHOICE) { launchSingleTop = true }
                            }
                        }
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    if (!navController.popBackStack(Routes.FINAL_CHOICE, inclusive = false)) {
                        navController.navigate(Routes.HOME) { launchSingleTop = true }
                    }
                }
            }
        }

        composable(Routes.ENDING_RESULT) {
            val currentRun = runProgress?.current
            val completedRun = if (currentRun is CurrentRun.Completed) {
                runProgress?.completedRuns?.get(currentRun.runId)
            } else {
                runProgress?.completedRuns?.get(runId.orEmpty())
            }

            val displayEndingId = completedRun?.ending ?: EndingId.CLEAN_SLATE

            EndingResultScreen(
                endingId = displayEndingId,
                completedRun = completedRun,
                isReplay = false,
                onViewMyEndings = { targetEndingId ->
                    safeNavigate {
                        navController.navigate(Routes.ENDING_COLLECTION) {
                            popUpTo(Routes.LOBBY) { inclusive = false }
                        }
                        navController.navigate(Routes.endingDetail(targetEndingId))
                    }
                },
                onBackToLobby = {
                    safeNavigate {
                        if (!navController.popBackStack(Routes.LOBBY, inclusive = false)) {
                            navController.navigate(Routes.LOBBY) { launchSingleTop = true }
                        }
                    }
                }
            )
        }

        composable(Routes.ENDING_COLLECTION) {
            val completedRuns = runProgress?.completedRuns ?: emptyMap()

            EndingCollectionScreen(
                completedRuns = completedRuns,
                onSelectDiscoveredEnding = { endingId ->
                    safeNavigate {
                        navController.navigate(Routes.endingDetail(endingId))
                    }
                },
                onBackToLobby = {
                    safeNavigate {
                        if (!navController.popBackStack(Routes.LOBBY, inclusive = false)) {
                            navController.navigate(Routes.LOBBY) { launchSingleTop = true }
                        }
                    }
                }
            )
        }

        composable(
            route = Routes.ENDING_DETAIL,
            arguments = listOf(navArgument("endingId") { type = NavType.StringType })
        ) { backStackEntry ->
            val endingStr = backStackEntry.arguments?.getString("endingId")
            val endingId = runCatching { EndingId.valueOf(endingStr.orEmpty()) }.getOrNull()
            val completedRuns = runProgress?.completedRuns ?: emptyMap()
            val isDiscovered = endingId != null && completedRuns.values.any { it.ending == endingId }

            if (endingId != null && (isDiscovered || BuildConfig.DEBUG)) {
                EndingDetailScreen(
                    endingId = endingId,
                    onBackToCollection = {
                        safeNavigate {
                            if (!navController.popBackStack(Routes.ENDING_COLLECTION, inclusive = false)) {
                                navController.navigate(Routes.ENDING_COLLECTION) { launchSingleTop = true }
                            }
                        }
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    if (!navController.popBackStack(Routes.ENDING_COLLECTION, inclusive = false)) {
                        navController.navigate(Routes.LOBBY) { launchSingleTop = true }
                    }
                }
            }
        }
    }
}
