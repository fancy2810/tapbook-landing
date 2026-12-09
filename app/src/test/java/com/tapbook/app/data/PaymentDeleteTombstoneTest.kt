package com.tapbook.app.data

import com.tapbook.app.data.local.entity.PaymentDeleteTombstoneEntity
import com.tapbook.app.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentDeleteTombstoneTest {

    @Test
    fun prefersSmsHashKey() {
        val key = PaymentDeleteTombstoneEntity.keyFor(
            smsHash = "abc123",
            reference = "REF99999",
            amount = 10.0,
            timestamp = 1L,
            channelId = "telebirr",
            direction = "in"
        )
        assertEquals("h:abc123", key)
    }

    @Test
    fun fallsBackToReferenceKey() {
        val key = PaymentDeleteTombstoneEntity.keyFor(
            smsHash = "",
            reference = "FT12345",
            amount = 25.5,
            timestamp = 1L,
            channelId = "cbe",
            direction = "in"
        )
        assertEquals("r:FT12345|25.50", key)
        assertEquals("FT12345|25.50", PaymentDeleteTombstoneEntity.referenceKey("ft12345", 25.5))
    }

    @Test
    fun fromTransactionKeepsHashAndReference() {
        val tx = TransactionEntity(
            id = 1,
            timestamp = 1000L,
            amount = 50.0,
            currency = "ETB",
            payerName = "A",
            payerPhone = null,
            senderId = "telebirr",
            channelId = "telebirr",
            reason = null,
            reference = "ABCDE123",
            tripId = null,
            mode = "SHOP",
            rawSms = "x",
            smsHash = "deadbeef",
            source = TransactionEntity.SOURCE_LOCAL,
            direction = "in",
            accountSuffix = ""
        )
        val tomb = PaymentDeleteTombstoneEntity.fromTransaction(tx)
        assertEquals("h:deadbeef", tomb.key)
        assertEquals("deadbeef", tomb.smsHash)
        assertTrue(tomb.referenceKey.startsWith("ABCDE123"))
    }
}
