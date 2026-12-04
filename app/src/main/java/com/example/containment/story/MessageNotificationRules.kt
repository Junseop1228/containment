package com.example.containment.story

/** Banner presentation never changes the unread message queue or game saves. */
object MessageNotificationRules {
    fun next(facts: RunFacts, presented: Set<MessageId> = emptySet()): MessageId? =
        facts.wip.pendingMessages.firstOrNull { message ->
            val reply = when (message) {
                MessageId.FIRST_UNKNOWN_MESSAGE -> DialogueId.D2
                MessageId.SECOND_UNKNOWN_MESSAGE -> DialogueId.D3
                MessageId.THIRD_UNKNOWN_MESSAGE -> DialogueId.D4
            }
            message !in presented && reply !in facts.record.choices
        }
}
