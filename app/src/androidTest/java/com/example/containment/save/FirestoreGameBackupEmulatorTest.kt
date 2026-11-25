package com.example.containment.save

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.containment.story.CompletedRun
import com.example.containment.story.CurrentRun
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.EndingResult
import com.example.containment.story.EndingRules
import com.example.containment.story.FinalChoice
import com.example.containment.story.LocalRunOwner
import com.example.containment.navigation.AppContainer
import com.example.containment.story.ProgressEvent
import com.example.containment.story.ProgressEventResult
import com.example.containment.story.PuzzleId
import com.example.containment.story.RecordId
import com.example.containment.story.RunCommand
import com.example.containment.story.RunCommandResult
import com.example.containment.story.VerifiedRunCondition
import com.example.containment.ui.auth.profileFields
import com.example.containment.ui.auth.GoogleAuthSession
import com.example.containment.ui.screens.AuthUser
import com.example.containment.ui.screens.SignInResult
import com.example.containment.ui.screens.TitleLobbyViewModel
import com.example.containment.story.RunEvidence
import com.example.containment.story.RunProgress
import com.example.containment.story.RunProgressData
import com.example.containment.story.RunProgressMapping
import com.example.containment.story.StoredChatChoice
import com.example.containment.story.StoredRunFacts
import com.example.containment.story.DialogueId
import com.example.containment.story.ChoiceId
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirestoreGameBackupEmulatorTest {
    private val clients = mutableListOf<Client>()

    @Before
    fun requireLocalEmulators() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("backupEmulator") == "true")
    }

    @After
    fun closeClients() {
        clients.forEach { client ->
            try {
                client.db.terminate().awaitResult()
            } finally {
                client.auth.signOut()
                client.app.delete()
            }
        }
    }

    @Test
    fun readyAccountAutomaticallyUploadsCommittedGameplay() = runBlocking {
        withTimeout(45_000) {
            val a = newClient()
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = File(context.cacheDir, "backup-runtime-${UUID.randomUUID()}")
            try {
                withReadyAccount(a, directory) { ready ->
                    val repository = ready.repository
                    val original = repository.restoreCommittedRun()
                    val runId = original.currentFacts.runId

                    assertEquals(ProgressEventResult.Applied, repository.dispatch(runId, ProgressEvent.TutorialCompleted))
                    val initialBackup = awaitGameplay(a, runId, p1Completed = false)
                    val puzzleSolved = ProgressEvent.PuzzleSucceeded(PuzzleId.P1_TILT)
                    assertEquals(ProgressEventResult.Applied, repository.dispatch(runId, puzzleSolved))
                    assertTrue(repository.isWipEventSaved(runId, puzzleSolved))
                    val changed = repository.restoreCommittedRun()
                    val updated = awaitGameplay(a, runId, p1Completed = true)
                    assertEquals(true, updated.getBoolean("active_facts.tutorial_completed"))
                    assertEquals(changed.revision, updated.getLong("local_revision"))
                    assertEquals(a.uid, updated.getString("user_id"))
                    assertEquals(ready.owner.id, updated.getString("local_owner_id"))
                    assertEquals(checkNotNull(initialBackup.getLong("server_version")) + 1, updated.getLong("server_version"))
                }
            } finally {
                directory.deleteRecursively()
            }
        }
    }

    private suspend fun withReadyAccount(
        client: Client,
        directory: File,
        play: suspend AccountLocalSaves.(AccountSaveState.Ready) -> Unit,
    ) {
        val saves = AppContainer.createLocalSaves(directory, client.app)
        val viewModelJob = SupervisorJob()
        val viewModel = TitleLobbyViewModel(CoroutineScope(viewModelJob + Dispatchers.Default))
        val session = object : GoogleAuthSession {
            override fun currentUser(): AuthUser? = client.auth.currentUser?.let { AuthUser(it.uid) }
            override suspend fun signIn(idToken: String): AuthUser = error("Already signed in to Auth Emulator")
            override suspend fun signOut(): Boolean {
                client.auth.signOut()
                return true
            }
        }
        try {
            viewModel.connectLocalSaves(saves, session)
            viewModel.requestSignIn { complete -> complete(SignInResult.Success(checkNotNull(session.currentUser()))) }
            val ready = saves.state.first { it is AccountSaveState.Ready } as AccountSaveState.Ready
            assertEquals(SaveSession(client.uid, development = false), ready.session)
            saves.play(ready)
        } finally {
            viewModelJob.cancelAndJoin()
            saves.close()
        }
    }

    @Test
    fun playStatsBackupPhase() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val phase = args.getString("playStatsPhase")
        assumeTrue(phase == "complete" || phase == "restart")
        val scenario = UUID.fromString(checkNotNull(args.getString("playStatsScenario"))).toString()
        val email = "backup-stats-$scenario@example.test"
        val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "backup-stats-$scenario")
        withTimeout(90_000) {
            val client = if (phase == "complete") newClient(newEmail = email) else newClient(existingEmail = email)
            if (phase == "complete") {
                client.db.collection("users").document(client.uid)
                    .set(AuthUser(client.uid, displayName = "Test Player A").profileFields()).awaitResult()
            }
            try {
                withReadyAccount(client, directory) { ready ->
                    val repository = ready.repository
                    val before = repository.restoreCommittedRun()
                    suspend fun commit(command: RunCommand) {
                        assertTrue(repository.execute(command) is RunCommandResult.Committed)
                    }
                    if (phase == "complete") {
                        assertTrue(before.completedRuns.isEmpty())
                        commit(RunCommand.Start("stats-first", before.currentFacts.runId, "stats-completed"))
                        val runId = repository.restoreCommittedRun().currentFacts.runId
                        assertEquals(ProgressEventResult.Applied, repository.dispatch(runId, ProgressEvent.TutorialCompleted))
                        commit(RunCommand.ConfirmIntroMessageRead(runId))
                        commit(RunCommand.Choose(runId, DialogueId.D1, ChoiceId.A))
                        val phases = listOf(
                            Triple(PuzzleId.P1_TILT, RecordId.FIRST_WORKSHOP_RECORD, DialogueId.D2),
                            Triple(PuzzleId.P2_MORSE, RecordId.SECOND_WORKSHOP_RECORD, DialogueId.D3),
                            Triple(PuzzleId.P3_DARKROOM, RecordId.THIRD_WORKSHOP_RECORD, DialogueId.D4),
                        )
                        for ((puzzle, record, dialogue) in phases) {
                            val solved = ProgressEvent.PuzzleSucceeded(puzzle)
                            val viewed = ProgressEvent.RecordViewed(record)
                            for (event in listOf(solved, viewed)) {
                                assertEquals(ProgressEventResult.Applied, repository.dispatch(runId, event))
                                assertTrue(repository.isWipEventSaved(runId, event))
                            }
                            commit(RunCommand.Choose(runId, dialogue, ChoiceId.A))
                        }
                        commit(RunCommand.Choose(runId, DialogueId.D5, ChoiceId.A))
                        commit(RunCommand.ConfirmCondition(runId, VerifiedRunCondition.REQUIRED_PROGRESS))
                        commit(RunCommand.SelectFinal(runId, FinalChoice.RESET))
                        val operation = checkNotNull(beginFinalOperation(ready, runId, FinalChoice.RESET))
                        assertTrue(confirmFinalOperation(operation, 1234L) is RunCommandResult.Committed)
                    } else {
                        assertEquals(CurrentRun.Completed("stats-completed"), before.current)
                        commit(RunCommand.Start("stats-restart", "stats-completed", "stats-new"))
                    }

                    val expected = repository.restoreCommittedRun()
                    val current = awaitCurrent(client) {
                        it.getString("current_run_id") == expected.currentFacts.runId &&
                            it.getLong("local_revision") == expected.revision &&
                            it.getString("current_state") == if (phase == "complete") "completed" else "active"
                    }
                    if (phase == "complete") {
                        assertEquals("stats-completed", current.getString("completed_run_id"))
                    } else {
                        assertEquals(false, current.getBoolean("active_facts.p1_completed"))
                        assertEquals(false, current.getBoolean("active_facts.p2_completed"))
                        assertEquals(false, current.getBoolean("active_facts.p3_completed"))
                    }
                    val archive = client.history().get(Source.SERVER).awaitResult().documents.single()
                    assertEquals("stats-completed", archive.id)
                    assertEquals(archive.id, archive.getString("run_id"))
                    assertEquals(7L, archive.getLong("trust_score"))
                    assertEquals(10L, archive.getLong("control_score"))
                    assertEquals("LAST_WORDS", archive.getString("ending_id"))
                }
            } finally {
                if (phase == "restart") directory.deleteRecursively()
            }
        }
    }

    private suspend fun awaitGameplay(
        client: Client,
        runId: String,
        p1Completed: Boolean,
    ) = awaitCurrent(client) {
        it.getString("current_run_id") == runId &&
            it.getBoolean("active_facts.tutorial_completed") == true &&
            it.getBoolean("active_facts.p1_completed") == p1Completed
    }

    private suspend fun awaitCurrent(
        client: Client,
        matches: (com.google.firebase.firestore.DocumentSnapshot) -> Boolean,
    ): com.google.firebase.firestore.DocumentSnapshot = withTimeout(25_000) {
        var snapshot = client.current().get(Source.SERVER).awaitResult()
        while (!matches(snapshot)) {
            delay(100)
            snapshot = client.current().get(Source.SERVER).awaitResult()
        }
        snapshot
    }

    @Test
    fun splitHistoryKeepsCompletedReferenceValidAfterEveryCommit() = runBlocking {
        withTimeout(60_000) {
            val a = newClient()
            val source = a.source()
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val directory = File(context.cacheDir, "backup-chunks-${UUID.randomUUID()}")
            val ids = listOf("earlier-a", "earlier-b", "z-current")
            val completed = ids.mapIndexed { index, id ->
                id to completedRun(source, id, 500L + index)
            }.toMap()
            val snapshot = RunProgress(
                LocalRunOwner(source.localOwnerId), CurrentRun.Completed("z-current"), completed, revision = 3L,
            )
            val seedJob = SupervisorJob()
            try {
                val slot = MessageDigest.getInstance("SHA-256").digest(a.uid.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(seedJob + Dispatchers.IO)) {
                    File(directory, "account_$slot.preferences_pb")
                }
                DataStoreProgressStorage(store).installIfEmpty(snapshot)
            } finally {
                seedJob.cancelAndJoin()
            }

            val committed = Channel<Pair<GameBackupRequest, CompletableDeferred<Unit>>>(Channel.UNLIMITED)
            val remote = GameBackupRemote { request, isCurrent ->
                val reply = a.remote.submit(request, isCurrent)
                if (reply is BackupReply.Confirmed) {
                    val next = CompletableDeferred<Unit>()
                    committed.send(request to next)
                    next.await()
                }
                reply
            }
            val saves = AccountLocalSaves(directory, { a.auth.currentUser?.uid }, remote, maxHistoryPerRequest = 1)
            try {
                saves.select(SaveSession(a.uid, development = false))
                assertTrue(saves.state.value is AccountSaveState.Ready)
                val expectedOrder = listOf("z-current", "earlier-a", "earlier-b")
                for ((index, id) in expectedOrder.withIndex()) {
                    val (request, next) = committed.receive()
                    assertEquals(setOf(id), request.history.keys)
                    val current = a.current().get(Source.SERVER).awaitResult()
                    assertEquals(index + 1L, current.getLong("server_version"))
                    assertEquals("z-current", current.getString("completed_run_id"))
                    val history = a.history().get(Source.SERVER).awaitResult().documents
                        .associate { it.id to it.data }
                    val expected = GameBackupPayload(request.source, snapshot).history
                    assertEquals(expected.filterKeys { it in expectedOrder.take(index + 1) }, history)
                    assertEquals(expected.getValue("z-current"), history["z-current"])
                    next.complete(Unit)
                }
            } finally {
                saves.close()
                directory.deleteRecursively()
            }
        }
    }

    @Test
    fun completedBackupAndReplayKeepVersionAndHistoryCount() = runBlocking {
        withTimeout(45_000) {
            val a = newClient()
            val request = completion(a.source(), "a-first", null)
            val initial = a.remote.submit(request) { true }
            assertEquals(BackupReply.Confirmed(request.requestId, request.digest, 1), initial)
            val before = a.current().get(Source.SERVER).awaitResult().data
            assertEquals("a-first", before?.get("completed_run_id"))
            assertEquals(request.history.getValue("a-first"), a.history().document("a-first").get(Source.SERVER).awaitResult().data)
            assertEquals(initial, a.remote.submit(request) { true })
            assertEquals(before, a.current().get(Source.SERVER).awaitResult().data)
            assertEquals(1, a.history().get(Source.SERVER).awaitResult().size())

            val differentArchive = completion(a.source(), "a-first", 1, completedAt = 200)
            assertEquals(BackupReply.Conflict, a.remote.submit(differentArchive) { true })
            assertEquals(before, a.current().get(Source.SERVER).awaitResult().data)
            assertEquals(request.history.getValue("a-first"), a.history().document("a-first").get(Source.SERVER).awaitResult().data)

            val foreign = completion(a.source().copy(sourceId = "other-device"), "foreign-run", 1)
            assertEquals(BackupReply.Conflict, a.remote.submit(foreign) { true })
            assertFalse(a.history().document("foreign-run").get(Source.SERVER).awaitResult().exists())
        }
    }

    @Test
    fun twoClientsAtSameVersionOnlyWriteTheWinningHistory() = runBlocking {
        withTimeout(90_000) {
            val first = newClient()
            val second = newClient(first.email)
            assertTrue("Both clients must authenticate as the same test account", first.uid == second.uid)
            val source = first.source()
            val baseline = completion(source, "baseline", null)
            assertTrue(first.remote.submit(baseline) { true } is BackupReply.Confirmed)
            assertEquals(1L, first.current().get(Source.SERVER).awaitResult().getLong("server_version"))
            assertEquals(1L, second.current().get(Source.SERVER).awaitResult().getLong("server_version"))
            val requests = listOf(completion(source, "contender-a", 1), completion(source, "contender-b", 1))
            val gate = CompletableDeferred<Unit>()
            val replies = coroutineScope {
                val a = async { gate.await(); first.remote.submit(requests[0]) { true } }
                val b = async { gate.await(); second.remote.submit(requests[1]) { true } }
                gate.complete(Unit)
                listOf(a.await(), b.await())
            }
            val winner = replies.indexOfFirst { it is BackupReply.Confirmed }
            assertTrue(winner in requests.indices)
            assertEquals(BackupReply.Conflict, replies[1 - winner])
            val current = first.current().get(Source.SERVER).awaitResult()
            assertEquals(2L, current.getLong("server_version"))
            val winningRequest = requests[winner]
            val winningRun = checkNotNull(winningRequest.current["current_run_id"] as? String)
            assertEquals(winningRun, current.getString("completed_run_id"))
            assertEquals(winningRequest.requestId, current.getString("last_backup_request_id"))
            val archives = first.history().get(Source.SERVER).awaitResult().documents.associate { it.id to it.data }
            assertTrue(archives == baseline.history + winningRequest.history)

            val lateClient = if (winner == 0) second else first
            assertEquals(BackupReply.Conflict, lateClient.remote.submit(requests[1 - winner]) { true })
            assertTrue(current.data == first.current().get(Source.SERVER).awaitResult().data)
            assertTrue(archives ==
                first.history().get(Source.SERVER).awaitResult().documents.associate { it.id to it.data })
        }
    }

    @Test
    fun otherAccountCannotReadOrPartiallyWriteAnAccountBackup() = runBlocking {
        withTimeout(45_000) {
            val a = newClient()
            val b = newClient()
            val original = completion(a.source(), "owned-run", null)
            assertTrue(a.remote.submit(original) { true } is BackupReply.Confirmed)
            val aBefore = a.current().get(Source.SERVER).awaitResult().data
            val attempted = completion(a.source(), "blocked-run", 1)
            assertPermissionDenied { b.remote.submit(attempted) { true } }
            assertPermissionDenied { b.current(a.uid).get(Source.SERVER).awaitResult() }
            assertPermissionDenied { b.history(a.uid).document("owned-run").get(Source.SERVER).awaitResult() }

            val own = completion(b.source(), "allowed-in-isolation", null)
            val mixedBatch = b.db.batch()
            mixedBatch.set(b.current(), own.current + mapOf(
                "server_version" to 1L,
                "last_backup_request_id" to own.requestId,
                "request_digest" to own.digest,
                "updated_at" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            ))
            mixedBatch.set(b.history().document("allowed-in-isolation"), own.history.getValue("allowed-in-isolation"))
            mixedBatch.set(b.history(a.uid).document("blocked-run"), attempted.history.getValue("blocked-run"))
            assertPermissionDenied { mixedBatch.commit().awaitResult() }
            assertEquals(aBefore, a.current().get(Source.SERVER).awaitResult().data)
            assertEquals(setOf("owned-run"), a.history().get(Source.SERVER).awaitResult().documents.map { it.id }.toSet())
            assertFalse(b.current().get(Source.SERVER).awaitResult().exists())
            assertTrue(b.history().get(Source.SERVER).awaitResult().isEmpty)
        }
    }

    private fun newClient(existingEmail: String? = null, newEmail: String? = null): Client {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
            .setProjectId("demo-containment-backup")
            .setApplicationId("1:1234567890:android:0123456789abcdef")
            .setApiKey("fake-api-key-${UUID.randomUUID()}")
            .build(), "backup-test-${UUID.randomUUID()}")
        val host = if (InstrumentationRegistry.getArguments().getString("backupEmulatorAdbReverse") == "true") {
            "127.0.0.1"
        } else {
            "10.0.2.2"
        }
        val auth = FirebaseAuth.getInstance(app).apply { useEmulator(host, 9099) }
        val db = FirebaseFirestore.getInstance(app).apply {
            useEmulator(host, 8080)
            firestoreSettings = FirebaseFirestoreSettings.Builder(firestoreSettings)
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
        val email = existingEmail ?: newEmail ?: "backup-${UUID.randomUUID()}@example.test"
        val password = "emulator-test-password"
        val client = Client(app, auth, db, email)
        clients += client
        val authTask = if (existingEmail == null) auth.createUserWithEmailAndPassword(email, password)
        else auth.signInWithEmailAndPassword(email, password)
        authTask.awaitResult(timeoutSeconds = 30)
        assertFalse(checkNotNull(auth.currentUser).isAnonymous)
        return client
    }

    private suspend fun assertPermissionDenied(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected PERMISSION_DENIED")
        } catch (error: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, error.code)
        }
    }

    private fun completion(
        source: BackupSource,
        runId: String,
        base: Long?,
        completedAt: Long = 100L,
    ): GameBackupRequest {
        val completed = completedRun(source, runId, completedAt)
        val snapshot = RunProgress(
            LocalRunOwner(source.localOwnerId), CurrentRun.Completed(runId),
            mapOf(runId to completed), revision = (base ?: 0L) + 1,
        )
        return GameBackupRequest(source, UUID.randomUUID().toString(), base, snapshot, setOf(runId))
    }

    private fun completedRun(source: BackupSource, runId: String, completedAt: Long): CompletedRun {
        val initial = RunProgressMapping.restore(RunProgressData(localOwnerId = source.localOwnerId,
            activeRun = StoredRunFacts(
                runId, tutorialCompleted = true, p1Completed = true, firstRecordViewed = true,
                choices = DialogueId.entries.map { StoredChatChoice(it.name, ChoiceId.A.name) },
            ),
        ))
        val facts = initial.currentFacts.copy(
            evidence = RunEvidence(requiredProgressCompleted = true, finalOperationCompleted = true),
            finalChoice = FinalChoice.RESET,
        )
        val ending = EndingRules.evaluate(facts.endingInput()) as EndingResult.Determined
        return CompletedRun(facts, ending.score, ending.ending, completedAt)
    }

    private class Client(val app: FirebaseApp, val auth: FirebaseAuth, val db: FirebaseFirestore, val email: String) {
        val uid get() = checkNotNull(auth.currentUser).uid
        val remote = FirestoreGameBackupRemote(db, auth)
        fun source() = BackupSource(uid, "local-owner", "backup-source")
        fun current(userId: String = uid) = db.collection("users").document(userId).collection("game_saves").document("current")
        fun history(userId: String = uid) = db.collection("users").document(userId).collection("ending_history")
    }

    private fun <T> Task<T>.awaitResult(timeoutSeconds: Long = 12): T = try {
        Tasks.await(this, timeoutSeconds, TimeUnit.SECONDS)
    } catch (error: ExecutionException) {
        throw error.cause ?: error
    }
}
