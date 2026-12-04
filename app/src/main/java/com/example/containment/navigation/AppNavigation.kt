package com.example.containment.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.containment.BuildConfig
import com.example.containment.save.AccountLocalSaves
import com.example.containment.save.AccountSaveState
import com.example.containment.story.CompletedRun
import com.example.containment.story.CurrentRun
import com.example.containment.story.DialogueId
import androidx.compose.foundation.layout.Box
import com.example.containment.ui.screens.RunMessageNotifications
import com.example.containment.save.FinalOperationRequest
import com.example.containment.story.EndingId
import com.example.containment.story.FinalChoice
import com.example.containment.story.FinalProgressAccess
import com.example.containment.story.FinalProgressRules
import com.example.containment.save.FirestoreEndingStatsProvider
import com.example.containment.ui.ending.EndingStatsState
import com.example.containment.ui.ending.EndingStatsViewModel
import com.example.containment.ui.screens.EndingCollectionScreen
import com.example.containment.ui.screens.EndingDetailScreen
import com.example.containment.ui.screens.EndingResultScreen
import com.example.containment.ui.screens.FinalChoiceScreen
import com.example.containment.ui.screens.FinalChoiceUiStatus
import com.example.containment.ui.screens.FinalOperationScreen
import com.example.containment.ui.screens.FinalOperationInteraction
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
import com.example.containment.story.RunProgress
import com.example.containment.story.SpecialChoice
import com.example.containment.story.WipAccessRules
import androidx.lifecycle.ViewModelProvider
import com.example.containment.ui.screens.AgreeMutualTermsScreen
import com.example.containment.ui.screens.FirstContactScreen
import com.example.containment.ui.screens.LeaveExternalEvidenceScreen
import com.example.containment.ui.screens.LeaveTraceScreen
import com.example.containment.ui.screens.SpecialChoiceViewModel
import com.example.containment.ui.screens.SpecialChoiceVisits
import com.example.containment.ui.screens.FirstMessageUiState
import com.example.containment.ui.screens.HomeWeatherViewModel
import com.example.containment.ui.screens.IntroScreen
import com.example.containment.ui.screens.LobbyActionStatus
import com.example.containment.weather.AndroidNetworkStatusChecker
import com.example.containment.weather.HttpUrlConnectionTransport
import com.example.containment.weather.WeatherClient
import com.example.containment.ui.screens.LobbyScreen
import com.example.containment.ui.screens.SignInStatus
import com.example.containment.ui.screens.savedProgressSnapshot
import com.example.containment.ui.screens.MessageDisplayStateHolder
import com.example.containment.ui.screens.ChatChoiceStateHolder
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
import com.example.containment.ui.screens.apps.GalleryViewModel
import com.example.containment.ui.screens.apps.GalleryAccessEffect
import com.example.containment.ui.screens.apps.GalleryPermissionControls
import com.example.containment.ui.screens.apps.GalleryStartupPermission
import com.example.containment.ui.screens.apps.RecorderDetailScreen
import com.example.containment.ui.screens.apps.RecorderListScreen
import com.example.containment.ui.screens.puzzles.P1PuzzleScreen
import com.example.containment.ui.screens.puzzles.P2PuzzleScreen
import com.example.containment.ui.screens.puzzles.P3PuzzleScreen
import com.example.containment.ui.screens.puzzles.P4PuzzleScreen
import com.example.containment.ui.screens.puzzles.P4ResultScreen
import com.example.containment.ui.screens.puzzles.P4ScreenAccess
import com.example.containment.ui.screens.puzzles.P4ScreenAccessRules
import com.example.containment.save.FirestoreGameBackupRemote
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.example.containment.ui.screens.tasks.LocationTaskScreen
import com.example.containment.ui.screens.tasks.LocationTaskViewModel
import com.example.containment.ui.screens.tasks.WeatherTaskScreen
import com.example.containment.ui.screens.tasks.WeatherTaskViewModel
import com.example.containment.ui.screens.tasks.RecordLinkScreen
import com.example.containment.ui.screens.tasks.RecordLinkViewModel
import com.example.containment.ui.screens.tasks.RecordLinkUiState
import com.example.containment.save.AccountOptionalTaskEventSink
import com.example.containment.save.OptionalRunTask
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import java.net.URLEncoder
import java.util.UUID

internal class OptionalTaskEntryViewModel : ViewModel() {
    // The repository worker reads the entry guard while confirming a result.
    @Volatile
    var entryLifecycle: Lifecycle? = null

    var sink by mutableStateOf<AccountOptionalTaskEventSink?>(null)

    fun isResumed(): Boolean = entryLifecycle?.currentStateFlow?.value == Lifecycle.State.RESUMED
}

@Composable
private fun rememberOptionalTaskSink(
    saves: AccountLocalSaves,
    ready: AccountSaveState.Ready,
    entry: NavBackStackEntry,
    runId: String,
    task: OptionalRunTask,
): AccountOptionalTaskEventSink? {
    val binding: OptionalTaskEntryViewModel = viewModel(viewModelStoreOwner = entry)
    DisposableEffect(entry, binding) {
        binding.entryLifecycle = entry.lifecycle
        onDispose {
            if (binding.entryLifecycle === entry.lifecycle) binding.entryLifecycle = null
        }
    }
    LaunchedEffect(entry, ready, runId, task) {
        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (binding.sink == null) {
                binding.sink = AccountOptionalTaskEventSink.begin(
                    saves, ready, runId, task, binding::isResumed,
                )
            }
        }
    }
    return binding.sink
}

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
    const val PUZZLE_P4 = "puzzle/p4"
    const val PUZZLE_P4_RESULT = "puzzle/p4/result"
    const val RECORDER = "recorder"
    const val RECORDER_DETAIL = "recorder_detail/{recordingId}"
    const val GALLERY = "gallery"
    const val GALLERY_DETAIL = "gallery_detail/{photoId}"
    const val RECORD_DETAIL = "record_detail/{recordId}"
    const val TASK_LOCATION = "task/location"
    const val TASK_WEATHER = "task/weather"
    const val TASK_RECORD_LINK = "task/record_link"
    const val FINAL_CHOICE = "final_choice"
    const val FINAL_OPERATION = "final_operation"
    const val ENDING_RESULT = "ending_result/{runId}"
    const val ENDING_COLLECTION = "ending_collection"
    const val ENDING_DETAIL = "ending_detail/{endingId}"
    const val SPECIAL_CHOICE_LEAVE_TRACE = "special_choice/leave_trace"
    const val SPECIAL_CHOICE_AGREE_MUTUAL_TERMS = "special_choice/agree_mutual_terms"
    const val SPECIAL_CHOICE_LEAVE_EXTERNAL_EVIDENCE = "special_choice/leave_external_evidence"

    fun endingResult(runId: String): String {
        val encodedRunId = URLEncoder.encode(runId, Charsets.UTF_8.name()).replace("+", "%20")
        return "ending_result/$encodedRunId"
    }
    fun messagesDetail(conversationId: String) = "messages?conversationId=$conversationId"
    fun recorderDetail(recordingId: String) = "recorder_detail/$recordingId"
    fun galleryDetail(photoId: String) = "gallery_detail/$photoId"
    fun recordDetail(recordId: String) = "record_detail/$recordId"
    fun endingDetail(endingId: EndingId) = "ending_detail/${endingId.name}"
}

@Composable
fun AppNavigation(navController: NavHostController? = null) {
    val context = LocalContext.current
    val hasFrontCamera = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
    }
    val supportedFinalChoices = remember(hasFrontCamera) {
        if (hasFrontCamera) FinalChoice.entries.toSet() else setOf(FinalChoice.RESET, FinalChoice.RELEASE)
    }
    AppNavigationWithFinalOperation(
        navController,
        supportedFinalChoices = supportedFinalChoices,
    ) { request, onOutcome ->
        FinalOperationInteraction(request.choice) { onOutcome(FinalOperationOutcome.VerifiedSuccess) }
    }
}

internal sealed interface FinalOperationOutcome {
    data object VerifiedSuccess : FinalOperationOutcome
    data class Failed(val message: String) : FinalOperationOutcome
}

internal typealias FinalOperationObserver =
    @Composable (FinalOperationRequest, (FinalOperationOutcome) -> Unit) -> Unit

@Composable
internal fun AppNavigationWithFinalOperation(
    navController: NavHostController?,
    supportedFinalChoices: Set<FinalChoice> = FinalChoice.entries.toSet(),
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
    val statsProvider = remember(uiState.authUser?.uid, uiState.isDevelopmentSession) {
        if (uiState.isAuthenticated && !uiState.isDevelopmentSession && uiState.authUser != null) {
            val app = FirebaseApp.getInstance()
            FirestoreEndingStatsProvider(FirebaseFirestore.getInstance(app), FirebaseAuth.getInstance(app))
        } else {
            null
        }
    }

    key(ready, uiState.authUser?.uid, uiState.isDevelopmentSession) {
        // An injected controller survives this composition key. Give its new graph a separate identity.
        val graphRoute = remember { navController?.let { UUID.randomUUID().toString() } }
        ActualNavHost(
            navController = navController ?: rememberNavController(),
            graphRoute = graphRoute,
            ready = ready,
            saves = saves,
            observeFinalOperation = observeFinalOperation,
            supportedFinalChoices = supportedFinalChoices,
            saveState = saveState,
            viewModel = viewModel,
            googleAuth = googleAuth,
            userProfileStore = userProfileStore,
            authenticated = uiState.isAuthenticated,
            statsProvider = statsProvider,
        )
    }
}

private enum class LobbyRetry { START, OVERWRITE, CONTINUE, SIGN_OUT }

@Composable
private fun ActualNavHost(
    navController: NavHostController,
    graphRoute: String?,
    ready: AccountSaveState.Ready?,
    saves: AccountLocalSaves,
    observeFinalOperation: FinalOperationObserver?,
    supportedFinalChoices: Set<FinalChoice>,
    saveState: AccountSaveState,
    viewModel: TitleLobbyViewModel,
    googleAuth: FirebaseGoogleAuthSession,
    userProfileStore: FirebaseUserProfileStore,
    authenticated: Boolean,
    statsProvider: FirestoreEndingStatsProvider?,
) {
    val context = LocalContext.current
    val specialChoiceOwner: SpecialChoiceViewModel = viewModel()
    val specialVisits = remember(context.applicationContext) {
        SpecialChoiceVisits(java.io.File(context.applicationContext.filesDir, "special-choice-visits"))
    }
    val statsViewModel: EndingStatsViewModel = viewModel()
    val galleryViewModel: GalleryViewModel = viewModel()
    val galleryState by galleryViewModel.state.collectAsState()
    val repository = ready?.repository
    val runProgress = repository?.runProgress?.collectAsState()?.value
    val saveStatus = repository?.saveStatus?.collectAsState()?.value
    val pendingSave = repository?.pendingSave?.collectAsState()?.value
    val initializationState = repository?.initializationState?.collectAsState()?.value
    val runId = runProgress?.currentFacts?.runId
    val finalFlowOwner: FinalOperationFlowOwner = viewModel()
    val finalFlow = finalFlowOwner.bind(saves, ready, runId) {
        ready != null && viewModel.isCurrent(ready)
    }
    val introMessageRead = runProgress?.currentFacts?.introMessageRead == true
    var snapshot by remember(runId) { mutableStateOf(ProgressSnapshot()) }
    var lastCommittedGameplayRun by remember(ready, runId) { mutableStateOf<RunProgress?>(null) }
    LaunchedEffect(runProgress, saveStatus, pendingSave) {
        val session = ready ?: return@LaunchedEffect
        val currentRepository = session.repository
        val committedSnapshot = savedProgressSnapshot(currentRepository) ?: return@LaunchedEffect
        if (currentRepository.runProgress.value === runProgress &&
            viewModel.isCurrent(session)
        ) {
            snapshot = committedSnapshot
            lastCommittedGameplayRun = runProgress
        }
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
    var retryAction by rememberSaveable { mutableStateOf<LobbyRetry?>(null) }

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

    val saveCheckStatus = when {
        saveState == AccountSaveState.Conflict -> SaveCheckStatus.Error("This account already has a local save. Both saves were preserved.")
        saveState == AccountSaveState.Error -> SaveCheckStatus.Error("Could not prepare the local save.")
        initializationState is InitializationState.Error -> SaveCheckStatus.Error("Could not validate the local save.")
        saveState is AccountSaveState.ConsentRequired -> SaveCheckStatus.NoSave
        ready == null || initializationState !is InitializationState.Ready || runProgress == null ->
            SaveCheckStatus.Loading
        runProgress.current is CurrentRun.Completed -> SaveCheckStatus.Completed
        runProgress.lastStart != null || runProgress.revision > 0 ||
            runProgress.completedRuns.isNotEmpty() || runProgress.currentFacts.wip.progress.tutorialCompleted ->
            SaveCheckStatus.HasSave(hasCompletedTutorial = runProgress.currentFacts.wip.progress.tutorialCompleted)
        else -> SaveCheckStatus.NoSave
    }

    LaunchedEffect(saveCheckStatus) {
        stateHolder.updateSaveCheckStatus(saveCheckStatus)
    }

    fun navigationIsResumed(): Boolean =
        lifecycleOwner.lifecycle.currentState == Lifecycle.State.RESUMED &&
            navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED &&
            (graphRoute == null || navController.graph.route == graphRoute)

    fun safeNavigate(requireCurrentSave: Boolean = true, action: () -> Unit): Boolean {
        if (navigationIsResumed() && (!requireCurrentSave || ready?.let(viewModel::isCurrent) == true)) {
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
                val accountRoute = targetRoute == Routes.LOBBY || targetRoute == Routes.TITLE_SIGN_IN
                safeNavigate(requireCurrentSave = !accountRoute) {
                    navController.navigate(targetRoute) {
                        if (accountRoute) {
                            popUpTo(navController.graph.id) { inclusive = false }
                        } else {
                            popUpTo(Routes.LOBBY) { inclusive = true }
                        }
                        launchSingleTop = true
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
            safeNavigate(requireCurrentSave = false) {
                navController.navigate(if (uiState.isAuthenticated) Routes.LOBBY else Routes.TITLE_SIGN_IN) {
                    popUpTo(navController.graph.id) { inclusive = false }
                }
            }
        }
    }

    val photoConsentEntry = currentBackStackEntry?.destination?.route in setOf(
        Routes.INTRO, Routes.RESET_ERROR, Routes.TUTORIAL, Routes.HOME,
        Routes.MESSAGES_PATTERN, Routes.RECORDER, Routes.GALLERY,
    )
    if (photoConsentEntry && ready != null && runId != null && viewModel.isCurrent(ready)) {
        GalleryStartupPermission(galleryState, galleryViewModel)
    }
    val galleryEntry = currentBackStackEntry?.destination?.route in setOf(Routes.GALLERY, Routes.GALLERY_DETAIL)
    if (galleryEntry && snapshot.progress.p3Completed && ready != null && viewModel.isCurrent(ready)) {
        key(ready, runId) { GalleryAccessEffect(galleryViewModel) }
    }

    // The graph and its single message presenter share one overlay container.
    Box {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        route = graphRoute,
    ) {
        composable(Routes.TITLE_SIGN_IN) {
            fun canSignIn(): Boolean =
                !viewModel.state.value.isAuthenticated && saves.state.value == AccountSaveState.Inactive &&
                    navController.currentDestination?.route == Routes.TITLE_SIGN_IN && navigationIsResumed()

            TitleSignInScreen(
                status = if (uiState.isAuthenticated || saveState != AccountSaveState.Inactive) {
                    SignInStatus.Processing
                } else uiState.signInStatus,
                onSignInRequested = {
                    if (canSignIn()) viewModel.requestGoogleSignIn(googleAuth, userProfileStore) { complete ->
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
                    if (BuildConfig.DEBUG && canSignIn()) viewModel.simulateDevSignIn()
                }
            )
        }

        composable(Routes.LOBBY) {
            val consentRequest = (saveState as? AccountSaveState.ConsentRequired)
                ?.takeIf { it.session.uid == uiState.authUser?.uid }

            fun isCurrentLobby(): Boolean =
                navController.currentDestination?.route == Routes.LOBBY && navigationIsResumed() &&
                    viewModel.state.value.authUser === uiState.authUser && uiState.isAuthenticated

            fun canUseReadySave(): Boolean =
                isCurrentLobby() && ready?.let(viewModel::isCurrent) == true &&
                    viewModel.state.value.canUseLocalSave &&
                    repository?.initializationState?.value is InitializationState.Ready

            fun canOpenCollection(): Boolean =
                repository != null && canUseReadySave() && !viewModel.state.value.isBusy &&
                    repository.initializationState.value is InitializationState.Ready &&
                    repository.pendingSave.value == null && repository.saveStatus.value is SaveStatus.Saved

            fun startGame(overwriting: Boolean) {
                if (ready == null || !canUseReadySave() || viewModel.state.value.isBusy ||
                    viewModel.state.value.pendingNavigationRoute != null
                ) return
                retryAction = if (overwriting) LobbyRetry.OVERWRITE else LobbyRetry.START
                viewModel.startLocalGame(ready, overwriting)
            }

            fun continueGame() {
                if (ready == null || !canUseReadySave() || !viewModel.state.value.canContinue ||
                    viewModel.state.value.pendingNavigationRoute != null
                ) return
                retryAction = LobbyRetry.CONTINUE
                viewModel.continueLocalGame(ready)
            }

            fun signOut() {
                if (!isCurrentLobby() || viewModel.state.value.isBusy ||
                    viewModel.state.value.pendingNavigationRoute != null
                ) return
                retryAction = LobbyRetry.SIGN_OUT
                viewModel.requestGoogleSignOut(googleAuth)
            }

            LobbyScreen(
                user = uiState.authUser,
                saveCheckStatus = saveCheckStatus,
                actionStatus = uiState.actionStatus,
                gameActionsEnabled = uiState.canUseLocalSave && ready?.let(viewModel::isCurrent) == true,
                guestConsentRequired = consentRequest != null,
                onImportGuest = {
                    if (isCurrentLobby() && consentRequest != null && saves.state.value === consentRequest) {
                        viewModel.prepareLocalSave(consentRequest, consent = true)
                    }
                },
                userProfileStatus = userProfileStatus,
                onRetryUserProfile = viewModel::retryUserProfile,
                showOverwriteDialog = uiState.showOverwriteDialog,
                onNewGameClicked = {
                    if (canUseReadySave()) {
                        stateHolder.onNewGameClicked()
                        if (viewModel.state.value.saveCheckStatus is SaveCheckStatus.NoSave) {
                            startGame(overwriting = false)
                        }
                    }
                },
                onContinueClicked = ::continueGame,
                onSignOutRequested = ::signOut,
                onRetrySaveCheck = {
                    if (isCurrentLobby() && saveCheckStatus is SaveCheckStatus.Error && saves.state.value === saveState) {
                        viewModel.prepareLocalSave(saveState)
                    }
                },
                onDismissOverwriteDialog = viewModel::onDismissOverwriteDialog,
                onConfirmNewGame = {
                    if (viewModel.state.value.showOverwriteDialog &&
                        (saveCheckStatus is SaveCheckStatus.HasSave || saveCheckStatus is SaveCheckStatus.Completed)
                    ) startGame(overwriting = true)
                },
                onRetryAction = {
                    val retry = retryAction
                    if (retry != null && isCurrentLobby() &&
                        viewModel.state.value.actionStatus is LobbyActionStatus.ActionFailed
                    ) {
                        viewModel.onRetryAction()
                        when (retry) {
                            LobbyRetry.START -> startGame(overwriting = false)
                            LobbyRetry.OVERWRITE -> startGame(overwriting = true)
                            LobbyRetry.CONTINUE -> continueGame()
                            LobbyRetry.SIGN_OUT -> signOut()
                        }
                    }
                },
                onOpenEndingCollection = if (ready != null && repository != null &&
                    viewModel.isCurrent(ready) && initializationState is InitializationState.Ready &&
                    pendingSave == null && saveStatus is SaveStatus.Saved
                ) {
                    {
                        if (canOpenCollection()) {
                            safeNavigate {
                                navController.navigate(Routes.ENDING_COLLECTION) { launchSingleTop = true }
                            }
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

        fun isCurrentGameplaySession(expectedRunId: String): Boolean {
            val session = ready ?: return false
            val run = session.repository.runProgress.value ?: return false
            return viewModel.isCurrent(session) && run.current is CurrentRun.Active &&
                run.currentFacts.runId == expectedRunId
        }

        fun isCurrentGameplayEntry(entry: NavBackStackEntry, expectedRunId: String): Boolean =
            navigationIsResumed() && navController.currentBackStackEntry === entry &&
                isCurrentGameplaySession(expectedRunId)

        fun committedGameplayRun(expectedRunId: String): RunProgress? {
            val gameplayRepository = repository ?: return null
            if (!isCurrentGameplaySession(expectedRunId) ||
                gameplayRepository.initializationState.value !is InitializationState.Ready ||
                gameplayRepository.pendingSave.value != null ||
                gameplayRepository.saveStatus.value !is SaveStatus.Saved
            ) return null
            return gameplayRepository.runProgress.value?.takeIf {
                it.current is CurrentRun.Active && it.currentFacts.runId == expectedRunId
            }
        }

        composable(Routes.TUTORIAL) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            TutorialScreen(
                repository = repository,
                onTutorialComplete = {
                    if (isCurrentGameplayEntry(entry, screenRunId) &&
                        committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.tutorialCompleted == true
                    ) safeNavigate {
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
            val messageScope = rememberCoroutineScope()

            fun isSessionCurrent() = isCurrentGameplaySession(screenRunId)
            fun canConfirmInEntry() = isCurrentGameplayEntry(backStackEntry, screenRunId)

            val displayState = remember(ready, backStackEntry, screenRunId) {
                MessageDisplayStateHolder(repository, screenRunId, ::isSessionCurrent, ::canConfirmInEntry)
            }
            val displayStatus by displayState.status.collectAsState()
            val choiceStateHolder = remember(ready, backStackEntry, screenRunId) {
                ChatChoiceStateHolder(saves, ready, screenRunId, ::isSessionCurrent, ::canConfirmInEntry)
            }

            fun confirmDisplayed(messageId: MessageId?) {
                if (canConfirmInEntry()) messageScope.launch { displayState.confirm(messageId) }
            }

            val observedCommittedRun = runProgress?.takeIf {
                pendingSave == null && saveStatus is SaveStatus.Saved &&
                    initializationState is InitializationState.Ready &&
                    it === committedGameplayRun(screenRunId)
            }
            val messageRun = (observedCommittedRun ?: lastCommittedGameplayRun)
                ?.takeIf { it.currentFacts.runId == screenRunId && isSessionCurrent() }
            val messageFacts = messageRun?.currentFacts
            val messageSnapshot = messageFacts?.wip ?: ProgressSnapshot()
            val hasPostP1Message = messageSnapshot.progress.firstRecordViewed
            val hasPostP2Message = messageSnapshot.progress.secondRecordViewed
            val hasPostP3Message = messageSnapshot.progress.thirdRecordViewed

            val specialAvailability = run {
                if (pendingSave == null && saveStatus is SaveStatus.Saved) saves.specialChoices(ready, screenRunId) else null
            }
            val isLeaveTraceAvailable = specialAvailability?.let {
                SpecialChoice.LEAVE_TRACE in it.available || SpecialChoice.LEAVE_TRACE in it.confirmed
            } == true
            val isLeaveTraceConfirmed = specialAvailability?.let {
                SpecialChoice.LEAVE_TRACE in it.confirmed
            } == true

            val isAgreeMutualTermsAvailable = specialAvailability?.let {
                SpecialChoice.AGREE_MUTUAL_TERMS in it.available || SpecialChoice.AGREE_MUTUAL_TERMS in it.confirmed
            } == true
            val isAgreeMutualTermsConfirmed = specialAvailability?.let {
                SpecialChoice.AGREE_MUTUAL_TERMS in it.confirmed
            } == true

            val isLeaveExternalEvidenceAvailable = specialAvailability?.let {
                SpecialChoice.LEAVE_EXTERNAL_EVIDENCE in it.available || SpecialChoice.LEAVE_EXTERNAL_EVIDENCE in it.confirmed
            } == true
            val isLeaveExternalEvidenceConfirmed = specialAvailability?.let {
                SpecialChoice.LEAVE_EXTERNAL_EVIDENCE in it.confirmed
            } == true

            MessagesScreen(
                initialConversationId = conversationId,
                onRestoreVoice = {
                    if (canConfirmInEntry() && committedGameplayRun(screenRunId)?.currentFacts?.let(WipAccessRules::canAccessP4) == true) {
                        safeNavigate { navController.navigate(Routes.PUZZLE_P4) { launchSingleTop = true } }
                    }
                },
                hasUnreadMessage = firstMessage.hasUnreadMessage || messageSnapshot.pendingMessages.isNotEmpty(),
                arrivalTimeMillis = firstMessage.arrivedAtMillis ?: 0L,
                hasPostP1Message = hasPostP1Message,
                hasPostP2Message = hasPostP2Message,
                hasPostP3Message = hasPostP3Message,
                introMessageRead = messageFacts?.introMessageRead == true,
                pendingMessageId = messageSnapshot.pendingMessages.firstOrNull(),
                messageSaveError = (displayStatus as? ProgressActionStatus.Failed)?.message,
                messageSaveBusy = displayStatus is ProgressActionStatus.Saving,
                onRetryMessageSave = {
                    if (canConfirmInEntry()) messageScope.launch { displayState.retry() }
                },
                onMessageDisplayed = ::confirmDisplayed,
                onFirstMessageRead = {},
                onNavigateToHome = { if (canConfirmInEntry()) returnHome() },
                runProgress = messageRun,
                chatChoiceStateHolder = choiceStateHolder,
                isLeaveTraceAvailable = isLeaveTraceAvailable,
                isLeaveTraceConfirmed = isLeaveTraceConfirmed,
                onLeaveTraceClicked = {
                    if (canConfirmInEntry()) {
                        safeNavigate { navController.navigate(Routes.SPECIAL_CHOICE_LEAVE_TRACE) { launchSingleTop = true } }
                    }
                },
                isAgreeMutualTermsAvailable = isAgreeMutualTermsAvailable,
                isAgreeMutualTermsConfirmed = isAgreeMutualTermsConfirmed,
                onAgreeMutualTermsClicked = {
                    if (canConfirmInEntry()) {
                        safeNavigate { navController.navigate(Routes.SPECIAL_CHOICE_AGREE_MUTUAL_TERMS) { launchSingleTop = true } }
                    }
                },
                isLeaveExternalEvidenceAvailable = isLeaveExternalEvidenceAvailable,
                isLeaveExternalEvidenceConfirmed = isLeaveExternalEvidenceConfirmed,
                onLeaveExternalEvidenceClicked = {
                    if (canConfirmInEntry()) {
                        safeNavigate { navController.navigate(Routes.SPECIAL_CHOICE_LEAVE_EXTERNAL_EVIDENCE) { launchSingleTop = true } }
                    }
                }
            )
        }

        composable(Routes.SPECIAL_CHOICE_LEAVE_TRACE) { backStackEntry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            fun canConfirmInEntry() = isCurrentGameplayEntry(backStackEntry, screenRunId)
            val stateHolder = remember(ready, screenRunId, backStackEntry) {
                specialChoiceOwner.holder(saves, ready, screenRunId, SpecialChoice.LEAVE_TRACE, specialVisits)
            }
            LaunchedEffect(runProgress, saveStatus, pendingSave, entryLifecycleState) {
                if (canConfirmInEntry() && pendingSave == null && saveStatus is SaveStatus.Saved) stateHolder.refresh()
                if (!isCurrentGameplaySession(screenRunId)) safeNavigate { navController.popBackStack() }
            }
            val state by stateHolder.state.collectAsState()

            LeaveTraceScreen(
                state = state,
                onLeaveTrace = { if (canConfirmInEntry()) stateHolder.submit() },
                onRetry = { if (canConfirmInEntry()) stateHolder.retry() },
                onBack = { if (!state.saving && canConfirmInEntry()) safeNavigate { navController.popBackStack() } },
                onSkipAnimation = { stateHolder.skipAnimation() },
                onUpdateProgress = { stateHolder.updateAnimationProgress(it) }
            )
        }

        composable(Routes.SPECIAL_CHOICE_AGREE_MUTUAL_TERMS) { backStackEntry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            fun canConfirmInEntry() = isCurrentGameplayEntry(backStackEntry, screenRunId)
            val stateHolder = remember(ready, screenRunId, backStackEntry) {
                specialChoiceOwner.holder(saves, ready, screenRunId, SpecialChoice.AGREE_MUTUAL_TERMS, specialVisits)
            }
            LaunchedEffect(runProgress, saveStatus, pendingSave, entryLifecycleState) {
                if (canConfirmInEntry() && pendingSave == null && saveStatus is SaveStatus.Saved) stateHolder.refresh()
                if (!isCurrentGameplaySession(screenRunId)) safeNavigate { navController.popBackStack() }
            }
            val state by stateHolder.state.collectAsState()

            AgreeMutualTermsScreen(
                state = state,
                onAgree = { if (canConfirmInEntry()) stateHolder.submit() },
                onRetry = { if (canConfirmInEntry()) stateHolder.retry() },
                onBack = { if (!state.saving && canConfirmInEntry()) safeNavigate { navController.popBackStack() } },
                onSkipAnimation = { stateHolder.skipAnimation() },
                onUpdateProgress = { stateHolder.updateAnimationProgress(it) }
            )
        }

        composable(Routes.SPECIAL_CHOICE_LEAVE_EXTERNAL_EVIDENCE) { backStackEntry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            fun canConfirmInEntry() = isCurrentGameplayEntry(backStackEntry, screenRunId)
            val stateHolder = remember(ready, screenRunId, backStackEntry) {
                specialChoiceOwner.holder(saves, ready, screenRunId, SpecialChoice.LEAVE_EXTERNAL_EVIDENCE, specialVisits)
            }
            LaunchedEffect(runProgress, saveStatus, pendingSave, entryLifecycleState) {
                if (canConfirmInEntry() && pendingSave == null && saveStatus is SaveStatus.Saved) stateHolder.refresh()
                if (!isCurrentGameplaySession(screenRunId)) safeNavigate { navController.popBackStack() }
            }
            val state by stateHolder.state.collectAsState()

            LeaveExternalEvidenceScreen(
                state = state,
                onLeaveEvidence = { if (canConfirmInEntry()) stateHolder.submit() },
                onRetry = { if (canConfirmInEntry()) stateHolder.retry() },
                onBack = { if (!state.saving && canConfirmInEntry()) safeNavigate { navController.popBackStack() } },
                onSkipAnimation = { stateHolder.skipAnimation() },
                onUpdateProgress = { stateHolder.updateAnimationProgress(it) }
            )
        }

        composable(Routes.HOME) { homeEntry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }

            fun canOpenFinalChoice(): Boolean =
                committedGameplayRun(screenRunId)?.let(FinalProgressRules::status) == FinalProgressAccess.Available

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
                showNotification = firstMessage.showBanner,
                notificationPreview = notificationPreview,
                hasUnreadMessage = firstMessage.hasUnreadMessage || snapshot.pendingMessages.isNotEmpty(),
                isP1Unlocked = isP1Unlocked,
                p1Completed = snapshot.progress.p1Completed,
                p2Completed = snapshot.progress.p2Completed,
                p3Completed = snapshot.progress.p3Completed,
                weatherState = weatherState,
                onRefreshWeather = weatherViewModel::fetchWeather,
                onOpenWeatherTask = {
                    if (isCurrentGameplayEntry(homeEntry, screenRunId) &&
                        committedGameplayRun(screenRunId) != null
                    ) safeNavigate {
                        navController.navigate(Routes.TASK_WEATHER) { launchSingleTop = true }
                    }
                },
                onOpenLocationTask = {
                    if (isCurrentGameplayEntry(homeEntry, screenRunId) &&
                        committedGameplayRun(screenRunId) != null
                    ) safeNavigate {
                        navController.navigate(Routes.TASK_LOCATION) { launchSingleTop = true }
                    }
                },
                onOpenRecordLink = {
                    if (isCurrentGameplayEntry(homeEntry, screenRunId) &&
                        committedGameplayRun(screenRunId) != null
                    ) safeNavigate {
                        navController.navigate(Routes.TASK_RECORD_LINK) { launchSingleTop = true }
                    }
                },
                onDismissNotification = { firstMessage = firstMessage.dismissBanner() },
                onOpenNotification = {
                    if (isCurrentGameplayEntry(homeEntry, screenRunId)) safeNavigate {
                        firstMessage = firstMessage.dismissBanner()
                        navController.navigate(Routes.messagesDetail("UNKNOWN")) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenMessages = {
                    if (isCurrentGameplayEntry(homeEntry, screenRunId)) safeNavigate {
                        firstMessage = firstMessage.arrive(System.currentTimeMillis()).dismissBanner()
                        navController.navigate(Routes.MESSAGES) { launchSingleTop = true }
                    }
                },
                onOpenRecorder = {
                    if (isCurrentGameplayEntry(homeEntry, screenRunId)) safeNavigate {
                        navController.navigate(Routes.RECORDER) { launchSingleTop = true }
                    }
                },
                onOpenGallery = {
                    if (isCurrentGameplayEntry(homeEntry, screenRunId)) safeNavigate {
                        navController.navigate(Routes.GALLERY) { launchSingleTop = true }
                    }
                },
                onOpenP1Puzzle = {
                    val facts = committedGameplayRun(screenRunId)?.currentFacts
                    if (isCurrentGameplayEntry(homeEntry, screenRunId) && facts != null &&
                        (facts.wip.progress.p1Completed ||
                            (facts.introMessageRead && WipAccessRules.canAccessPuzzle(facts.wip.progress, PuzzleId.P1_TILT)))
                    ) {
                        safeNavigate { navController.navigate(Routes.PUZZLE_P1) { launchSingleTop = true } }
                    }
                },
                onOpenFinalChoice = if (pendingSave == null && saveStatus is SaveStatus.Saved &&
                    initializationState is InitializationState.Ready &&
                    runProgress?.let(FinalProgressRules::status) == FinalProgressAccess.Available &&
                    canOpenFinalChoice()
                ) {
                    {
                        if (isCurrentGameplayEntry(homeEntry, screenRunId) && canOpenFinalChoice()) {
                            safeNavigate { navController.navigate(Routes.FINAL_CHOICE) { launchSingleTop = true } }
                        }
                    }
                } else null,
            )
        }

        composable(Routes.PUZZLE_P1) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val canAccess = isCurrentGameplaySession(screenRunId) &&
                (snapshot.progress.p1Completed ||
                    (introMessageRead && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P1_TILT)))
            if (canAccess) {
                P1PuzzleScreen(
                    repository = repository,
                    onAbort = {
                        safeNavigate {
                            navController.popBackStack()
                        }
                    },
                    onPuzzleSuccess = { recordId ->
                        if (isCurrentGameplayEntry(entry, screenRunId) &&
                            committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.p1Completed == true
                        ) safeNavigate {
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

        composable(Routes.PUZZLE_P2) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val canAccess = isCurrentGameplaySession(screenRunId) && snapshot.progress.p1Completed &&
                snapshot.progress.firstRecordViewed && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P2_MORSE)
            if (canAccess) {
                P2PuzzleScreen(
                    repository = repository,
                    onAbort = {
                        safeNavigate {
                            navController.popBackStack()
                        }
                    },
                    onPuzzleSuccess = { _ ->
                        if (isCurrentGameplayEntry(entry, screenRunId) &&
                            committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.p2Completed == true
                        ) safeNavigate {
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

        composable(Routes.PUZZLE_P3) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val canAccess = isCurrentGameplaySession(screenRunId) && snapshot.progress.p2Completed &&
                snapshot.progress.secondRecordViewed && WipAccessRules.canAccessPuzzle(snapshot.progress, PuzzleId.P3_DARKROOM)
            if (canAccess) {
                P3PuzzleScreen(
                    repository = repository,
                    onAbort = {
                        safeNavigate {
                            navController.popBackStack()
                        }
                    },
                    onPuzzleSuccess = { _ ->
                        if (isCurrentGameplayEntry(entry, screenRunId) &&
                            committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.p3Completed == true
                        ) safeNavigate {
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

        composable(Routes.PUZZLE_P4) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val access = P4ScreenAccessRules.evaluate(
                lastCommittedGameplayRun, screenRunId, isCurrentGameplaySession(screenRunId),
            )
            if (access is P4ScreenAccess.Allowed && access.completed) {
                LaunchedEffect(entry, screenRunId, entryLifecycleState, saveStatus, pendingSave) {
                    if (isCurrentGameplayEntry(entry, screenRunId) &&
                        committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.p4Completed == true
                    ) safeNavigate {
                        navController.navigate(Routes.PUZZLE_P4_RESULT) {
                            popUpTo(Routes.PUZZLE_P4) { inclusive = true }
                        }
                    }
                }
            } else if (access is P4ScreenAccess.Allowed) {
                P4PuzzleScreen(
                    saves = saves,
                    ready = ready,
                    runId = screenRunId,
                    onAbort = {
                        safeNavigate {
                            navController.popBackStack()
                        }
                    },
                    onPuzzleSuccess = {
                        if (isCurrentGameplayEntry(entry, screenRunId) &&
                            committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.p4Completed == true
                        ) safeNavigate {
                            navController.navigate(Routes.PUZZLE_P4_RESULT) {
                                popUpTo(Routes.PUZZLE_P4) { inclusive = true }
                            }
                        }
                    }
                )
            } else if (access is P4ScreenAccess.Denied) {
                LaunchedEffect(entry, screenRunId, access, entryLifecycleState) {
                    if (isCurrentGameplayEntry(entry, screenRunId)) returnHome()
                }
            }
        }

        composable(Routes.PUZZLE_P4_RESULT) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val access = P4ScreenAccessRules.evaluate(
                lastCommittedGameplayRun, screenRunId, isCurrentGameplaySession(screenRunId), resultScreen = true,
            )
            if (access is P4ScreenAccess.Allowed) {
                P4ResultScreen(
                    repository = repository,
                    runId = screenRunId,
                    saves = saves,
                    ready = ready,
                    onClose = {
                        if (isCurrentGameplayEntry(entry, screenRunId)) returnHome()
                    },
                )
            } else if (access is P4ScreenAccess.Denied) {
                LaunchedEffect(entry, screenRunId, access, entryLifecycleState) {
                    if (isCurrentGameplayEntry(entry, screenRunId)) returnHome()
                }
            }
        }

        composable(Routes.RECORDER) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val isP2Completed = snapshot.progress.p2Completed
            RecorderListScreen(
                isP2Completed = isP2Completed,
                onSelectRecording = { recordingId ->
                    if (isCurrentGameplayEntry(entry, screenRunId) &&
                        committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.p2Completed == true
                    ) safeNavigate { navController.navigate(Routes.recorderDetail(recordingId)) }
                },
                onOpenPuzzleP2 = {
                    val progress = committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress
                    if (isCurrentGameplayEntry(entry, screenRunId) && progress != null &&
                        progress.p1Completed && progress.firstRecordViewed &&
                        WipAccessRules.canAccessPuzzle(progress, PuzzleId.P2_MORSE)
                    ) {
                        safeNavigate { navController.navigate(Routes.PUZZLE_P2) { launchSingleTop = true } }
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
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val recordingId = backStackEntry.arguments?.getString("recordingId") ?: "rec_01"
            val isP2Completed = snapshot.progress.p2Completed
            if (isP2Completed && isCurrentGameplaySession(screenRunId)) {
                RecorderDetailScreen(
                    repository = repository,
                    recordingId = recordingId,
                    saves = saves,
                    ready = ready,
                    runId = screenRunId,
                    onBack = {
                        if (isCurrentGameplayEntry(backStackEntry, screenRunId)) {
                            safeNavigate { navController.popBackStack() }
                        }
                    },
                    onNavigateToHome = {
                        if (isCurrentGameplayEntry(backStackEntry, screenRunId)) returnHome()
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(Routes.GALLERY) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val isP3Completed = snapshot.progress.p3Completed
            GalleryListScreen(
                isP3Completed = isP3Completed,
                loading = galleryState.loading,
                photos = galleryState.photos,
                permissionControls = { GalleryPermissionControls(galleryState, galleryViewModel) },
                onSelectPhoto = { photoId ->
                    if (isCurrentGameplayEntry(entry, screenRunId) &&
                        committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress?.p3Completed == true
                    ) safeNavigate { navController.navigate(Routes.galleryDetail(photoId)) }
                },
                onOpenPuzzleP3 = {
                    val progress = committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress
                    if (isCurrentGameplayEntry(entry, screenRunId) && progress != null &&
                        progress.p2Completed && progress.secondRecordViewed &&
                        WipAccessRules.canAccessPuzzle(progress, PuzzleId.P3_DARKROOM)
                    ) {
                        safeNavigate { navController.navigate(Routes.PUZZLE_P3) { launchSingleTop = true } }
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
                    loading = galleryState.loading,
                    photo = galleryState.photos.firstOrNull { it.id == photoId },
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
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val recordId = backStackEntry.arguments?.getString("recordId") ?: "CR-9092-B"
            val canAccess = when (recordId) {
                "CR-9093-C" -> WipAccessRules.canAccessRecord(snapshot.progress, RecordId.THIRD_WORKSHOP_RECORD)
                else -> WipAccessRules.canAccessRecord(snapshot.progress, RecordId.FIRST_WORKSHOP_RECORD)
            }
            if (isCurrentGameplaySession(screenRunId) &&
                canAccess && (recordId == "CR-9092-B" || recordId == "CR-9093-C")
            ) {
                val onRestoreVoice: (() -> Unit)? = if (recordId == "CR-9093-C") {
                    {
                        val progress = committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress
                        val recordWasSaved = progress?.thirdRecordViewed == true
                        val facts = committedGameplayRun(screenRunId)?.currentFacts
                        if (isCurrentGameplayEntry(backStackEntry, screenRunId) && recordWasSaved &&
                            facts?.let(WipAccessRules::canAccessP4) == true) {
                            safeNavigate {
                                navController.navigate(Routes.PUZZLE_P4) {
                                    popUpTo(Routes.HOME) { inclusive = false }
                                }
                            }
                        }
                    }
                } else null

                RecordDetailScreen(
                    repository = repository,
                    recordId = recordId,
                    saves = saves,
                    ready = ready,
                    runId = screenRunId,
                    canRestoreVoice = committedGameplayRun(screenRunId)?.currentFacts?.let(WipAccessRules::canAccessP4) == true,
                    onRestoreVoice = onRestoreVoice,
                    onClose = {
                        val progress = committedGameplayRun(screenRunId)?.currentFacts?.wip?.progress
                        val recordWasSaved = if (recordId == "CR-9093-C") {
                            progress?.thirdRecordViewed == true
                        } else progress?.firstRecordViewed == true
                        if (isCurrentGameplayEntry(backStackEntry, screenRunId) && recordWasSaved) {
                            safeNavigate { navController.popBackStack(Routes.HOME, inclusive = false) }
                        }
                    },
                )
            } else {
                LaunchedEffect(Unit) {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            }
        }

        composable(Routes.TASK_LOCATION) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val sink = rememberOptionalTaskSink(saves, ready, entry, screenRunId, OptionalRunTask.LOCATION)
                ?: return@composable
            val application = LocalContext.current.applicationContext as android.app.Application
            val taskViewModel: LocationTaskViewModel = viewModel(
                factory = LocationTaskViewModel.factory(application, repository, screenRunId, sink)
            )
            val state by taskViewModel.state.collectAsState()
            val mapReading by taskViewModel.mapReading.collectAsState()
            val task = taskViewModel.stateHolder

            LocationTaskScreen(
                state = state,
                mapReading = mapReading,
                onCheckClicked = {
                    if (isCurrentGameplayEntry(entry, screenRunId)) task.check()
                },
                onPermissionResult = task::onPermissionResult,
                onSettingsResolutionResult = task::onSettingsResolutionResult,
                onReturnedFromSettings = task::onReturnedFromSettings,
                onRetryRecordClicked = {
                    if (isCurrentGameplayEntry(entry, screenRunId)) task.retryRecord()
                },
                onBackClicked = {
                    if (isCurrentGameplayEntry(entry, screenRunId)) returnHome()
                },
            )
        }

        composable(Routes.TASK_WEATHER) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            val sink = rememberOptionalTaskSink(saves, ready, entry, screenRunId, OptionalRunTask.WEATHER)
                ?: return@composable
            val application = LocalContext.current.applicationContext as android.app.Application
            val taskViewModel: WeatherTaskViewModel = viewModel(
                factory = WeatherTaskViewModel.factory(application, repository, screenRunId, sink)
            )
            val state by taskViewModel.state.collectAsState()
            val dailyCheckStatus by taskViewModel.dailyCheckStatus.collectAsState()
            val task = taskViewModel.stateHolder

            WeatherTaskScreen(
                state = state,
                dailyCheckStatus = dailyCheckStatus,
                onCheckClicked = {
                    if (isCurrentGameplayEntry(entry, screenRunId)) task.check()
                },
                onRetryRecordClicked = {
                    if (isCurrentGameplayEntry(entry, screenRunId)) task.retryRecord()
                },
                onUpdateDailyCheckStatus = { status -> taskViewModel.updateDailyCheckStatus(status) },
                onBackClicked = {
                    if (isCurrentGameplayEntry(entry, screenRunId)) returnHome()
                },
            )
        }

        composable(Routes.TASK_RECORD_LINK) { entry ->
            if (repository == null || ready == null || !viewModel.isCurrent(ready)) return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }

            if (ready.session.development) {
                RecordLinkScreen(
                    state = RecordLinkUiState.UnavailableInDevelopment,
                    ownQr = null,
                    onScanClicked = {},
                    onRetryRecordClicked = {},
                    onBackClicked = {
                        if (isCurrentGameplayEntry(entry, screenRunId)) returnHome()
                    }
                )
            } else {
                val sink = rememberOptionalTaskSink(saves, ready, entry, screenRunId, OptionalRunTask.EXTERNAL_RECORD)
                    ?: return@composable
                val application = LocalContext.current.applicationContext as android.app.Application
                val taskViewModel: RecordLinkViewModel = viewModel(
                    factory = RecordLinkViewModel.factory(application, repository, screenRunId, sink, ready.session.uid)
                )
                val state by taskViewModel.state.collectAsState()
                val task = taskViewModel.stateHolder

                RecordLinkScreen(
                    state = state,
                    ownQr = taskViewModel.ownQr,
                    onScanClicked = { scanner ->
                        if (isCurrentGameplayEntry(entry, screenRunId)) task.startScan(scanner)
                    },
                    onRetryRecordClicked = {
                        if (isCurrentGameplayEntry(entry, screenRunId)) task.retryRecord()
                    },
                    onBackClicked = {
                        if (isCurrentGameplayEntry(entry, screenRunId)) returnHome()
                    }
                )
            }
        }

        composable(Routes.FINAL_CHOICE) { entry ->
            val flow = finalFlow ?: return@composable
            val screenRunId = rememberSaveable { runId.orEmpty() }
            var admitted by remember(entry, flow) { mutableStateOf(false) }
            var cameraNotice by remember(entry) { mutableStateOf<String?>(null) }
            val context = LocalContext.current

            fun canEnterChoice(): Boolean =
                committedGameplayRun(screenRunId)?.let(FinalProgressRules::status) == FinalProgressAccess.Available

            if (!isCurrentGameplaySession(screenRunId) || (!admitted && !canEnterChoice())) {
                LaunchedEffect(entry, entryLifecycleState, lifecycleState, initializationState) {
                    if (navController.currentBackStackEntry === entry &&
                        initializationState is InitializationState.Ready
                    ) {
                        if (isCurrentGameplaySession(screenRunId)) returnHome() else returnToLobby()
                    }
                }
                return@composable
            }

            fun leaveChoice() {
                if (flow.canLeaveChoice && isCurrentGameplayEntry(entry, screenRunId)) {
                    flow.cancel()
                    returnHome()
                }
            }

            fun proceed(choice: FinalChoice) {
                if (choice in supportedFinalChoices && isCurrentGameplayEntry(entry, screenRunId) &&
                    (admitted || canEnterChoice())
                ) {
                    admitted = true
                    scope.launch {
                        if (choice in supportedFinalChoices && isCurrentGameplayEntry(entry, screenRunId)) {
                            flow.prepare(choice)
                        }
                    }
                }
            }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (isGranted) {
                    proceed(FinalChoice.SEAL)
                } else {
                    cameraNotice = "Camera permission is required for SEAL. Allow it to continue, or choose another directive."
                }
            }

            BackHandler(onBack = ::leaveChoice)
            FinalChoiceScreen(
                status = flow.status,
                isPrerequisitesMet = true,
                isAlreadyCompleted = false,
                committedDirection = runProgress?.currentFacts?.finalChoice,
                supportedChoices = supportedFinalChoices,
                notice = cameraNotice,
                onSelectDirection = { choice ->
                    cameraNotice = null
                    val hasCameraPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (choice == FinalChoice.SEAL && !hasCameraPermission) {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    } else {
                        proceed(choice)
                    }
                },
                onNavigateBack = ::leaveChoice,
            )
            LaunchedEffect(flow.request, entryLifecycleState, lifecycleState) {
                if (flow.request != null && isCurrentGameplayEntry(entry, screenRunId) && canEnterChoice()) {
                    safeNavigate { navController.navigate(Routes.FINAL_OPERATION) { launchSingleTop = true } }
                }
            }
        }

        composable(Routes.FINAL_OPERATION) { entry ->
            val flow = finalFlow
            val request = flow?.request
            if (flow == null || request == null || ready == null) {
                LaunchedEffect(entry, entryLifecycleState, lifecycleState) {
                    if (navController.currentBackStackEntry === entry) {
                        safeNavigate { navController.popBackStack() }
                    }
                }
                return@composable
            }

            fun isCurrentOperationEntry(): Boolean =
                navController.currentBackStackEntry === entry && navigationIsResumed() &&
                    viewModel.isCurrent(ready) && flow.request === request &&
                    ready.repository.runProgress.value?.currentFacts?.runId == request.runId

            LaunchedEffect(flow.result, entryLifecycleState, lifecycleState) {
                flow.deliver { completed ->
                    isCurrentOperationEntry() && safeNavigate {
                        navController.navigate(Routes.endingResult(completed.facts.runId)) {
                            popUpTo(Routes.HOME) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }
            FinalOperationScreen(
                choice = request.choice,
                operationContent = {
                    if (observeFinalOperation != null && flow.status == FinalChoiceUiStatus.Idle &&
                        entryLifecycleState == Lifecycle.State.RESUMED && lifecycleState == Lifecycle.State.RESUMED &&
                        isCurrentOperationEntry()
                    ) {
                        key(request) {
                            val inputActive = remember(request) { java.util.concurrent.atomic.AtomicBoolean(true) }
                            DisposableEffect(inputActive) {
                                onDispose { inputActive.set(false) }
                            }
                            observeFinalOperation(request) { outcome ->
                                val observedAtMillis = System.currentTimeMillis()
                                scope.launch {
                                    if (!inputActive.get() || !isCurrentOperationEntry()) return@launch
                                    when (outcome) {
                                        FinalOperationOutcome.VerifiedSuccess -> flow.confirm(request, observedAtMillis)
                                        is FinalOperationOutcome.Failed -> flow.reportOperationFailure(request, outcome.message)
                                    }
                                }
                            }
                        }
                    }
                },
                status = if (observeFinalOperation == null) {
                    FinalChoiceUiStatus.Failed("Device operation verification is unavailable.")
                } else flow.status,
                onRetrySave = if (flow.canRetrySave) {
                    {
                        scope.launch {
                            if (isCurrentOperationEntry()) flow.retrySave()
                        }
                    }
                } else null,
                onCancel = if (flow.canCancelOperation) {
                    {
                        if (isCurrentOperationEntry() && flow.canCancelOperation) {
                            flow.cancel()
                            safeNavigate { navController.popBackStack() }
                        }
                    }
                } else null,
            )
        }

        composable(
            route = Routes.ENDING_RESULT,
            arguments = listOf(navArgument("runId") { type = NavType.StringType }),
        ) { entry ->
            val resultRunId = entry.arguments?.getString("runId")

            fun committedResult(): CompletedRun? {
                val session = ready ?: return null
                val id = resultRunId ?: return null
                val resultRepository = session.repository
                if (!viewModel.isCurrent(session) ||
                    resultRepository.initializationState.value !is InitializationState.Ready ||
                    resultRepository.pendingSave.value != null ||
                    resultRepository.saveStatus.value !is SaveStatus.Saved
                ) return null
                val progress = resultRepository.runProgress.value ?: return null
                return progress.completedRuns[id]?.takeIf {
                    progress.current == CurrentRun.Completed(id) && it.facts.runId == id
                }
            }

            val completed = runProgress?.takeIf {
                saveStatus is SaveStatus.Saved && pendingSave == null
            }?.let { committedResult() }
            if (completed == null) {
                LaunchedEffect(entry, entryLifecycleState, lifecycleState, initializationState) {
                    if (navController.currentBackStackEntry === entry &&
                        initializationState is InitializationState.Ready && committedResult() == null
                    ) returnToLobby()
                }
                return@composable
            }

            fun isCurrentResultEntry(): Boolean =
                navController.currentBackStackEntry === entry && committedResult() == completed

            val isConnected = statsProvider != null
            val uid = uiState.authUser?.uid
            val isDev = uiState.isDevelopmentSession

            val feedResult by statsViewModel.feedResult.collectAsState()
            val isLoading by statsViewModel.isLoading.collectAsState()

            DisposableEffect(entry, completed, isConnected, uid, isDev) {
                if (completed != null && isConnected) {
                    statsViewModel.loadStatsIfNeeded(statsProvider, uid, isDev)
                }
                onDispose {
                    statsViewModel.cancelActiveFetch()
                }
            }

            val statsState = if (completed != null && isConnected) {
                statsViewModel.statsStateFor(completed.ending, isConnected, feedResult, isLoading)
            } else {
                EndingStatsState.Unconnected
            }

            EndingResultScreen(
                endingId = completed.ending,
                completedRun = completed,
                isReplay = false,
                statsState = statsState,
                onRetryStats = if (statsState is EndingStatsState.Error) {
                    { statsViewModel.retryStats(statsProvider, uid, isDev) }
                } else null,
                onViewMyEndings = { endingId ->
                    if (isCurrentResultEntry()) safeNavigate {
                        navController.navigate(Routes.ENDING_COLLECTION) {
                            popUpTo(Routes.ENDING_RESULT) { inclusive = true }
                        }
                        navController.navigate(Routes.endingDetail(endingId))
                    }
                },
                onBackToLobby = { if (isCurrentResultEntry()) returnToLobby() },
            )
        }

        fun committedEndingArchive(): Map<String, CompletedRun>? {
            val session = ready ?: return null
            val archiveRepository = session.repository
            if (!viewModel.isCurrent(session) ||
                archiveRepository.initializationState.value !is InitializationState.Ready ||
                archiveRepository.pendingSave.value != null ||
                archiveRepository.saveStatus.value !is SaveStatus.Saved
            ) return null
            return archiveRepository.runProgress.value?.completedRuns
        }

        fun isCurrentEndingEntry(entry: NavBackStackEntry): Boolean =
            navController.currentBackStackEntry === entry && navigationIsResumed() &&
                ready?.let(viewModel::isCurrent) == true

        composable(Routes.ENDING_COLLECTION) { entry ->
            val completedRuns = runProgress?.takeIf {
                pendingSave == null && saveStatus is SaveStatus.Saved
            }?.let { committedEndingArchive() } ?: return@composable

            EndingCollectionScreen(
                completedRuns = completedRuns,
                isDebugMode = false,
                onSelectDiscoveredEnding = { endingId ->
                    if (isCurrentEndingEntry(entry) &&
                        committedEndingArchive()?.values?.any { it.ending == endingId } == true
                    ) {
                        safeNavigate {
                            navController.navigate(Routes.endingDetail(endingId)) { launchSingleTop = true }
                        }
                    }
                },
                onBackToLobby = {
                    if (isCurrentEndingEntry(entry)) returnToLobby()
                },
            )
        }

        composable(
            route = Routes.ENDING_DETAIL,
            arguments = listOf(navArgument("endingId") { type = NavType.StringType }),
        ) { entry ->
            val endingId = EndingId.entries.firstOrNull { it.name == entry.arguments?.getString("endingId") }
            val completedRuns = runProgress?.takeIf {
                pendingSave == null && saveStatus is SaveStatus.Saved
            }?.let { committedEndingArchive() } ?: return@composable

            fun returnToCollection() {
                if (isCurrentEndingEntry(entry) &&
                    !navController.popBackStack(Routes.ENDING_COLLECTION, inclusive = false)
                ) returnToLobby()
            }

            val isConnected = statsProvider != null
            val uid = uiState.authUser?.uid
            val isDev = uiState.isDevelopmentSession

            val feedResult by statsViewModel.feedResult.collectAsState()
            val isLoading by statsViewModel.isLoading.collectAsState()

            DisposableEffect(entry, endingId, isConnected, uid, isDev) {
                if (endingId != null && isConnected) {
                    statsViewModel.loadStatsIfNeeded(statsProvider, uid, isDev)
                }
                onDispose {
                    statsViewModel.cancelActiveFetch()
                }
            }

            val statsState = if (endingId != null && isConnected) {
                statsViewModel.statsStateFor(endingId, isConnected, feedResult, isLoading)
            } else {
                EndingStatsState.Unconnected
            }

            if (endingId != null && completedRuns.values.any { it.ending == endingId }) {
                EndingDetailScreen(
                    endingId = endingId,
                    statsState = statsState,
                    onRetryStats = if (statsState is EndingStatsState.Error) {
                        { statsViewModel.retryStats(statsProvider, uid, isDev) }
                    } else null,
                    onBackToCollection = ::returnToCollection,
                )
            } else {
                LaunchedEffect(entry, endingId, completedRuns, entryLifecycleState, lifecycleState) {
                    if (committedEndingArchive()?.values?.none { it.ending == endingId } == true) {
                        returnToCollection()
                    }
                }
            }
        }
    }
    val notificationRoute = currentBackStackEntry?.destination?.route
    val notificationEnabled = navigationIsResumed() && ready?.let(viewModel::isCurrent) == true &&
        notificationRoute in setOf(Routes.HOME, Routes.RECORD_DETAIL, Routes.RECORDER_DETAIL, Routes.PUZZLE_P4_RESULT)
    RunMessageNotifications(saves, ready, lastCommittedGameplayRun, notificationEnabled) {
        safeNavigate {
            navController.navigate(Routes.messagesDetail("UNKNOWN")) { launchSingleTop = true }
        }
    }
    }
}
