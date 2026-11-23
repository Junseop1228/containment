package com.example.containment.save

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.containment.story.DataStoreProgressStorage
import com.example.containment.story.HistoricalRunFixtures
import com.example.containment.story.ProgressEvent
import com.example.containment.story.RunProgressCodec
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.rules.Timeout

class AccountLocalSavesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val testTimeout: Timeout = Timeout.seconds(30)

    private fun slotOf(uid: String): String =
        MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    @Test
    fun testSessionSwitching_A_B_A_DataIsIsolatedAndRestoredAcrossRestarts() = runBlocking {
        val dir = folder.newFolder("datastore")
        val saves = AccountLocalSaves(dir)

        val sessionA = SaveSession("uid_A", development = false)
        val sessionB = SaveSession("uid_B", development = false)

        // 1. Select session A & advance progress
        saves.select(sessionA)
        val readyA1 = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_A", readyA1.session.uid)

        val runIdA = readyA1.repository.runProgress.value!!.currentFacts.runId
        readyA1.repository.dispatch(runIdA, ProgressEvent.TutorialCompleted)
        assertTrue(readyA1.repository.snapshot.value.progress.tutorialCompleted)

        // 2. Switch to session B -> fresh save
        saves.select(sessionB)
        val readyB = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_B", readyB.session.uid)
        assertFalse(readyB.repository.snapshot.value.progress.tutorialCompleted)

        // 3. Switch back to session A -> user A's progress restored
        saves.select(sessionA)
        val readyA2 = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_A", readyA2.session.uid)
        assertTrue(readyA2.repository.snapshot.value.progress.tutorialCompleted)

        // 4. Simulate app restart with fresh AccountLocalSaves instance
        saves.close()
        val savesRestart = AccountLocalSaves(dir)

        savesRestart.select(sessionA)
        val readyA3 = savesRestart.state.value as AccountSaveState.Ready
        assertTrue(readyA3.repository.snapshot.value.progress.tutorialCompleted)

        savesRestart.select(sessionB)
        val readyB2 = savesRestart.state.value as AccountSaveState.Ready
        assertFalse(readyB2.repository.snapshot.value.progress.tutorialCompleted)
        savesRestart.close()
    }

    @Test
    fun testGuestSave_ConsentRequiredAndCancellationPreservesGuestSave() = runBlocking {
        val dir = folder.newFolder("datastore_guest")

        // Populate a guest save in progress_data.preferences_pb
        val guestFile = File(dir, "progress_data.preferences_pb")
        val job = Job()
        val guestStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { guestFile }
        )
        guestStore.edit {
            it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
            it[DataStoreProgressStorage.KEY_VERSION] = 1
        }
        job.cancelAndJoin()

        val saves = AccountLocalSaves(dir)
        val session = SaveSession("uid_guest_owner", development = false)

        // Selecting without consent returns ConsentRequired
        saves.select(session)
        assertTrue(saves.state.value is AccountSaveState.ConsentRequired)

        // User cancels / deselects -> Inactive
        saves.select(null)
        assertEquals(AccountSaveState.Inactive, saves.state.value)
        saves.close()

        // Verify guest save is preserved intact on disk
        val checkJob = Job()
        val checkStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + checkJob),
            produceFile = { guestFile }
        )
        val storage = DataStoreProgressStorage(checkStore)
        val restored = storage.inspect("guest_run", "guest_owner")
        assertNotNull(restored)
        assertTrue(restored!!.currentFacts.wip.progress.tutorialCompleted)
        checkJob.cancelAndJoin()
    }

    @Test
    fun testGuestSave_ConsentTransfersGuestSaveToFirstAccount() = runBlocking {
        val dir = folder.newFolder("datastore_transfer")

        // Populate guest save
        val guestFile = File(dir, "progress_data.preferences_pb")
        val job = Job()
        val guestStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { guestFile }
        )
        guestStore.edit {
            it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
            it[DataStoreProgressStorage.KEY_VERSION] = 1
        }
        job.cancelAndJoin()

        val saves = AccountLocalSaves(dir)
        val session1 = SaveSession("uid_1", development = false)

        // 1. Select without consent -> ConsentRequired
        saves.select(session1)
        val request = saves.state.value as AccountSaveState.ConsentRequired

        // 2. Consent given while state is ConsentRequired -> guest save transferred to uid_1
        saves.select(session1, request)
        val ready = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_1", ready.session.uid)
        assertTrue(ready.repository.snapshot.value.progress.tutorialCompleted)

        // Second user session2 gets a clean account save without overwriting uid_1
        val session2 = SaveSession("uid_2", development = false)
        saves.select(session2)
        val ready2 = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_2", ready2.session.uid)
        assertFalse(ready2.repository.snapshot.value.progress.tutorialCompleted)
        saves.close()
    }

    @Test
    fun testSelect_DirectConsentFromInactive_IsIgnored() = runBlocking {
        val dir = folder.newFolder("datastore_direct_consent")
        val saves = AccountLocalSaves(dir)
        val session = SaveSession("uid_1", development = false)

        val request = AccountSaveState.ConsentRequired(session, "unknown-request")
        saves.select(session, request)
        assertEquals(AccountSaveState.Inactive, saves.state.value)
        saves.close()
    }

    @Test
    fun testSelect_StaleConsentAfterCancelOrAccountSwitch_IsIgnored() = runBlocking {
        val dir = folder.newFolder("datastore_stale_consent")

        val guestFile = File(dir, "progress_data.preferences_pb")
        val job = Job()
        val guestStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { guestFile }
        )
        guestStore.edit {
            it[DataStoreProgressStorage.KEY_TUTORIAL_COMPLETED] = true
            it[DataStoreProgressStorage.KEY_VERSION] = 1
        }
        job.cancelAndJoin()

        val saves = AccountLocalSaves(dir)
        val sessionA = SaveSession("uid_A", development = false)
        val sessionB = SaveSession("uid_B", development = false)

        // 1. Trigger ConsentRequired for sessionA
        saves.select(sessionA)
        val request = saves.state.value as AccountSaveState.ConsentRequired

        // 2. User cancels -> Inactive
        saves.select(null)
        assertEquals(AccountSaveState.Inactive, saves.state.value)

        // 3. Stale consent call for sessionA arrives while state is Inactive -> Ignored!
        saves.select(sessionA, request)
        assertEquals(AccountSaveState.Inactive, saves.state.value)

        // 4. Switch to sessionB
        saves.select(sessionB)
        assertTrue(saves.state.value is AccountSaveState.ConsentRequired)

        // 5. Stale consent call for sessionA arrives while state is ConsentRequired(sessionB) -> Ignored!
        saves.select(sessionA, request)
        assertEquals(sessionB, (saves.state.value as AccountSaveState.ConsentRequired).session)

        saves.close()
    }

    @Test
    fun testSameUidRelogin_RejectsOldGuestConsentAndImportsOnce() = runBlocking {
        val dir = folder.newFolder("datastore_same_uid_consent")
        val guestFile = File(dir, "progress_data.preferences_pb")
        val guestRun = HistoricalRunFixtures.active()
        val seedJob = Job()
        try {
            val guestStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + seedJob)
            ) { guestFile }
            DataStoreProgressStorage(guestStore).installIfEmpty(guestRun)
        } finally {
            seedJob.cancelAndJoin()
        }
        val originalGuest = guestFile.readBytes()
        val session = SaveSession("uid_A", development = false)
        val accountFile = File(dir, "account_${slotOf(session.uid)}.preferences_pb")
        val bindingsFile = File(dir, "account_bindings.preferences_pb")
        val saves = AccountLocalSaves(dir)
        try {
            saves.select(session)
            val first = saves.state.value as AccountSaveState.ConsentRequired
            saves.select(null)
            assertEquals(AccountSaveState.Inactive, saves.state.value)
            saves.select(session.copy())
            val second = saves.state.value as AccountSaveState.ConsentRequired
            assertEquals(first.session, second.session)
            assertNotEquals(first.requestId, second.requestId)

            saves.select(session, first)
            assertSame(second, saves.state.value)
            assertArrayEquals(originalGuest, guestFile.readBytes())
            assertFalse(bindingsFile.exists())
            assertFalse(accountFile.exists())

            saves.select(session, second)
            val ready = saves.state.value as AccountSaveState.Ready
            assertEquals(session, ready.session)
            assertArrayEquals(
                RunProgressCodec.encode(guestRun),
                RunProgressCodec.encode(checkNotNull(ready.repository.runProgress.value))
            )
            val imported = accountFile.readBytes()
            val bindings = bindingsFile.readBytes()
            saves.select(session, second)
            assertSame(ready, saves.state.value)
            assertArrayEquals(imported, accountFile.readBytes())
            assertArrayEquals(bindings, bindingsFile.readBytes())
            assertArrayEquals(originalGuest, guestFile.readBytes())
        } finally {
            saves.close()
        }
    }

    @Test
    fun testInterruptedTransfer_Point1_ReservationSavedBeforeTargetWritten_SameAccountRestores_OtherAccountBlocked() = runBlocking {
        val dir = folder.newFolder("datastore_interrupted_p1")

        // 1. Setup guest save
        val sampleRun = HistoricalRunFixtures.active()
        val guestPayload = RunProgressCodec.encode(sampleRun)

        val guestFile = File(dir, "progress_data.preferences_pb")
        val job1 = Job()
        val guestStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job1),
            produceFile = { guestFile }
        )
        DataStoreProgressStorage(guestStore).installIfEmpty(sampleRun)
        job1.cancelAndJoin()

        // 2. Simulate Interruption Point ①: guestUid and transfer written to account_bindings, target file not created
        val bindingsFile = File(dir, "account_bindings.preferences_pb")
        val job2 = Job()
        val bindingsStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job2),
            produceFile = { bindingsFile }
        )
        bindingsStore.edit {
            it[stringPreferencesKey("guest_uid")] = "uid_A"
            it[byteArrayPreferencesKey("transfer")] = guestPayload
        }
        job2.cancelAndJoin()

        // 3. Re-open app & select sessionA (same account) -> resumes and installs transfer!
        val saves = AccountLocalSaves(dir)
        val sessionA = SaveSession("uid_A", development = false)
        saves.select(sessionA)

        val readyA = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_A", readyA.session.uid)
        assertArrayEquals(
            guestPayload,
            RunProgressCodec.encode(checkNotNull(readyA.repository.runProgress.value))
        )

        // 4. Switch to sessionB (different account) -> receives clean save, blocked from taking sessionA's guest save
        val sessionB = SaveSession("uid_B", development = false)
        saves.select(sessionB)
        val readyB = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_B", readyB.session.uid)
        assertFalse(readyB.repository.runProgress.value!!.currentFacts.wip.progress.tutorialCompleted)

        saves.close()
    }

    @Test
    fun testInterruptedTransfer_Point2_TargetWrittenBeforeBindingCommitted_SameAccountRestores_OtherAccountBlocked() = runBlocking {
        val dir = folder.newFolder("datastore_interrupted_p2")

        val sampleRun = HistoricalRunFixtures.active()
        val guestPayload = RunProgressCodec.encode(sampleRun)

        // 1. Setup target save written for uid_A
        val slotA = slotOf("uid_A")
        val accountAFile = File(dir, "account_$slotA.preferences_pb")
        val job1 = Job()
        val accountAStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job1),
            produceFile = { accountAFile }
        )
        DataStoreProgressStorage(accountAStore).installIfEmpty(sampleRun)
        job1.cancelAndJoin()

        // 2. Simulate Interruption Point ②: guestUid and transfer present in registry, owner_slotA not yet written
        val bindingsFile = File(dir, "account_bindings.preferences_pb")
        val job2 = Job()
        val bindingsStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job2),
            produceFile = { bindingsFile }
        )
        bindingsStore.edit {
            it[stringPreferencesKey("guest_uid")] = "uid_A"
            it[byteArrayPreferencesKey("transfer")] = guestPayload
        }
        job2.cancelAndJoin()

        // 3. Re-open app & select sessionA -> finishes binding, preserves target save
        val saves = AccountLocalSaves(dir)
        val sessionA = SaveSession("uid_A", development = false)
        saves.select(sessionA)

        val readyA = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_A", readyA.session.uid)
        assertArrayEquals(
            guestPayload,
            RunProgressCodec.encode(checkNotNull(readyA.repository.runProgress.value))
        )

        // 4. Switch to sessionB -> gets clean save, does not overwrite sessionA's save
        val sessionB = SaveSession("uid_B", development = false)
        saves.select(sessionB)
        val readyB = saves.state.value as AccountSaveState.Ready
        assertEquals("uid_B", readyB.session.uid)
        assertFalse(readyB.repository.runProgress.value!!.currentFacts.wip.progress.tutorialCompleted)

        saves.close()
    }
}
