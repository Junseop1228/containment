package com.example.containment.story

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * Versioned, length-prefixed binary format used by the existing Preferences storage adapter.
 * No Java object serialization or delimiter parsing. Uses only JVM/Android core APIs.
 */
object RunProgressCodec {
    private const val MAGIC = 0x4354524E
    private const val MAX_BYTES = 1_048_576
    private const val MAX_ENTRIES = 1_000
    private const val MAX_TEXT = 256

    private fun malformed(): Nothing = throw InvalidRunDataException(RunDataError.MALFORMED_FORMAT)

    fun encode(progress: RunProgress): ByteArray {
        val data = RunProgressMapping.store(progress)
        val bytes = LimitedByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(data.schemaVersion)
            out.text(data.localOwnerId)
            out.writeBoolean(data.activeRun != null)
            if (data.activeRun != null) out.facts(data.activeRun)
            else out.text(data.completedRunReference!!)
            out.items(data.completedRuns) {
                facts(it.facts)
                writeInt(it.trust)
                writeInt(it.control)
                text(it.ending)
                writeLong(it.completedAtMillis)
            }
            out.writeLong(data.revision)
            out.writeBoolean(data.lastStart != null)
            data.lastStart?.let {
                out.text(it.requestId)
                out.text(it.expectedRunId)
                out.text(it.newRunId)
            }
            // v4 tail: IDs whose run facts contain an explicitly confirmed introduction read.
            val readRuns = listOfNotNull(data.activeRun?.takeIf { it.introMessageRead }?.runId) +
                data.completedRuns.filter { it.facts.introMessageRead }.map { it.facts.runId }
            out.items(readRuns.sorted()) { text(it) }
            // v5 tail: per-run P2 facts, absent entries mean both facts are unconfirmed.
            val p2Runs = listOfNotNull(data.activeRun) + data.completedRuns.map { it.facts }
            out.items(p2Runs.filter { it.p2Completed || it.secondRecordViewed }.sortedBy { it.runId }) {
                text(it.runId)
                writeBoolean(it.p2Completed)
                writeBoolean(it.secondRecordViewed)
            }
            // v6 tail: per-run P3 facts, absent entries mean both facts are unconfirmed.
            val p3Runs = listOfNotNull(data.activeRun) + data.completedRuns.map { it.facts }
            out.items(p3Runs.filter { it.p3Completed || it.thirdRecordViewed }.sortedBy { it.runId }) {
                text(it.runId)
                writeBoolean(it.p3Completed)
                writeBoolean(it.thirdRecordViewed)
            }
            // v7 tail: verified account evidence, independent of archived run facts.
            out.writeBoolean(data.accountEvidence.weatherClueOwned)
            out.writeBoolean(data.accountEvidence.otherRecordLinked)
            // v8 tail: run IDs with a confirmed P4 answer.
            val p4Runs = p3Runs.filter { it.p4Completed }.map { it.runId }
            out.items(p4Runs.sorted()) { text(it) }
            // v9 tail: run IDs with confirmed P4 result viewed.
            val p4ResultRuns = p3Runs.filter { it.p4ResultViewed }.map { it.runId }
            out.items(p4ResultRuns.sorted()) { text(it) }
            out.items(p3Runs.filter { it.notificationMask != 0 }.sortedBy { it.runId }) {
                text(it.runId)
                writeInt(it.notificationMask)
            }
        }
        return bytes.toByteArray()
    }

    fun decode(bytes: ByteArray): RunProgress {
        if (bytes.size > MAX_BYTES) malformed()
        try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                if (input.readInt() != MAGIC) malformed()
                val version = input.readInt()
                if (version !in 2..RunProgressData.SCHEMA_VERSION) {
                    throw InvalidRunDataException(RunDataError.UNSUPPORTED_SCHEMA)
                }
                val owner = input.text()
                val active = input.flag()
                val facts = if (active) input.facts() else null
                val reference = if (active) null else input.text()
                val completed = input.items {
                    StoredCompletedRun(facts(), readInt(), readInt(), text(), readLong())
                }
                val revision = if (version >= 3) input.readLong() else 0L
                val receipt = if (version >= 3 && input.flag()) {
                    RunStartReceipt(input.text(), input.text(), input.text())
                } else null
                val readRuns = if (version >= 4) input.items { text() } else emptyList()
                if (readRuns.distinct().size != readRuns.size) malformed()
                val knownRuns = listOfNotNull(facts?.runId) + completed.map { it.facts.runId }
                if (readRuns.any { it !in knownRuns }) malformed()
                val p2Runs = if (version >= 5) input.items { Triple(text(), flag(), flag()) } else emptyList()
                if (p2Runs.map { it.first }.distinct().size != p2Runs.size ||
                    p2Runs.any { it.first !in knownRuns }
                ) malformed()
                val p2ById = p2Runs.associate { it.first to (it.second to it.third) }
                val p3Runs = if (version >= 6) input.items { Triple(text(), flag(), flag()) } else emptyList()
                if (p3Runs.map { it.first }.distinct().size != p3Runs.size ||
                    p3Runs.any { it.first !in knownRuns }
                ) malformed()
                val p3ById = p3Runs.associate { it.first to (it.second to it.third) }
                val accountEvidence = if (version >= 7) AccountEndingConditions(input.flag(), input.flag())
                    else AccountEndingConditions()
                val p4Runs = if (version >= 8) input.items { text() } else emptyList()
                val p4ById = p4Runs.toSet()
                if (p4ById.size != p4Runs.size || p4ById.any { it !in knownRuns }) malformed()
                val p4ResultRuns = if (version >= 9) input.items { text() } else emptyList()
                val p4ResultById = p4ResultRuns.toSet()
                if (p4ResultById.size != p4ResultRuns.size || p4ResultById.any { it !in knownRuns }) malformed()
                val notifications = if (version >= 9) input.items { text() to readInt() } else emptyList()
                if (notifications.map { it.first }.distinct().size != notifications.size ||
                    notifications.any { it.first !in knownRuns }) malformed()
                val notificationById = notifications.toMap()
                fun restored(data: StoredRunFacts) = data.copy(
                    introMessageRead = data.runId in readRuns,
                    p2Completed = p2ById[data.runId]?.first ?: false,
                    secondRecordViewed = p2ById[data.runId]?.second ?: false,
                    p3Completed = p3ById[data.runId]?.first ?: false,
                    thirdRecordViewed = p3ById[data.runId]?.second ?: false,
                    p4Completed = data.runId in p4ById,
                    p4ResultViewed = data.runId in p4ResultById,
                    notificationMask = notificationById[data.runId] ?: 0,
                )
                if (input.available() != 0) malformed()
                return RunProgressMapping.restore(
                    RunProgressData(
                        version, owner,
                        facts?.let { restored(it) }, reference,
                        completed.map { it.copy(facts = restored(it.facts)) },
                        revision, receipt, accountEvidence,
                    ),
                )
            }
        } catch (error: IOException) {
            malformed()
        }
    }

    private fun DataOutputStream.text(value: String) {
        if (value.length > MAX_TEXT) malformed()
        writeUTF(value)
    }

    private fun DataInputStream.text(): String {
        val byteCount = readUnsignedShort()
        // Modified UTF-8 uses at most three bytes per UTF-16 code unit.
        // Reject the declared length before allocating or reading the payload.
        if (byteCount > MAX_TEXT * 3 || byteCount > available()) malformed()
        val encoded = ByteArray(byteCount + 2)
        encoded[0] = (byteCount ushr 8).toByte()
        encoded[1] = byteCount.toByte()
        readFully(encoded, 2, byteCount)
        return DataInputStream(ByteArrayInputStream(encoded)).readUTF()
            .also { if (it.length > MAX_TEXT) malformed() }
    }

    private class LimitedByteArrayOutputStream : ByteArrayOutputStream() {
        override fun write(value: Int) {
            if (count >= MAX_BYTES) malformed()
            super.write(value)
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            if (length < 0 || length > MAX_BYTES - count) malformed()
            super.write(bytes, offset, length)
        }
    }

    private fun DataInputStream.flag(): Boolean = when (readUnsignedByte()) {
        0 -> false
        1 -> true
        else -> malformed()
    }

    private fun <T> DataOutputStream.items(values: List<T>, write: DataOutputStream.(T) -> Unit) {
        if (values.size > MAX_ENTRIES) malformed()
        writeInt(values.size)
        values.forEach { write.invoke(this, it) }
    }

    private fun <T> DataInputStream.items(read: DataInputStream.() -> T): List<T> {
        val count = readInt()
        if (count !in 0..MAX_ENTRIES) malformed()
        return List(count) { read.invoke(this) }
    }

    private fun DataOutputStream.facts(data: StoredRunFacts) {
        text(data.runId)
        writeBoolean(data.tutorialCompleted)
        writeBoolean(data.p1Completed)
        writeBoolean(data.firstRecordViewed)
        items(data.pendingMessages) { text(it) }
        items(data.choices) { text(it.dialogue); text(it.choice) }
        items(data.specialChoices) { text(it) }
        items(data.discoveredAtStart) { text(it) }
        writeBoolean(data.evidence.weatherClue)
        writeBoolean(data.evidence.otherRecordLinked)
        writeBoolean(data.evidence.locationTaskCompleted)
        writeBoolean(data.evidence.requiredProgressCompleted)
        writeBoolean(data.evidence.finalOperationCompleted)
        writeBoolean(data.finalChoice != null)
        data.finalChoice?.let { text(it) }
        writeInt(data.scoreRulesVersion)
        writeInt(data.endingRulesVersion)
    }

    private fun DataInputStream.facts(): StoredRunFacts {
        val runId = text()
        val tutorial = flag()
        val p1 = flag()
        val record = flag()
        val messages = items { text() }
        val choices = items { StoredChatChoice(text(), text()) }
        val special = items { text() }
        val history = items { text() }
        val evidence = RunEvidence(flag(), flag(), flag(), flag(), flag())
        val finalChoice = if (flag()) text() else null
        return StoredRunFacts(
            runId, tutorial, p1, record, messages, choices, special, history,
            evidence, finalChoice, readInt(), readInt(),
        )
    }
}
