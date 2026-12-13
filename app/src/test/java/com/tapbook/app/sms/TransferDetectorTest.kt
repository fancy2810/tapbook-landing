package com.tapbook.app.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferDetectorTest {

    @Test
    fun detectsTransferredToTelebirrFromCbe() {
        val result = TransferDetector.detect(
            body = "Dear Customer, you have successfully transferred ETB 500.00 from account 1xxxx1234 to Telebirr.",
            monitored = PaymentChannel.CBE,
            direction = TxDirection.CASH_OUT
        )
        assertTrue(result.isTransfer)
        assertEquals("Telebirr", result.peerLabel)
    }

    @Test
    fun detectsAmharicTelebirrTransfer() {
        val result = TransferDetector.detect(
            body = "ከ አካውንትዎ ወደ ቴሌብር የተላለፈ ETB 200.00 አስተላልፈዋል",
            monitored = PaymentChannel.CBE,
            direction = TxDirection.CASH_OUT
        )
        assertTrue(result.isTransfer)
    }

    @Test
    fun ordinaryPaymentIsNotTransfer() {
        val result = TransferDetector.detect(
            body = "You have sent ETB 100.00 to KEBEDE ALEMU 0912345678. Reason: Shoes.",
            monitored = PaymentChannel.TELEBIRR,
            direction = TxDirection.CASH_OUT
        )
        assertFalse(result.isTransfer)
    }

    @Test
    fun displayLabelUsesDoubleArrow() {
        assertTrue(TransferDetector.displayLabel("Telebirr").contains("Transfer ⇆ Telebirr"))
        assertTrue(TransferDetector.displayLabel("CBE", am = true).contains("ዝውውር ⇆"))
    }

    @Test
    fun parserMarksTransferOnCbeOutbound() {
        val parsed = SmsParser.parse(
            sender = "CBE",
            body = "Dear Customer, you have successfully transferred ETB 1,000.00 from account 1xxxx3645 to account 5xxxx8899 (Telebirr Wallet). Ref: FT123456"
        )
        assertTrue(parsed != null && parsed.isTransfer)
    }
}
