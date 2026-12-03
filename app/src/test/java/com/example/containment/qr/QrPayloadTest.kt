package com.example.containment.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrPayloadTest {

    @Test
    fun encodeThenParseWithDifferentSelfUidGivesValid() {
        val uid = "user12345"
        val payload = QrPayload.encode(uid)
        val result = QrPayload.parse(payload, selfUid = "otherUser")
        assertEquals(QrScanResult.Valid(uid), result)
    }

    @Test
    fun ownCodeWhenUidEqualsSelfUid() {
        val uid = "myOwnUid123"
        val payload = QrPayload.encode(uid)
        val result = QrPayload.parse(payload, selfUid = "myOwnUid123")
        assertEquals(QrScanResult.OwnCode, result)
    }

    @Test
    fun invalidFormatForInvalidPayloads() {
        val invalidInputs = listOf(
            null,
            "",
            "   ",
            "WRONG:v1:abc",
            "CONTAINMENT:v2:abc",
            "CONTAINMENT:v1:",
            "CONTAINMENT:v1:abc/def",
            "CONTAINMENT:v1:abc-def",
            "CONTAINMENT:v1:" + "a".repeat(129)
        )

        for (input in invalidInputs) {
            val result = QrPayload.parse(input, selfUid = "self")
            assertEquals("Expected InvalidFormat for '$input'", QrScanResult.InvalidFormat, result)
        }
    }

    @Test
    fun length128UidIsValid() {
        val longUid = "A".repeat(128)
        val payload = QrPayload.encode(longUid)
        val result = QrPayload.parse(payload, selfUid = "other")
        assertEquals(QrScanResult.Valid(longUid), result)
    }

    @Test
    fun surroundingWhitespaceIsTrimmed() {
        val uid = "whitespaceUser1"
        val raw = "  \t CONTAINMENT:v1:$uid \n "
        val result = QrPayload.parse(raw, selfUid = "other")
        assertEquals(QrScanResult.Valid(uid), result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun encodeWithInvalidUidThrows() {
        QrPayload.encode("invalid-uid-with-dash")
    }
}
