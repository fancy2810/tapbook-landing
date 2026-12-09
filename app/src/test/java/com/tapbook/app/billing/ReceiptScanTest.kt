package com.tapbook.app.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptScanTest {

    @Test
    fun readsAmountAndRefSkipsRemainingBalance() {
        val fields = ReceiptScan.parseFields(
            """
            Paid to sisay taye
            ETB 10.00
            Remaining balance ETB 900.00
            TN: CHG99881
            """.trimIndent()
        )
        assertEquals(10.0, fields.amount!!, 0.001)
        assertEquals("CHG99881", fields.ref)
        assertTrue(fields.text.contains("sisay taye"))
        assertFalse(fields.text.contains("900.00"))
    }

    @Test
    fun missingRefIsOk() {
        val fields = ReceiptScan.parseFields("sisay taye\nETB 60.00")
        assertEquals(60.0, fields.amount!!, 0.001)
        assertNull(fields.ref)
    }
}
