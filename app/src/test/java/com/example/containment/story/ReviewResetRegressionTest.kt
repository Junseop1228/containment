package com.example.containment.story

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ReviewResetRegressionTest {
    private class Storage : ProgressStorage {
        var disk: RunProgress? = null
        var cancelNext = false
        var failNext = false
        val attempts = mutableListOf<RunProgress>()

        override suspend fun loadOrMigrate(
            runId: String,
            localOwnerId: String,
        ): RunProgress =
            disk ?: RunProgressMapping.fromV1(
                ProgressData(), runId, localOwnerId,
            ).also { disk = it }

        override suspend fun readCurrent(): RunProgress =
            checkNotNull(disk)

        override suspend fun writeData(
            data: RunProgress,
            expectedRevision: Long,
        ) {
            attempts.add(data)
            if (failNext) {
                failNext = false
                throw java.io.IOException("Injected disk failure")
            }
            if (cancelNext) {
                cancelNext = false
                throw CancellationException("Injected before commit")
            }
            check(disk!!.revision == expectedRevision)
            disk = data
        }
    }

    @Test fun failedCompatibilityResetReusesCandidateAndDoesNotCreateAnotherRun() = runBlocking {
        val storage = Storage()
        var generatedIds = 0
        val repository = ProgressRepository(storage, newId = { "id-${++generatedIds}" })
        try {
            repository.loadInitialData()
            val original = repository.runProgress.value!!
            storage.failNext = true
            assertTrue(repository.resetNewGame() is ProgressResetResult.DiskFailed)
            assertSame(original, repository.runProgress.value)
            val candidate = storage.attempts.single()
            val idsAfterFailure = generatedIds

            assertEquals(ProgressResetResult.Success, repository.resetNewGame())
            assertEquals(2, storage.attempts.size)
            assertSame(candidate, storage.attempts[1])
            assertSame(candidate, repository.runProgress.value)
            assertEquals(idsAfterFailure, generatedIds)
            assertEquals(original.revision + 1, candidate.revision)
            assertEquals(candidate.lastStart, storage.disk!!.lastStart)

            // No subsequent mutation: repeated compatibility call is still the same request.
            assertEquals(ProgressResetResult.Success, repository.resetNewGame())
            assertEquals(2, storage.attempts.size)
            assertSame(candidate, repository.runProgress.value)
            assertEquals(idsAfterFailure, generatedIds)
        } finally {
            repository.close()
        }
    }

    @Test fun newGameAfterReconciledWipMustResetProgress() = runBlocking {
        val storage = Storage()
        val repository = ProgressRepository(storage)

        try {
            repository.loadInitialData()
            assertEquals(ProgressResetResult.Success, repository.resetNewGame())
            val startedId = repository.runProgress.value!!.currentFacts.runId

            storage.cancelNext = true
            try {
                repository.dispatch(startedId, ProgressEvent.TutorialCompleted)
                fail("Expected injected cancellation")
            } catch (_: CancellationException) {
                // Simulate a storage operation cancelled before commit.
            }

            assertTrue(repository.retryLastSave())
            assertTrue(repository.snapshot.value.progress.tutorialCompleted)
            assertTrue(storage.disk!!.currentFacts.wip.progress.tutorialCompleted)

            assertEquals(ProgressResetResult.Success, repository.resetNewGame())

            assertFalse(
                "New game reports Success but retains completed tutorial",
                repository.snapshot.value.progress.tutorialCompleted,
            )
            assertNotEquals(
                startedId,
                repository.runProgress.value!!.currentFacts.runId,
            )
        } finally {
            repository.close()
        }
    }

    @Test fun newGameAfterExplicitStartMustNotReuseOldCompatibilityRequest() = runBlocking {
        val repository = ProgressRepository(Storage())

        try {
            repository.loadInitialData()
            assertEquals(ProgressResetResult.Success, repository.resetNewGame())
            val previous = repository.runProgress.value!!.currentFacts.runId

            assertTrue(
                repository.execute(
                    RunCommand.Start("explicit-request", previous, "explicit-run"),
                ) is RunCommandResult.Committed,
            )

            assertEquals(ProgressResetResult.Success, repository.resetNewGame())
            assertNotEquals(
                "explicit-run",
                repository.runProgress.value!!.currentFacts.runId,
            )
        } finally {
            repository.close()
        }
    }
}
