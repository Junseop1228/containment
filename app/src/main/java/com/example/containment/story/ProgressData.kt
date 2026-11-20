package com.example.containment.story

class UnsupportedSchemaVersionException(val version: Int) :
    IllegalArgumentException("Unsupported schema version: $version (max supported: ${ProgressData.SCHEMA_VERSION})")

class InvalidProgressDataException(message: String) :
    IllegalArgumentException(message)

class LegacyDataFormatException(message: String) :
    IllegalArgumentException(message)

data class ProgressData(
    val version: Int = SCHEMA_VERSION,
    val tutorialCompleted: Boolean = false,
    val p1Completed: Boolean = false,
    val firstRecordViewed: Boolean = false,
    val p2Completed: Boolean = false,
    val secondRecordViewed: Boolean = false,
    val p3Completed: Boolean = false,
    val thirdRecordViewed: Boolean = false,
    val pendingMessages: List<String> = emptyList(),
) {
    @Throws(UnsupportedSchemaVersionException::class, InvalidProgressDataException::class)
    fun toSnapshot(): ProgressSnapshot {
        if (version > SCHEMA_VERSION) {
            throw UnsupportedSchemaVersionException(version)
        }
        // Strict consistency validation: do not fabricate unconfirmed prerequisite facts
        if (p1Completed && !tutorialCompleted) {
            throw InvalidProgressDataException("Inconsistent progress: p1Completed is true but tutorialCompleted is false")
        }
        if (firstRecordViewed && !p1Completed) {
            throw InvalidProgressDataException("Inconsistent progress: firstRecordViewed is true but p1Completed is false")
        }
        if (p2Completed && !firstRecordViewed) {
            throw InvalidProgressDataException("Inconsistent progress: p2Completed is true but firstRecordViewed is false")
        }
        if (secondRecordViewed && !p2Completed) {
            throw InvalidProgressDataException("Inconsistent progress: secondRecordViewed is true but p2Completed is false")
        }
        if (p3Completed && !secondRecordViewed) {
            throw InvalidProgressDataException("Inconsistent progress: p3Completed is true but secondRecordViewed is false")
        }
        if (thirdRecordViewed && !p3Completed) {
            throw InvalidProgressDataException("Inconsistent progress: thirdRecordViewed is true but p3Completed is false")
        }

        val state = ProgressState(
            tutorialCompleted = tutorialCompleted,
            p1Completed = p1Completed,
            firstRecordViewed = firstRecordViewed,
            p2Completed = p2Completed,
            secondRecordViewed = secondRecordViewed,
            p3Completed = p3Completed,
            thirdRecordViewed = thirdRecordViewed,
        )

        // Parse pending messages: preserve order, eliminate duplicates, drop unknown IDs
        val knownPending = mutableListOf<MessageId>()
        for (name in pendingMessages) {
            val id = runCatching { MessageId.valueOf(name) }.getOrNull()
            if (id != null && id !in knownPending) {
                knownPending.add(id)
            }
        }

        return ProgressSnapshot(state, knownPending)
    }

    companion object {
        const val SCHEMA_VERSION = 1
        private const val MESSAGE_DELIMITER = ","

        fun fromSnapshot(snapshot: ProgressSnapshot): ProgressData {
            return ProgressData(
                version = SCHEMA_VERSION,
                tutorialCompleted = snapshot.progress.tutorialCompleted,
                p1Completed = snapshot.progress.p1Completed,
                firstRecordViewed = snapshot.progress.firstRecordViewed,
                p2Completed = snapshot.progress.p2Completed,
                secondRecordViewed = snapshot.progress.secondRecordViewed,
                p3Completed = snapshot.progress.p3Completed,
                thirdRecordViewed = snapshot.progress.thirdRecordViewed,
                pendingMessages = snapshot.pendingMessages.map { it.name }.distinct(),
            )
        }

        fun serializePendingMessages(pendingMessages: List<String>): String {
            return pendingMessages.distinct().joinToString(MESSAGE_DELIMITER)
        }

        fun parsePendingMessages(rawStr: String?): List<String> {
            if (rawStr.isNullOrBlank()) return emptyList()
            return rawStr.split(MESSAGE_DELIMITER)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
    }
}
