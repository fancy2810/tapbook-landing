package com.tapbook.app.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.tapbook.app.sms.NoteText
import com.tapbook.app.sms.PaymentChannel
import com.tapbook.app.ui.export.ReportFormat
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Official PDF engine for the Export sheet.
 * - [ReportFormat.BASIC_LEDGER]: landscape ledger table
 * - [ReportFormat.PROFESSIONAL_STATEMENT]: A4 portrait audit-style statement with KPIs
 * Privacy ([StatementReport.hideNetBalance]) suppresses cumulative balances in both layouts.
 */
class StatementPdfGenerator {

    fun generate(context: Context, report: StatementReport): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val prefix = if (report.format == ReportFormat.PROFESSIONAL_STATEMENT) {
            "tapbook-statement"
        } else {
            "tapbook-ledger"
        }
        val file = File(dir, "$prefix-${System.currentTimeMillis()}.pdf")
        val doc = PdfDocument()
        try {
            when (report.format) {
                ReportFormat.PROFESSIONAL_STATEMENT -> ProfessionalRenderer(doc, report).render()
                ReportFormat.BASIC_LEDGER -> BasicRenderer(doc, report).render()
            }
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }

    private class ProfessionalRenderer(
        private val doc: PdfDocument,
        private val report: StatementReport
    ) {
        private val labels = report.labels
        private val currency = report.currency.ifBlank { "ETB" }
        private val hide = report.hideNetBalance

        private val pageWidth = 595
        private val pageHeight = 842
        private val margin = 36f
        private val footerH = 36f
        private val contentRight = pageWidth - margin
        private val rowH = 20f

        private val brand = 0xFF0B6E4F.toInt()
        private val positive = 0xFF0B6E4F.toInt()
        private val negative = 0xFFB3261E.toInt()

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8F6EE.toInt()
            textSize = 10f
        }
        private val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brand
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1B1B1B.toInt()
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF333333.toInt()
            textSize = 8.5f
        }
        private val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B6B6B.toInt()
            textSize = 8f
        }
        private val kpiValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1B1B1B.toInt()
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val headerBand = Paint().apply { color = brand }
        private val headerFill = Paint().apply { color = 0xFFE8F6EE.toInt() }
        private val kpiFill = Paint().apply { color = 0xFFF7FAF8.toInt() }
        private val stripeFill = Paint().apply { color = 0xFFFAFAFA.toInt() }
        private val border = Paint().apply {
            color = 0xFFB9B4AA.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        private val money = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        private val stamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        private val dateFmt = SimpleDateFormat("dd MMM yyyy  HH:mm", Locale.getDefault())

        private var pageNumber = 0
        private lateinit var page: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var y = margin

        fun render() {
            startPage()
            drawHeader()
            drawMeta()
            drawKpis()
            drawTransactions()
            drawBankSummary()
            finishPage()
        }

        private fun startPage() {
            pageNumber += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }

        private fun finishPage() {
            drawFooter()
            doc.finishPage(page)
        }

        private fun ensureSpace(needed: Float): Boolean {
            if (y + needed <= pageHeight - margin - footerH) return false
            finishPage()
            startPage()
            return true
        }

        private fun drawHeader() {
            val band = 58f
            canvas.drawRect(RectF(0f, 0f, pageWidth.toFloat(), band), headerBand)
            canvas.drawText("TapBook", margin, 26f, titlePaint)
            canvas.drawText(labels.documentTitle, margin, 44f, subtitlePaint)
            y = band + 18f
            if (report.businessName.isNotBlank()) {
                canvas.drawText(fit(report.businessName, headingPaint, contentRight - margin), margin, y, headingPaint)
                y += 13f
            }
            if (report.businessAddress.isNotBlank()) {
                canvas.drawText(fit(report.businessAddress, mutedPaint, contentRight - margin), margin, y, mutedPaint)
                y += 12f
            }
        }

        private fun drawMeta() {
            val lines = listOf(
                "${labels.statementPeriod}: ${report.periodLabel}",
                "${labels.generatedAt}: ${stamp.format(Date(report.generatedAt))}",
                "${labels.documentId}: ${report.documentId}",
                "${labels.bankTitle}: ${report.bankFilterLabel}"
            )
            lines.forEach {
                canvas.drawText(fit(it, bodyPaint, contentRight - margin), margin, y, bodyPaint)
                y += 12f
            }
            if (hide) {
                canvas.drawText(labels.balancesHidden, margin, y, mutedPaint)
                y += 12f
            }
            y += 10f
        }

        private fun drawKpis() {
            section(labels.kpiSummary)
            val cards = buildList {
                if (!hide) add(labels.startingBalance to report.kpis.startingBalance)
                add(labels.totalMoneyIn to report.kpis.totalIn)
                add(labels.totalMoneyOut to report.kpis.totalOut)
                if (!hide) {
                    add(labels.netBalanceChange to report.kpis.netChange)
                    add(labels.closingBalance to report.kpis.closingBalance)
                }
            }
            val gap = 8f
            val cols = if (cards.size <= 3) cards.size else 3
            val cardW = (contentRight - margin - gap * (cols - 1)) / cols
            val cardH = 44f
            cards.chunked(cols).forEach { row ->
                ensureSpace(cardH + 10f)
                row.forEachIndexed { i, (label, value) ->
                    val left = margin + i * (cardW + gap)
                    val rect = RectF(left, y, left + cardW, y + cardH)
                    canvas.drawRect(rect, kpiFill)
                    canvas.drawRect(rect, border)
                    canvas.drawText(fit(label, mutedPaint, cardW - 12f), left + 6f, y + 14f, mutedPaint)
                    val valuePaint = TextPaint(kpiValuePaint).apply {
                        color = when {
                            label == labels.totalMoneyOut -> negative
                            label == labels.totalMoneyIn -> positive
                            value < 0 -> negative
                            else -> positive
                        }
                    }
                    val text = "${money.format(value)} $currency"
                    canvas.drawText(fit(text, valuePaint, cardW - 12f), left + 6f, y + 32f, valuePaint)
                }
                y += cardH + 10f
            }
            y += 6f
        }

        private fun drawTransactions() {
            section(labels.transactions)
            val widths = if (hide) {
                floatArrayOf(28f, 108f, 78f, 150f, 78f, 78f)
            } else {
                floatArrayOf(28f, 100f, 70f, 120f, 70f, 70f, 75f)
            }
            val headers = buildList {
                add(report.colNumber)
                add(report.colDateTime)
                add(report.colBank)
                add(report.colNote)
                add(report.colCashIn)
                add(report.colCashOut)
                if (!hide) add(labels.runningBalance)
            }
            val numeric = if (hide) setOf(4, 5) else setOf(4, 5, 6)
            drawRow(widths, headers, numeric, headingPaint, fill = headerFill)
            if (report.transactions.isEmpty()) {
                drawRow(widths, List(headers.size) { if (it == 3) "—" else "" }, numeric, mutedPaint)
            } else {
                var running = if (hide) 0.0 else report.kpis.startingBalance
                report.transactions.forEachIndexed { index, tx ->
                    if (ensureSpace(rowH)) drawRow(widths, headers, numeric, headingPaint, fill = headerFill)
                    if (tx.isCashIn) running += tx.amount else running -= tx.amount
                    val cells = buildList {
                        add("${index + 1}")
                        add(dateFmt.format(Date(tx.timestamp)))
                        add(PaymentChannel.fromId(tx.channelId).ledgerLabel)
                        add(
                            if (tx.isTransfer) tx.counterpartyName
                            else NoteText.display(tx.reason, tx.payerName, tx.reference).ifBlank { "—" }
                        )
                        add(if (tx.isCashIn) money.format(tx.amount) else "—")
                        add(if (!tx.isCashIn) money.format(tx.amount) else "—")
                        if (!hide) add(money.format(running))
                    }
                    drawRow(
                        widths,
                        cells,
                        numeric,
                        bodyPaint,
                        fill = if (index % 2 == 1) stripeFill else null
                    )
                }
            }
            y += 14f
        }

        private fun drawBankSummary() {
            val byBank = report.transactions
                .groupBy { PaymentChannel.fromId(it.channelId).ledgerLabel }
                .toSortedMap()
            if (byBank.isEmpty()) return
            section(labels.categorySummary)
            val widths = floatArrayOf(200f, 100f, 100f, 100f)
            val headers = listOf(report.colBank, report.colCashIn, report.colCashOut, "Net")
            drawRow(widths, headers, setOf(1, 2, 3), headingPaint, fill = headerFill)
            byBank.forEach { (bank, rows) ->
                if (ensureSpace(rowH)) drawRow(widths, headers, setOf(1, 2, 3), headingPaint, fill = headerFill)
                val inn = rows.filter { it.isRevenue }.sumOf { it.amount }
                val out = rows.filter { it.isExpense }.sumOf { it.amount }
                drawRow(
                    widths,
                    listOf(bank, money.format(inn), money.format(out), money.format(inn - out)),
                    setOf(1, 2, 3),
                    bodyPaint
                )
            }
        }

        private fun section(title: String) {
            ensureSpace(rowH * 2)
            canvas.drawText(fit(title, sectionPaint, contentRight - margin), margin, y + 10f, sectionPaint)
            y += 18f
        }

        private fun drawFooter() {
            val lineY = pageHeight - margin - 16f
            canvas.drawLine(margin, lineY, contentRight, lineY, border)
            val base = pageHeight - margin
            val pageLabel = "${labels.page} $pageNumber"
            val pageW = mutedPaint.measureText(pageLabel)
            canvas.drawText(
                fit(labels.attribution, mutedPaint, contentRight - margin - pageW - 10f),
                margin,
                base,
                mutedPaint
            )
            canvas.drawText(pageLabel, contentRight - pageW, base, mutedPaint)
        }

        private fun drawRow(
            widths: FloatArray,
            cells: List<String>,
            numeric: Set<Int>,
            paint: TextPaint,
            fill: Paint? = null
        ) {
            val top = y
            val rect = RectF(margin, top, margin + widths.sum(), top + rowH)
            if (fill != null) canvas.drawRect(rect, fill)
            canvas.drawRect(rect, border)
            var x = margin
            cells.forEachIndexed { i, raw ->
                val w = widths.getOrElse(i) { 40f }
                if (i > 0) canvas.drawLine(x, top, x, top + rowH, border)
                val text = fit(raw, paint, w - 8f)
                val baseline = top + 14f
                if (i in numeric) {
                    canvas.drawText(text, x + w - 4f - paint.measureText(text), baseline, paint)
                } else {
                    canvas.drawText(text, x + 4f, baseline, paint)
                }
                x += w
            }
            y += rowH
        }

        private fun fit(text: String, paint: TextPaint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            var end = text.length
            while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
            return if (end <= 0) "" else text.substring(0, end) + "…"
        }
    }

    private class BasicRenderer(
        private val doc: PdfDocument,
        private val report: StatementReport
    ) {
        private val labels = report.labels
        private val currency = report.currency.ifBlank { "ETB" }
        private val hide = report.hideNetBalance

        private val pageWidth = 842
        private val pageHeight = 595
        private val margin = 28f
        private val footerH = 28f
        private val rowH = 22f

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0B6E4F.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1B1B1B.toInt()
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF333333.toInt()
            textSize = 9f
        }
        private val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B6B6B.toInt()
            textSize = 8.5f
        }
        private val headerFill = Paint().apply { color = 0xFFE8F6EE.toInt() }
        private val summaryFill = Paint().apply { color = 0xFFF4F1EA.toInt() }
        private val border = Paint().apply {
            color = 0xFF8A857C.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        private val money = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        private val dateFmt = SimpleDateFormat("dd MMM yyyy  HH:mm", Locale.getDefault())

        private var pageNumber = 0
        private lateinit var page: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var y = margin

        private val widths = if (hide) {
            floatArrayOf(36f, 130f, 100f, 220f, 100f, 100f)
        } else {
            floatArrayOf(32f, 118f, 88f, 140f, 82f, 82f, 90f)
        }

        fun render() {
            startPage()
            canvas.drawText("TapBook", margin, y + 14f, titlePaint)
            y += 24f
            if (report.businessName.isNotBlank()) {
                canvas.drawText(report.businessName, margin, y, headingPaint)
                y += 14f
            }
            canvas.drawText(labels.basicLedger, margin, y, headingPaint)
            y += 14f
            canvas.drawText(report.periodLabel, margin, y, mutedPaint)
            y += 12f
            canvas.drawText("${labels.documentId}: ${report.documentId}", margin, y, mutedPaint)
            y += 12f
            if (hide) {
                canvas.drawText(labels.balancesHidden, margin, y, mutedPaint)
                y += 12f
            }
            y += 6f
            drawTable()
            drawSummary()
            finishPage()
        }

        private fun startPage() {
            pageNumber += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }

        private fun finishPage() {
            val pageLabel = "${labels.page} $pageNumber"
            canvas.drawText(pageLabel, pageWidth - margin - mutedPaint.measureText(pageLabel), pageHeight - 12f, mutedPaint)
            doc.finishPage(page)
        }

        private fun ensureSpace(needed: Float): Boolean {
            if (y + needed <= pageHeight - margin - footerH) return false
            finishPage()
            startPage()
            return true
        }

        private fun colLeft(index: Int): Float {
            var x = margin
            for (i in 0 until index) x += widths[i]
            return x
        }

        private fun drawCell(text: String, col: Int, baseline: Float, paint: TextPaint, rightAlign: Boolean) {
            val left = colLeft(col) + 5f
            val right = colLeft(col) + widths[col] - 5f
            val clipped = text.take(28)
            if (rightAlign) {
                canvas.drawText(clipped, right - paint.measureText(clipped), baseline, paint)
            } else {
                canvas.drawText(clipped, left, baseline, paint)
            }
        }

        private fun drawBorder(top: Float, fill: Paint? = null) {
            val right = margin + widths.sum()
            val rect = RectF(margin, top, right, top + rowH)
            if (fill != null) canvas.drawRect(rect, fill)
            canvas.drawRect(rect, border)
            var x = margin
            for (w in widths.dropLast(1)) {
                x += w
                canvas.drawLine(x, top, x, top + rowH, border)
            }
        }

        private fun drawHeader() {
            ensureSpace(rowH)
            drawBorder(y, headerFill)
            val base = y + 15f
            drawCell(report.colNumber, 0, base, headingPaint, false)
            drawCell(report.colDateTime, 1, base, headingPaint, false)
            drawCell(report.colBank, 2, base, headingPaint, false)
            drawCell(report.colNote, 3, base, headingPaint, false)
            drawCell(report.colCashIn, 4, base, headingPaint, true)
            drawCell(report.colCashOut, 5, base, headingPaint, true)
            if (!hide) drawCell(labels.runningBalance, 6, base, headingPaint, true)
            y += rowH
        }

        private fun drawTable() {
            drawHeader()
            var running = if (hide) 0.0 else report.kpis.startingBalance
            report.transactions.forEachIndexed { index, tx ->
                if (ensureSpace(rowH)) drawHeader()
                if (tx.isCashIn) running += tx.amount else running -= tx.amount
                drawBorder(y)
                val base = y + 15f
                drawCell("${index + 1}", 0, base, bodyPaint, false)
                drawCell(dateFmt.format(Date(tx.timestamp)), 1, base, mutedPaint, false)
                drawCell(PaymentChannel.fromId(tx.channelId).ledgerLabel, 2, base, bodyPaint, false)
                drawCell(
                    NoteText.display(tx.reason, tx.payerName, tx.reference).ifBlank { "—" },
                    3,
                    base,
                    bodyPaint,
                    false
                )
                drawCell(if (tx.isCashIn) money.format(tx.amount) else "—", 4, base, bodyPaint, true)
                drawCell(if (!tx.isCashIn) money.format(tx.amount) else "—", 5, base, bodyPaint, true)
                if (!hide) drawCell(money.format(running), 6, base, headingPaint, true)
                y += rowH
            }
        }

        private fun drawSummary() {
            y += 14f
            ensureSpace(rowH * 4)
            canvas.drawText("Summary", margin, y + 12f, headingPaint)
            y += 20f
            val rows = buildList {
                add(labels.totalMoneyIn to "${money.format(report.kpis.totalIn)} $currency")
                add(labels.totalMoneyOut to "${money.format(report.kpis.totalOut)} $currency")
                if (!hide) {
                    add(labels.netBalanceChange to "${money.format(report.kpis.netChange)} $currency")
                    add(labels.closingBalance to "${money.format(report.kpis.closingBalance)} $currency")
                }
            }
            rows.forEach { (label, value) ->
                val rect = RectF(margin, y, margin + 420f, y + rowH)
                canvas.drawRect(rect, summaryFill)
                canvas.drawRect(rect, border)
                canvas.drawText(label, margin + 8f, y + 15f, headingPaint)
                canvas.drawText(value, margin + 240f, y + 15f, bodyPaint)
                y += rowH
            }
        }
    }
}
