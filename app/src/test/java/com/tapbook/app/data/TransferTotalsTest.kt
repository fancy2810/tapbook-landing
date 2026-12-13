package com.tapbook.app.data

import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.sms.TransactionKind
import com.tapbook.app.ui.export.ExportMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferTotalsTest {

    private fun tx(
        amount: Double,
        direction: String,
        kind: String = TransactionKind.NORMAL.id,
        peer: String = ""
    ) = TransactionEntity(
        timestamp = 1_000L,
        amount = amount,
        currency = "ETB",
        payerName = if (kind == TransactionKind.TRANSFER.id) "Transfer ⇆ $peer" else "A",
        payerPhone = null,
        senderId = "cbe",
        channelId = "cbe",
        reason = null,
        reference = null,
        tripId = null,
        mode = "SHOP",
        rawSms = "",
        smsHash = "$amount-$direction-$kind",
        direction = direction,
        txKind = kind,
        transferPeer = peer
    )

    @Test
    fun transfersDoNotInflateIncomeOrExpenses() {
        val rows = listOf(
            tx(500.0, "in"),
            tx(100.0, "out"),
            tx(200.0, "out", TransactionKind.TRANSFER.id, "Telebirr"),
            tx(200.0, "in", TransactionKind.TRANSFER.id, "CBE")
        )
        assertEquals(500.0, rows.filter { it.isRevenue }.sumOf { it.amount }, 0.001)
        assertEquals(100.0, rows.filter { it.isExpense }.sumOf { it.amount }, 0.001)
        val kpis = ExportMath.kpis(emptyList(), rows)
        assertEquals(500.0, kpis.totalIn, 0.001)
        assertEquals(100.0, kpis.totalOut, 0.001)
        assertEquals(400.0, kpis.netChange, 0.001)
    }

    @Test
    fun transferFlagsAndLabel() {
        val t = tx(50.0, "out", TransactionKind.TRANSFER.id, "Telebirr")
        assertTrue(t.isTransfer)
        assertFalse(t.isRevenue)
        assertFalse(t.isExpense)
        assertTrue(t.counterpartyName.contains("Transfer ⇆"))
    }
}
