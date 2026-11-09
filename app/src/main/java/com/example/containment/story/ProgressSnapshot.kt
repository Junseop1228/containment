package com.example.containment.story

import java.util.Collections

/**
 * One immutable view of progress and pending in-game message presentations.
 *
 * The queue is defensively copied and cannot be mutated through a Java or Kotlin
 * mutable-list cast. Historical snapshots remain unchanged after later updates.
 */
class ProgressSnapshot internal constructor(
    val progress: ProgressState = ProgressState(),
    pendingMessages: Collection<MessageId> = emptyList(),
) {
    val pendingMessages: List<MessageId> =
        Collections.unmodifiableList(ArrayList(pendingMessages))
}
