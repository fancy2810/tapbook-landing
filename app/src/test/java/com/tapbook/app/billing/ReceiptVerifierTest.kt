package com.tapbook.app.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptVerifierTest {

    private val dest = PaymentReceiverConfig.destination(com.tapbook.app.sms.PaymentChannel.TELEBIRR)

    @Test
    fun underExactOver() {
        assertEquals(ReceiptVerifier.AmountKind.UNDER, ReceiptVerifier.classify(9.0, 10.0))
        assertEquals(ReceiptVerifier.AmountKind.EXACT, ReceiptVerifier.classify(10.0, 10.0))
        assertEquals(ReceiptVerifier.AmountKind.OVER, ReceiptVerifier.classify(20.0, 10.0))
        assertEquals(10.0, ReceiptVerifier.excess(20.0, 10.0), 0.001)
        assertEquals(5.0, ReceiptVerifier.excess(15.0, 10.0), 0.001)
    }

    @Test
    fun receiverNameAndAccount() {
        assertTrue(ReceiptVerifier.matchesReceiver("sisay taye", dest))
        assertTrue(ReceiptVerifier.matchesReceiver("0921261754", dest))
        assertTrue(ReceiptVerifier.matchesReceiver("paid to 1000011633645", PaymentReceiverConfig.destination(com.tapbook.app.sms.PaymentChannel.CBE)))
        assertFalse(ReceiptVerifier.matchesReceiver("random person", dest))
    }

    @Test
    fun recentDateOk() {
        val now = System.currentTimeMillis()
        assertFalse(ReceiptVerifier.dateIsAcceptable(null, now))
        assertTrue(ReceiptVerifier.dateIsAcceptable(now - 60_000, now))
        assertFalse(ReceiptVerifier.dateIsAcceptable(now - 8L * 24 * 60 * 60 * 1000, now))
    }
}
