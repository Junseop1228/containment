package com.example.containment.navigation

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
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
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.story.CurrentRun
import com.example.containment.save.FinalOperationRequest
import com.example.containment.story.EndingId
import com.example.containment.story.FinalProgressAccess
import com.example.containment.story.FinalProgressRules
import com.example.containment.ui.screens.EndingCollectionScreen
import com.example.containment.ui.screens.EndingDetailScreen
import com.example.containment.ui.screens.EndingResultScreen
import com.example.containment.ui.screens.FinalChoiceScreen
import com.example.containment.ui.screens.FinalChoiceUiStatus
import com.example.containment.ui.screens.FinalOperationScreen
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
import com.example.containment.ui.screens.FirstContactScreen
import com.example.containment.ui.screens.FirstMessageUiState
import com.example.containment.ui.screens.IntroScreen
import com.example.containment.ui.screens.LobbyScreen
import com.example.containment.ui.screens.savedProgressSnapshot
import com.example.containment.ui.screens.MessageDisplayStateHolder
import com.example.containment.ui.screens.ProgressActionStatus
import com.example.containment.ui.screens.MessagesScreen
import com.example.containment.ui.screens.RecordDetailScreen
import com.example.containment.ui.screens.ResetErrorScreen
import com.example.containment.ui.screens.SaveCheckStatus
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
import com.example.containment.save.FirestoreGameBackupRemote
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

object AppContainer {
    private var localSaves: AccountLocalSaves? = null

    @Synchronized
    fun localSaves(context: Context): AccountLocalSaves =
        localSaves ?: context.applicationContext.let { appContext ->
            createLocalSaves(File(appContext.filesDir, "datastore"), FirebaseApp.initializeApp(appContext))
        }.also { localSaves = it }

    internal fun createLocalSaves(directory: File, app: FirebaseApp?): AccountLocalSaves {
        if (app == null) return AccountLocalSaves(directory, authenticatedUid = { null })
        val auth = FirebaseAuth.getInstance(app)
        return AccountLocalSaves(
            directory,
            authenticatedUid = { auth.currentUser?.takeUnless { it.isAnonymous }?.uid },
            remote = FirestoreGameBackupRemote(FirebaseFirestore.getInstance(app), auth),
        )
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
    const val FINAL_CHOICE = "final_choice"
    const val FINAL_OPERATION = "final_operation"
    const val ENDING_RESULT = "ending_result/{runId}"
    const val ENDING_COLLECTION = "ending_collection"
    const val ENDING_DETAIL = "ending_detail/{endingId}"

    fun endingResult(runId: String) = "ending_result/${android.net.Uri.encode(runId)}"
    fun endingDetail(endingId: EndingId) = "ending_detail/${endingId.name}"

    fun messagesDetail(conversationId: String) = "messages?conversationId=$conversationId"
    fun recorderDetail(recordingId: String) = "recorder_detail/$recordingId"
    fun galleryDetail(photoId: String) = "gallery_detail/$photoId"
    fun recordDetail(recordId: String) = "record_detail/$recordId"
}

@Composable
fun AppNavigation(navController: NavHostController? = null) {
    AppNavigationWithFinalOperation(navController, observeFinalOperation = null)
}

internal typealias FinalOperationObserver = @Composable (FinalOperationRequest, () -> Unit) -> Unit

@Composable
internal fun AppNavigationWithFinalOperation(
    navController: NavHostController?,
    observeFinalOperation: FinalOperationObserver?,
) {
    val context = LocalContext.current
    val viewModel: TitleLobbyViewModel = viewModel()
    val saves = remember { AppContainer.localSaves(context) }
    val saveState by saves.state.collectAsState()
    val uiState by viewModel.state.collectAsState()
    val userProfileStore = remember { FirebaseUserProfileStore() }
    val googleAuth = remember(context.applicationContext) {
        FirebaseGoogleAuthSession.create(context.applicationContext)
    }
    LaunchedEffect(googleAuth) {
        viewModel.connectLocalSaves(saves, googleAuth)
        viewModel.restoreGoogleSession(googleAuth, userProfileStore)
    }

    val ready = (saveState as? AccountSaveState.Ready)?.takeIf(viewModel::isCurrent)
    key(ready) {
        ActualNavHost(
            navController = navController ?: rememberNavController(),
            ready = ready,
            saves = saves,
            observeFinalOperation = observeFinalOperation,
            saveState = saveState,
            viewModel = viewModel,
            googleAuth = googleAuth,
            userProfileStore = userProfileStore,
            authenticated = uiState.isAuthenticated,
        )
    }
}

@Composable
private fun ActualNavHost(
    navController: NavHostController,
    ready: AccountSaveState.Ready?,
    saves: AccountLocalSaves,
    observeFinalOperation: FinalOperationObserver?,
    saveState: AccountSaveState,
    viewModel: TitleLobbyViewModel,
    googleAuth: FirebaseGoogleAuthSession,
    userProfileStore: FirebaseUserProfileStore,
    authenticated: Boolean,
) {
    val context = LocalContext.current
    val repository = ready?.repository
    val runProgress = repository?.runProgress?.collectAsState()?.value
    val saveStatus = repository?.saveStatus?.collectAsState()?.value
    val pendingSave = repository?.pendingSave?.collectAsState()?.value
    val initializationState = repository?.initializationState?.collectAsState()?.value
    val runId = runProgress?.currentFacts?.runId
    val finalFlow = remember(ready, runId) {
        if (ready != null && runId != null) {
            FinalOperationFlow(saves, ready, runId) { viewModel.isCurrent(ready) }
        } else null
    }
    val introMessageRead = runProgress?.currentFacts?.introMessageRead == true
    var snapshot by remember(runId) { mutableStateOf(ProgressSnapshot()) }
    LaunchedEffect(runProgress, saveStatus, pendingSave) {
        repository?.let { savedProgressSnapshot(it) }?.let { snapshot = it }
    }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val defaultState = remember { mutableStateOf(Lifecycle.State.INITIALIZED) }
    val entryLifecycleState by (currentBackStackEntry?.lifecycle?.currentStateAsState() ?: defaultState)

    val stateHolder = viewModel.stateHolder
    val uiState by viewModel.state.collectAsState()
    val userProfileStatus by viewModel.userProfileStatus.collectAsState()
    val currentSaveState by rememberUpdatedState(saveState)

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

    val saveCheckStatus by rememberUpdatedState(when {
        saveState == AccountSaveState.Conflict -> SaveCheckStatus.Error("This account already has a local save. Both saves were preserved.")
        saveState == AccountSaveState.Error -> SaveCheckStatus.Error("Could not prepare the local save.")
        initializationState is InitializationState.Error -> SaveCheckStatus.Error("Could not validate the local save.")
        ready == null && saveState !is AccountSaveState.ConsentRequired -> SaveCheckStatus.Loading
        runProgress?.current is CurrentRun.Completed -> SaveCheckStatus.Completed
        runProgress != null && (runProgress.lastStart != null || runProgress.revision > 0 ||
            runProgress.completedRuns.isNotEmpty() || runProgress.currentFacts.wip.progress.tutorialCompleted) ->
            SaveCheckStatus.HasSave(hasCompletedTutorial = runProgress.currentFacts.wip.progress.tutorialCompleted)
        else -> SaveCheckStatus.NoSave
    })

    LaunchedEffect(saveCheckStatus) {
        stateHolder.updateSaveCheckStatus(saveCheckStatus)
    }

    fun safeNavigate(action: () -> Unit): Boolean {
        if (lifecycleOwner.lifecycle.currentState == Lifecycle.State.RESUMED &&
            navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED
        ) {
            val run = repository?.runProgress?.value
            if (repository != null && run != null && repository.pendingSave.value == null && repository.saveStatus.value is SaveStatus.Saved &&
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
                if (navController.currentDestination?.route == targetRoute) return@consumePendingNavigation true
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

    fun returnToLobby() {
        safeNavigate {
            if (!navController.popBackStack(Routes.LOBBY, inclusive = false)) {
                navController.navigate(Routes.LOBBY) {
                    popUpTo(navController.graph.id) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    fun returnHome() {
        if (ready == null || !viewModel.isCurrent(ready)) return
        safeNavigate { navController.popBackStack(Routes.HOME, inclusive = false) }
    }

    val startDestination = remember { if (authenticated) Routes.LOBBY else Routes.TITLE_SIGN_IN }
    LaunchedEffect(currentBackStackEntry, lifecycleState, entryLifecycleState, uiState.isAuthenticated) {
        val route = currentBackStackEntry?.destination?.route ?: return@LaunchedEffect
        if (ready == null && route !in setOf(Routes.LOBBY, Routes.TITLE_SIGN_IN)) {
            safeNavigate {
                navController.navigate(if (uiState.isAuthenticated) Routes.LOBBY else Routes.TITLE_SIGN_IN) {
                    popUpTo(navController.graph.id) { inclusive = false }
                }
            }
        }
    }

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
                gameActionsEnabled = ready != null && uiState.canUseLocalSave && viewModel.isCurrent(ready),
                guestConsentRequired = currentSaveState is AccountSaveState.ConsentRequired,
                onImportGuest = { viewModel.prepareLocalSave(currentSaveState, consent = true) },
                userProfileStatus = userProfileStatus,
                onRetryUserProfile = viewModel::retryUserProfile,
                showOverwriteDialog = uiState.showOverwriteDialog,
                onNewGameClicked = {
                    if (ready != null && viewModel.isCurrent(ready)) {
                        stateHolder.onNewGameClicked()
                        if (saveCheckStatus is SaveCheckStatus.NoSave) viewModel.startLocalGame(ready, false)
                    }
                },
                onContinueClicked = { if (ready != null) viewModel.continueLocalGame(ready) },
                onSignOutRequested = {
                    viewModel.requestGoogleSignOut(googleAuth)
                },
                onRetrySaveCheck = { viewModel.prepareLocalSave(currentSaveState) },
                onDismissOverwriteDialog = viewModel::onDismissOverwriteDialog,
                onConfirmNewGame = { if (ready != null) viewModel.startLocalGame(ready, true) },
                onRetryAction = {
                    viewModel.onRetryAction()
                },
                onOpenEndingCollection = if (ready != null && viewModel.isCurrent(ready)) {
                    {
                        if (viewModel.isCurrent(ready)) {
                            safeNavigate { navController.navigate(Routes.ENDING_COLLECTION) { launchSingleTop = true } }
                        }
                    }
                } else null,
            )
        }

        composable(Routes.INTRO) {
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val conversationId = backStackEntry.arguments?.getString("conversationId")
            
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val displayState = remember(screenRunId) { MessageDisplayStateHolder(repository, screenRunId) }
            val displayStatus by displayState.status.collectAsState()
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
                onNavigateToHome = ::returnHome
            )
        }

        composable(Routes.HOME) { homeEntry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            LaunchedEffect(homeEntry) {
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
                onOpenFinalChoice = if (runProgress?.let(FinalProgressRules::status) == FinalProgressAccess.Available) {
                    { safeNavigate { navController.navigate(Routes.FINAL_CHOICE) { launchSingleTop = true } } }
                } else null,
            )
        }

        composable(Routes.PUZZLE_P1) {
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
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

        composable(Routes.FINAL_CHOICE) { entry ->
            val flow = finalFlow ?: return@composable
            val progress = runProgress ?: return@composable
            val busy = flow.status == FinalChoiceUiStatus.Executing
            BackHandler(enabled = busy) {}
            FinalChoiceScreen(
                status = flow.status,
                isPrerequisitesMet = FinalProgressRules.status(progress) == FinalProgressAccess.Available,
                isAlreadyCompleted = progress.current is CurrentRun.Completed,
                onSelectDirection = { choice ->
                    scope.launch {
                        if (navController.currentBackStackEntry === entry) flow.prepare(choice)
                    }
                },
                onNavigateBack = {
                    if (!busy) {
                        flow.cancel()
                        returnHome()
                    }
                },
            )
            LaunchedEffect(flow.request, entryLifecycleState, lifecycleState) {
                if (flow.request != null && viewModel.isCurrent(ready) &&
                    navController.currentBackStackEntry === entry
                ) {
                    safeNavigate { navController.navigate(Routes.FINAL_OPERATION) { launchSingleTop = true } }
                }
            }
        }

        composable(Routes.FINAL_OPERATION) { entry ->
            val flow = finalFlow
            val request = flow?.request
            if (flow == null || request == null) {
                LaunchedEffect(entryLifecycleState, lifecycleState) {
                    if (navController.currentBackStackEntry === entry) {
                        safeNavigate { navController.popBackStack() }
                    }
                }
                return@composable
            }

            fun confirmVerifiedOperation() {
                scope.launch {
                    if (navController.currentBackStackEntry === entry) {
                        flow.confirm(request, System.currentTimeMillis())
                    }
                }
            }

            // C observes the real operation with this request and calls back on verified success.
            if (flow.result == null && flow.status == FinalChoiceUiStatus.Idle) {
                key(request) { observeFinalOperation?.invoke(request, ::confirmVerifiedOperation) }
            }
            LaunchedEffect(flow.result, entryLifecycleState, lifecycleState) {
                flow.deliver { completed ->
                    if (navController.currentBackStackEntry !== entry) false
                    else safeNavigate {
                        navController.navigate(Routes.endingResult(completed.facts.runId)) {
                            popUpTo(Routes.HOME) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }
            FinalOperationScreen(
                choice = request.choice,
                status = flow.status,
                onRetrySave = if (flow.status is FinalChoiceUiStatus.Failed) ::confirmVerifiedOperation else null,
                onCancel = {
                    if (flow.status != FinalChoiceUiStatus.Executing && flow.result == null) {
                        safeNavigate {
                            flow.cancel()
                            navController.popBackStack()
                        }
                    }
                },
            )
        }

        composable(
            route = Routes.ENDING_RESULT,
            arguments = listOf(navArgument("runId") { type = NavType.StringType }),
        ) { entry ->
            val resultRunId = entry.arguments?.getString("runId")
            val completed = runProgress?.takeIf { it.current == CurrentRun.Completed(resultRunId.orEmpty()) }
                ?.completedRuns?.get(resultRunId)
            if (completed == null || ready == null || !viewModel.isCurrent(ready)) {
                LaunchedEffect(entryLifecycleState, lifecycleState) { returnToLobby() }
                return@composable
            }
            EndingResultScreen(
                endingId = completed.ending,
                completedRun = completed,
                onViewMyEndings = { endingId ->
                    safeNavigate {
                        navController.navigate(Routes.ENDING_COLLECTION) {
                            popUpTo(Routes.ENDING_RESULT) { inclusive = true }
                        }
                        navController.navigate(Routes.endingDetail(endingId))
                    }
                },
                onBackToLobby = ::returnToLobby,
            )
        }

        composable(Routes.ENDING_COLLECTION) {
            if (ready == null || !viewModel.isCurrent(ready)) return@composable
            EndingCollectionScreen(
                completedRuns = runProgress?.completedRuns.orEmpty(),
                onSelectDiscoveredEnding = { endingId ->
                    safeNavigate { navController.navigate(Routes.endingDetail(endingId)) }
                },
                onBackToLobby = ::returnToLobby,
            )
        }

        composable(
            route = Routes.ENDING_DETAIL,
            arguments = listOf(navArgument("endingId") { type = NavType.StringType }),
        ) { entry ->
            if (ready == null || !viewModel.isCurrent(ready)) return@composable
            val endingId = EndingId.entries.firstOrNull { it.name == entry.arguments?.getString("endingId") }
            if (endingId != null && runProgress?.completedRuns?.values?.any { it.ending == endingId } == true) {
                EndingDetailScreen(
                    endingId = endingId,
                    onBackToCollection = { safeNavigate { navController.popBackStack() } },
                )
            } else {
                LaunchedEffect(entryLifecycleState, lifecycleState) {
                    safeNavigate { navController.popBackStack() }
                }
            }
        }
    }
}
