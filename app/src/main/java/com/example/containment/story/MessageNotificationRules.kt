package com.example.containment.story

/** Pending bodies remain unread after banner presentation. */
object MessageNotificationRules {
    fun next(facts: RunFacts): MessageId? = facts.wip.pendingMessages.firstOrNull {
        facts.notificationMask and (1 shl it.ordinal) == 0
    }
}
