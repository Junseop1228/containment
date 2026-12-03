package com.example.containment.ui

import com.example.containment.judge.OptionalTaskDelivery
import com.example.containment.judge.OptionalTaskEvent
import com.example.containment.judge.OptionalTaskEventSink
import com.example.containment.qr.PublicProfile
import com.example.containment.qr.PublicProfileLookup
import com.example.containment.qr.PublicProfileLookupResult
import com.example.containment.qr.QrPayload
import com.example.containment.qr.QrScannerOutcome
import com.example.containment.qr.QrScannerPort
import com.example.containment.ui.screens.tasks.RecordLinkStateHolder
import com.example.containment.ui.screens.tasks.RecordLinkUiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordLinkStateHolderTest {

    private class FakeScanner(var outcome: QrScannerOutcome = QrScannerOutcome.Cancelled) : QrScannerPort {
        var scanCount = 0
        var deferredOutcome: CompletableDeferred<QrScannerOutcome>? = null

        override suspend fun scan(): QrScannerOutcome {
            scanCount++
            return deferredOutcome?.await() ?: outcome
        }
    }

    private class FakeLookup(var result: PublicProfileLookupResult = PublicProfileLookupResult.NotFound) : PublicProfileLookup {
        var lookupCount = 0
        var queriedUid: String? = null

        override suspend fun find(uid: String): PublicProfileLookupResult {
            lookupCount++
            queriedUid = uid
            return result
        }
    }

    private class FakeSink(var deliveryResult: OptionalTaskDelivery = OptionalTaskDelivery.Delivered(false)) : OptionalTaskEventSink {
        var deliverCount = 0
        var deliveredEvent: OptionalTaskEvent? = null

        override suspend fun deliver(event: OptionalTaskEvent): OptionalTaskDelivery {
            deliverCount++
            deliveredEvent = event
            return deliveryResult
        }
    }

    private val selfUid = "selfUser123"

    @Test
    fun scannerCancelledTransitionsToIdleAndLookupIsNeverCalled() = runBlocking {
        val scanner = FakeScanner(QrScannerOutcome.Cancelled)
        val lookup = FakeLookup()
        val sink = FakeSink()
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(RecordLinkUiState.Idle, stateHolder.state.value)
        assertEquals(1, scanner.scanCount)
        assertEquals(0, lookup.lookupCount)
        assertEquals(0, sink.deliverCount)
    }

    @Test
    fun scannerUnavailableTransitionsToScannerUnavailable() = runBlocking {
        val scanner = FakeScanner(QrScannerOutcome.Unavailable)
        val lookup = FakeLookup()
        val sink = FakeSink()
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(RecordLinkUiState.ScannerUnavailable, stateHolder.state.value)
        assertEquals(1, scanner.scanCount)
        assertEquals(0, lookup.lookupCount)
    }

    @Test
    fun rawInvalidCodeTransitionsToInvalidCodeWithoutLookupOrDelivery() = runBlocking {
        val scanner = FakeScanner(QrScannerOutcome.Scanned("hello"))
        val lookup = FakeLookup()
        val sink = FakeSink()
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(RecordLinkUiState.InvalidCode, stateHolder.state.value)
        assertEquals(0, lookup.lookupCount)
        assertEquals(0, sink.deliverCount)
    }

    @Test
    fun ownCodeTransitionsToOwnCodeWithoutLookup() = runBlocking {
        val ownPayload = QrPayload.encode(selfUid)
        val scanner = FakeScanner(QrScannerOutcome.Scanned(ownPayload))
        val lookup = FakeLookup()
        val sink = FakeSink()
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(RecordLinkUiState.OwnCode, stateHolder.state.value)
        assertEquals(0, lookup.lookupCount)
        assertEquals(0, sink.deliverCount)
    }

    @Test
    fun validCodeWithNotFoundOrLookupUnavailableTransitionsWithoutDelivery() = runBlocking {
        val otherUid = "otherUser123"
        val payload = QrPayload.encode(otherUid)

        // NotFound
        val scanner1 = FakeScanner(QrScannerOutcome.Scanned(payload))
        val lookup1 = FakeLookup(PublicProfileLookupResult.NotFound)
        val sink1 = FakeSink()
        val stateHolder1 = RecordLinkStateHolder(lookup1, sink1, selfUid, alreadyLinked = false, scope = this)

        stateHolder1.startScan(scanner1)
        yield()

        assertEquals(RecordLinkUiState.UnknownAccount, stateHolder1.state.value)
        assertEquals(1, lookup1.lookupCount)
        assertEquals(0, sink1.deliverCount)

        // LookupUnavailable
        val scanner2 = FakeScanner(QrScannerOutcome.Scanned(payload))
        val lookup2 = FakeLookup(PublicProfileLookupResult.Unavailable)
        val sink2 = FakeSink()
        val stateHolder2 = RecordLinkStateHolder(lookup2, sink2, selfUid, alreadyLinked = false, scope = this)

        stateHolder2.startScan(scanner2)
        yield()

        assertEquals(RecordLinkUiState.LookupUnavailable, stateHolder2.state.value)
        assertEquals(1, lookup2.lookupCount)
        assertEquals(0, sink2.deliverCount)
    }

    @Test
    fun validCodeWithFoundProfileAndDeliveredTransitionsToLinked() = runBlocking {
        val otherUid = "otherUser123"
        val payload = QrPayload.encode(otherUid)
        val scanner = FakeScanner(QrScannerOutcome.Scanned(payload))
        val lookup = FakeLookup(PublicProfileLookupResult.Found(PublicProfile(otherUid, "Alice")))
        val sink = FakeSink(OptionalTaskDelivery.Delivered(false))
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(RecordLinkUiState.Linked("Alice"), stateHolder.state.value)
        assertEquals(1, sink.deliverCount)
        assertEquals(OptionalTaskEvent.ExternalRecordLinked(otherUid), sink.deliveredEvent)
    }

    @Test
    fun deliveryFailedTransitionsToRecordFailedThenRetryRecordDeliversWithoutScanningAgain() = runBlocking {
        val otherUid = "otherUser123"
        val payload = QrPayload.encode(otherUid)
        val scanner = FakeScanner(QrScannerOutcome.Scanned(payload))
        val lookup = FakeLookup(PublicProfileLookupResult.Found(PublicProfile(otherUid, "Alice")))
        val sink = FakeSink(OptionalTaskDelivery.Failed("Network timeout"))
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(RecordLinkUiState.RecordFailed("Network timeout"), stateHolder.state.value)
        assertEquals(1, scanner.scanCount)
        assertEquals(1, lookup.lookupCount)
        assertEquals(1, sink.deliverCount)

        // Retry delivery succeeds
        sink.deliveryResult = OptionalTaskDelivery.Delivered(false)
        stateHolder.retryRecord()
        yield()

        assertEquals(RecordLinkUiState.Linked("Alice"), stateHolder.state.value)
        assertEquals(1, scanner.scanCount)
        assertEquals(1, lookup.lookupCount)
        assertEquals(2, sink.deliverCount)
    }

    @Test
    fun rejectedTransitionsToNotAcceptedAndSubsequentStartScanIsIgnored() = runBlocking {
        val otherUid = "otherUser123"
        val payload = QrPayload.encode(otherUid)
        val scanner = FakeScanner(QrScannerOutcome.Scanned(payload))
        val lookup = FakeLookup(PublicProfileLookupResult.Found(PublicProfile(otherUid, "Alice")))
        val sink = FakeSink(OptionalTaskDelivery.Rejected("Already linked in store"))
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(RecordLinkUiState.NotAccepted("Already linked in store"), stateHolder.state.value)

        // Second startScan ignored
        stateHolder.startScan(scanner)
        yield()

        assertEquals(1, scanner.scanCount)
    }

    @Test
    fun alreadyLinkedTrueStartsInLinkedNull() = runBlocking {
        val lookup = FakeLookup()
        val sink = FakeSink()
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = true, scope = this)

        assertEquals(RecordLinkUiState.Linked(null), stateHolder.state.value)
    }

    @Test
    fun secondStartScanWhileFirstIsSuspendedDoesNotScanTwice() = runBlocking {
        val deferred = CompletableDeferred<QrScannerOutcome>()
        val scanner = FakeScanner()
        scanner.deferredOutcome = deferred
        val lookup = FakeLookup()
        val sink = FakeSink()
        val stateHolder = RecordLinkStateHolder(lookup, sink, selfUid, alreadyLinked = false, scope = this)

        stateHolder.startScan(scanner)
        yield()

        assertEquals(1, scanner.scanCount)
        assertEquals(RecordLinkUiState.Scanning, stateHolder.state.value)

        // Second call while Scanning
        stateHolder.startScan(scanner)
        yield()

        assertEquals(1, scanner.scanCount)

        // Complete the first scan
        deferred.complete(QrScannerOutcome.Cancelled)
        yield()

        assertEquals(RecordLinkUiState.Idle, stateHolder.state.value)
    }
}
