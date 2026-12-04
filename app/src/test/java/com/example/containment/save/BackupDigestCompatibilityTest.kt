package com.example.containment.save

import com.example.containment.story.*
import org.junit.Assert.*
import org.junit.Test

class BackupDigestCompatibilityTest {
    @Test fun schemaOneMapKeysKeepTheirOriginalTypedEncoding() {
        assertEquals("52ba58934386d155d6ac8c80e9636d9fa324ab2e4b0344d5f5365aa523f63a0c",
            backupDigest(mapOf("field" to 1L)))
    }

    @Test fun gameBackupsKeepExistingWireFieldsWithoutPresentationState() {
        val run = HistoricalRunFixtures.active()
        val payload = GameBackupPayload(BackupSource("test-user", run.owner.id, "source"), run)
        assertEquals(8, RunProgressData.SCHEMA_VERSION)
        assertEquals(6L, payload.current["local_schema_version"])
        val facts = payload.current["active_facts"] as Map<*, *>
        assertFalse(facts.containsKey("notification_mask"))
        assertFalse(facts.containsKey("p4_result_viewed"))
        assertFalse(MessageId.entries.any { it.name == "FOURTH_UNKNOWN_MESSAGE" })
    }

    @Test fun confirmedDialogueSuppressesUnreadBannerWithoutChangingQueue() {
        val pending = listOf(MessageId.FIRST_UNKNOWN_MESSAGE, MessageId.SECOND_UNKNOWN_MESSAGE)
        val original = RunFacts("run", wip = ProgressSnapshot(pendingMessages = pending))
        val replied = original.copy(record = ChatChoiceRecord(mapOf(DialogueId.D2 to ChoiceId.A)))
        assertEquals(MessageId.FIRST_UNKNOWN_MESSAGE, MessageNotificationRules.next(original))
        assertEquals(MessageId.SECOND_UNKNOWN_MESSAGE, MessageNotificationRules.next(replied))
        assertNull(MessageNotificationRules.next(replied, setOf(MessageId.SECOND_UNKNOWN_MESSAGE)))
        assertEquals(pending, replied.wip.pendingMessages)
        assertEquals(MessageId.FIRST_UNKNOWN_MESSAGE, MessageNotificationRules.next(original, emptySet()))
    }
}
