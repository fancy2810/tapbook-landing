package com.tapbook.app.pdf

import com.tapbook.app.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialSummaryTest {

    private fun tx(amount: Double, direction: String, channel: String, at: Long = 1_000L) = TransactionEntity(
        timestamp = at,
        amount = amount,
        currency = "ETB",
        payerName = null,
        payerPhone = null,
        senderId = channel,
        channelId = channel,
        reason = null,
        reference = null,
        tripId = null,
        mode = "SHOP",
        rawSms = "",
        smsHash = "$channel-$amount-$direction-$at",
        direction = direction
    )

    private val names = mapOf("cbe" to "CBE", "telebirr" to "telebirr")

    @Test
    fun totalsSplitIncomeAndExpenses() {
        val p = FinancialSummary.period(
            "Daily",
            "10 Dec 2026",
            listOf(tx(500.0, "in", "cbe"), tx(200.0, "out", "cbe"), tx(50.0, "in", "telebirr"))
        ) { names.getValue(it) }
        assertEquals(550.0, p.income, 0.001)
        assertEquals(200.0, p.expenses, 0.001)
        assertEquals(350.0, p.net, 0.001)
        assertEquals(3, p.count)
    }

    @Test
    fun bankBreakdownIsGroupedAndSortedByVolume() {
        val p = FinancialSummary.period(
            "Weekly",
            "",
            listOf(tx(50.0, "in", "telebirr"), tx(500.0, "in", "cbe"), tx(200.0, "out", "cbe"))
        ) { names.getValue(it) }
        assertEquals(listOf("CBE", "telebirr"), p.byBank.map { it.name })
        val cbe = p.byBank.first()
        assertEquals(500.0, cbe.income, 0.001)
        assertEquals(200.0, cbe.expenses, 0.001)
        assertEquals(300.0, cbe.net, 0.001)
        assertEquals(2, cbe.count)
    }

    @Test
    fun withinIsInclusiveOfBounds() {
        val rows = listOf(tx(1.0, "in", "cbe", 10), tx(2.0, "in", "cbe", 20), tx(3.0, "in", "cbe", 30))
        assertEquals(listOf(10L, 20L), FinancialSummary.within(rows, 10, 20).map { it.timestamp })
    }

    @Test
    fun emptyReportIsDetected() {
        val empty = FinancialSummary.period("Daily", "", emptyList()) { it }
        val report = FinancialReport("", "", "Personal", "ETB", 0L, listOf(empty))
        assertTrue(report.isEmpty)
        assertTrue(empty.byBank.isEmpty())
        val withData = report.copy(
            periods = listOf(FinancialSummary.period("Daily", "", listOf(tx(1.0, "in", "cbe"))) { it })
        )
        assertFalse(withData.isEmpty)
    }

    @Test
    fun attributionNamesTheDeveloper() {
        assertEquals("Sisay Taye", FinancialReport.DEVELOPER)
        assertTrue(FinancialReportLabels.forLanguage("en").attribution.contains("Sisay Taye"))
        assertTrue(FinancialReportLabels.forLanguage("am").attribution.contains("Sisay Taye"))
    }
}
