package com.tapbook.app.sms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceRedactorTest {

    @Test
    fun stripsRemainingAndCurrentBalance() {
        val raw = """
            You have received ETB 250.00 from KEBEDE ALEMU.
            Your remaining balance is ETB 1,200.00
            Current balance: 900
            TN: CHG12345
        """.trimIndent()
        val stripped = BalanceRedactor.strip(raw)
        assertTrue(stripped.contains("250.00"))
        assertTrue(stripped.contains("CHG12345"))
        assertFalse(stripped.contains("1,200.00"))
        assertFalse(stripped.lowercase().contains("remaining balance"))
        assertFalse(stripped.lowercase().contains("current balance"))
    }

    @Test
    fun stripsSameLineRemainingWithoutDroppingCredit() {
        val raw = "Dear Customer, your A/C 1****1520 is credited with ETB 200.00. Your remaining balance is ETB 5,000.00"
        val stripped = BalanceRedactor.strip(raw)
        assertTrue(stripped.contains("200.00"))
        assertTrue(stripped.contains("1520"))
        assertFalse(stripped.contains("5,000.00"))
        assertFalse(stripped.lowercase().contains("remaining"))
    }
}
