package com.tapbook.app.pdf

import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.sms.PaymentChannel
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfReport(
    val title: String,
    val periodLabel: String,
    val currency: String,
    val transactions: List<TransactionEntity>,
    val previousBalance: Double = 0.0,
    val colNumber: String = "#",
    val colNote: String = "Note",
    val colBank: String = "Bank",
    val colDateTime: String = "Date & Time",
    val colCashIn: String = "Cash In",
    val colCashOut: String = "Cash Out",
    val colBalance: String = "Balance",
    val totalCashIn: String = "Total Cash In",
    val totalCashOut: String = "Total Cash Out",
    val previousBalanceLabel: String = "Previous Balance",
    val bankSummary: String = "By bank / wallet",
    val businessName: String = "",
    val businessAddress: String = ""
)

class PdfReportGenerator {

    fun generate(context: Context, report: PdfReport): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "tapbook-${System.currentTimeMillis()}.pdf")

        val pageWidth = 842
        val pageHeight = 595
        val margin = 28f
        val doc = PdfDocument()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0B6E4F.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1B1B1B.toInt()
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF333333.toInt()
            textSize = 9f
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B6B6B.toInt()
            textSize = 8.5f
        }
        val headerFill = Paint().apply { color = 0xFFE8F6EE.toInt() }
        val summaryFill = Paint().apply { color = 0xFFF4F1EA.toInt() }
        val border = Paint().apply {
            color = 0xFF8A857C.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val money = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val dateFmt = SimpleDateFormat("dd MMM yyyy  HH:mm", Locale.getDefault())
        val currency = report.currency.ifBlank { "ETB" }

        val tableLeft = margin
        val tableRight = pageWidth - margin
        // # | Date | Bank | Note | Cash In | Cash Out | Balance
        val widths = floatArrayOf(32f, 118f, 88f, 140f, 82f, 82f, 90f)
        val rowH = 22f

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            doc.finishPage(page)
            pageNumber += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) newPage()
        }

        fun colLeft(index: Int): Float {
            var x = tableLeft
            for (i in 0 until index) x += widths[i]
            return x
        }

        fun drawCellText(text: String, col: Int, baseline: Float, paint: TextPaint, rightAlign: Boolean = false) {
            val left = colLeft(col) + 5f
            val right = colLeft(col) + widths[col] - 5f
            val clipped = text.take(26)
            if (rightAlign) {
                canvas.drawText(clipped, right - paint.measureText(clipped), baseline, paint)
            } else {
                canvas.drawText(clipped, left, baseline, paint)
            }
        }

        fun drawRowBorder(top: Float, height: Float, fill: Paint? = null) {
            val rect = RectF(tableLeft, top, tableRight, top + height)
            if (fill != null) canvas.drawRect(rect, fill)
            canvas.drawRect(rect, border)
            var x = tableLeft
            for (w in widths.dropLast(1)) {
                x += w
                canvas.drawLine(x, top, x, top + height, border)
            }
        }

        fun drawTableHeader() {
            ensureSpace(rowH)
            val headerTop = y
            drawRowBorder(headerTop, rowH, headerFill)
            val headerBase = headerTop + 15f
            drawCellText(report.colNumber, 0, headerBase, headingPaint)
            drawCellText(report.colDateTime, 1, headerBase, headingPaint)
            drawCellText(report.colBank, 2, headerBase, headingPaint)
            drawCellText(report.colNote, 3, headerBase, headingPaint)
            drawCellText(report.colCashIn, 4, headerBase, headingPaint, rightAlign = true)
            drawCellText(report.colCashOut, 5, headerBase, headingPaint, rightAlign = true)
            drawCellText(report.colBalance, 6, headerBase, headingPaint, rightAlign = true)
            y += rowH
        }

        canvas.drawText("TapBook", margin, y + 14f, titlePaint)
        y += 24f
        if (report.businessName.isNotBlank()) {
            canvas.drawText(report.businessName, margin, y, headingPaint)
            y += 14f
        }
        if (report.businessAddress.isNotBlank()) {
            canvas.drawText(report.businessAddress, margin, y, mutedPaint)
            y += 14f
        }
        canvas.drawText(report.title, margin, y, headingPaint)
        y += 14f
        canvas.drawText(report.periodLabel, margin, y, mutedPaint)
        y += 18f

        drawTableHeader()

        var running = 0.0
        val cashInTotal = report.transactions.filter { it.isRevenue }.sumOf { it.amount }
        val cashOutTotal = report.transactions.filter { it.isExpense }.sumOf { it.amount }
        val byBank = report.transactions
            .groupBy { PaymentChannel.fromId(it.channelId).ledgerLabel }
            .toSortedMap()

        if (report.transactions.isEmpty()) {
            ensureSpace(rowH)
            drawRowBorder(y, rowH)
            drawCellText("—", 0, y + 15f, bodyPaint)
            drawCellText("No transactions", 3, y + 15f, mutedPaint)
            y += rowH
        } else {
            report.transactions.forEachIndexed { index, tx ->
                ensureSpace(rowH)
                if (y == margin) {
                    drawTableHeader()
                    ensureSpace(rowH)
                }
                if (tx.isCashIn) running += tx.amount else running -= tx.amount
                val bank = PaymentChannel.fromId(tx.channelId).ledgerLabel
                drawRowBorder(y, rowH)
                val base = y + 15f
                drawCellText("${index + 1}", 0, base, bodyPaint)
                drawCellText(dateFmt.format(Date(tx.timestamp)), 1, base, mutedPaint)
                drawCellText(bank, 2, base, bodyPaint)
                drawCellText(
                    if (tx.isTransfer) {
                        tx.counterpartyName
                    } else {
                        com.tapbook.app.sms.NoteText.display(tx.reason, tx.payerName, tx.reference)
                            .ifBlank { "—" }
                    },
                    3,
                    base,
                    bodyPaint
                )
                drawCellText(
                    if (tx.isRevenue) money.format(tx.amount) else if (tx.isTransfer && tx.isCashIn) money.format(tx.amount) else "—",
                    4,
                    base,
                    bodyPaint,
                    rightAlign = true
                )
                drawCellText(
                    if (tx.isExpense) money.format(tx.amount) else if (tx.isTransfer && !tx.isCashIn) money.format(tx.amount) else "—",
                    5,
                    base,
                    bodyPaint,
                    rightAlign = true
                )
                drawCellText(money.format(running), 6, base, headingPaint, rightAlign = true)
                y += rowH
            }
        }

        y += 16f
        ensureSpace(rowH * 4 + 24f)
        canvas.drawText("Summary", margin, y + 12f, headingPaint)
        y += 20f
        val summaryRows = listOf(
            report.totalCashIn to "${money.format(cashInTotal)} $currency",
            report.totalCashOut to "${money.format(cashOutTotal)} $currency",
            report.colBalance to "${money.format(cashInTotal - cashOutTotal)} $currency"
        )
        val sumLeft = margin
        val sumMid = 280f
        val sumRight = 520f
        summaryRows.forEach { (label, value) ->
            val rect = RectF(sumLeft, y, sumRight, y + rowH)
            canvas.drawRect(rect, summaryFill)
            canvas.drawRect(rect, border)
            canvas.drawLine(sumLeft + sumMid - sumLeft, y, sumLeft + sumMid - sumLeft, y + rowH, border)
            canvas.drawText(label, sumLeft + 8f, y + 15f, headingPaint)
            canvas.drawText(value, sumLeft + 288f, y + 15f, bodyPaint)
            y += rowH
        }

        if (byBank.isNotEmpty()) {
            y += 16f
            ensureSpace(rowH * (byBank.size + 3).toFloat())
            canvas.drawText(report.bankSummary, margin, y + 12f, headingPaint)
            y += 20f
            val bankWidths = floatArrayOf(220f, 120f, 120f)
            fun bankCol(i: Int): Float {
                var x = sumLeft
                for (j in 0 until i) x += bankWidths[j]
                return x
            }
            fun drawBankHeader() {
                val top = y
                val rect = RectF(sumLeft, top, sumLeft + bankWidths.sum(), top + rowH)
                canvas.drawRect(rect, headerFill)
                canvas.drawRect(rect, border)
                var x = sumLeft
                for (w in bankWidths.dropLast(1)) {
                    x += w
                    canvas.drawLine(x, top, x, top + rowH, border)
                }
                canvas.drawText(report.colBank, bankCol(0) + 8f, top + 15f, headingPaint)
                canvas.drawText(report.colCashIn, bankCol(1) + 8f, top + 15f, headingPaint)
                canvas.drawText(report.colCashOut, bankCol(2) + 8f, top + 15f, headingPaint)
                y += rowH
            }
            drawBankHeader()
            byBank.forEach { (bank, txs) ->
                ensureSpace(rowH)
                if (y == margin) {
                    drawBankHeader()
                }
                val inn = txs.filter { it.isCashIn }.sumOf { it.amount }
                val out = txs.filter { !it.isCashIn }.sumOf { it.amount }
                val top = y
                val rect = RectF(sumLeft, top, sumLeft + bankWidths.sum(), top + rowH)
                canvas.drawRect(rect, border)
                var x = sumLeft
                for (w in bankWidths.dropLast(1)) {
                    x += w
                    canvas.drawLine(x, top, x, top + rowH, border)
                }
                canvas.drawText(bank.take(28), bankCol(0) + 8f, top + 15f, bodyPaint)
                canvas.drawText("${money.format(inn)} $currency", bankCol(1) + 8f, top + 15f, bodyPaint)
                canvas.drawText("${money.format(out)} $currency", bankCol(2) + 8f, top + 15f, bodyPaint)
                y += rowH
            }
        }

        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }
}
