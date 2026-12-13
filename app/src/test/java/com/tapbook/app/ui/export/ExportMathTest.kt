package com.tapbook.app.ui.export

import com.tapbook.app.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ExportMathTest {

    private fun tx(amount: Double, direction: String, at: Long = 1_000L) = TransactionEntity(
        timestamp = at,
        amount = amount,
        currency = "ETB",
        payerName = null,
        payerPhone = null,
        senderId = "cbe",
        channelId = "cbe",
        reason = null,
        reference = null,
        tripId = null,
        mode = "SHOP",
        rawSms = "",
        smsHash = "$amount-$direction-$at",
        direction = direction
    )

    @Test
    fun kpisComputeStartingClosingAndNet() {
        val before = listOf(tx(1_000.0, "in", 1), tx(200.0, "out", 2))
        val period = listOf(tx(500.0, "in", 10), tx(50.0, "out", 11))
        val kpis = ExportMath.kpis(before, period)
        assertEquals(800.0, kpis.startingBalance, 0.001)
        assertEquals(500.0, kpis.totalIn, 0.001)
        assertEquals(50.0, kpis.totalOut, 0.001)
        assertEquals(450.0, kpis.netChange, 0.001)
        assertEquals(1_250.0, kpis.closingBalance, 0.001)
        assertEquals(2, kpis.count)
    }

    @Test
    fun privacyModeStillKeepsCashInOutTotals() {
        val period = listOf(tx(100.0, "in"), tx(40.0, "out"))
        val kpis = ExportMath.kpis(emptyList(), period)
        assertEquals(0.0, kpis.startingBalance, 0.001)
        assertEquals(100.0, kpis.totalIn, 0.001)
        assertEquals(40.0, kpis.totalOut, 0.001)
        assertEquals(60.0, kpis.netChange, 0.001)
        assertEquals(60.0, kpis.closingBalance, 0.001)
    }

    @Test
    fun endOfLocalDayIsInclusive() {
        val start = FormattersStart(2026, Calendar.DECEMBER, 12)
        val end = ExportMath.endOfLocalDay(start)
        assertEquals(start + 24L * 60 * 60 * 1000 - 1, end)
    }

    @Test
    fun utcPickerMapsToLocalCalendarDay() {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.MARCH, 15, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val local = ExportMath.localDayFromUtcPicker(utc)
        val cal = Calendar.getInstance().apply { timeInMillis = local }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, cal.get(Calendar.MONTH))
        assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun defaultOptionsPreferProfessionalStatement() {
        val options = ExportOptions()
        assertEquals(ReportFormat.PROFESSIONAL_STATEMENT, options.format)
        assertEquals(ExportPeriodPreset.TODAY, options.period)
        assertTrue(!options.hideNetBalance)
    }

    private fun FormattersStart(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
