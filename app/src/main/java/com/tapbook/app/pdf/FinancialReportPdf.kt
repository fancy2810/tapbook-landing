package com.tapbook.app.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A4 portrait Financial Report: header, Daily/Weekly/Monthly/Yearly summary table,
 * per-period bank breakdown, and a footer with developer attribution on every page.
 * Output lives in cache/reports/ (covered by the FileProvider `reports` path).
 */
class FinancialReportPdf {

    fun generate(context: Context, report: FinancialReport): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "tapbook-financial-${System.currentTimeMillis()}.pdf")
        val doc = PdfDocument()
        try {
            Renderer(doc, report).render()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }

    private class Renderer(private val doc: PdfDocument, private val report: FinancialReport) {
        private val labels = report.labels
        private val currency = report.currency.ifBlank { "ETB" }

        private val pageWidth = 595
        private val pageHeight = 842
        private val margin = 36f
        private val footerHeight = 34f
        private val contentRight = pageWidth - margin
        private val rowH = 22f

        private val brand = 0xFF0B6E4F.toInt()
        private val positive = 0xFF0B6E4F.toInt()
        private val negative = 0xFFB3261E.toInt()

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8F6EE.toInt()
            textSize = 10f
        }
        private val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brand
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1B1B1B.toInt()
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF333333.toInt()
            textSize = 9.5f
        }
        private val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6B6B6B.toInt()
            textSize = 8.5f
        }
        private val headerBand = Paint().apply { color = brand }
        private val headerFill = Paint().apply { color = 0xFFE8F6EE.toInt() }
        private val totalFill = Paint().apply { color = 0xFFF4F1EA.toInt() }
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

        private var pageNumber = 0
        private lateinit var page: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var y = margin

        fun render() {
            startPage()
            drawHeader()
            drawSummary()
            report.periods.forEach { drawBreakdown(it) }
            drawDisclaimer()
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
            if (y + needed <= pageHeight - margin - footerHeight) return false
            finishPage()
            startPage()
            return true
        }

        private fun drawHeader() {
            val bandHeight = 64f
            canvas.drawRect(RectF(0f, 0f, pageWidth.toFloat(), bandHeight), headerBand)
            canvas.drawText("TapBook", margin, 28f, titlePaint)
            canvas.drawText(labels.reportTitle, margin, 48f, subtitlePaint)
            val generated = "${labels.generated}: ${stamp.format(Date(report.generatedAt))}"
            canvas.drawText(generated, contentRight - subtitlePaint.measureText(generated), 48f, subtitlePaint)
            y = bandHeight + 22f
            if (report.businessName.isNotBlank()) {
                canvas.drawText(fit(report.businessName, headingPaint, contentRight - margin), margin, y, headingPaint)
                y += 14f
            }
            if (report.businessAddress.isNotBlank()) {
                canvas.drawText(fit(report.businessAddress, mutedPaint, contentRight - margin), margin, y, mutedPaint)
                y += 13f
            }
            val meta = buildList {
                if (report.accountLabel.isNotBlank()) add("${labels.accountType}: ${report.accountLabel}")
                add("${labels.currency}: $currency")
            }.joinToString("   ·   ")
            canvas.drawText(meta, margin, y, mutedPaint)
            y += 22f
        }

        private fun drawSummary() {
            sectionTitle(labels.summary)
            val widths = floatArrayOf(68f, 155f, 85f, 85f, 85f, 45f)
            val header = listOf(labels.period, labels.range, labels.income, labels.expenses, labels.net, labels.count)
            val numeric = setOf(2, 3, 4, 5)
            drawRow(widths, header, numeric, headingPaint, fill = headerFill)
            report.periods.forEachIndexed { index, p ->
                if (ensureSpace(rowH)) drawRow(widths, header, numeric, headingPaint, fill = headerFill)
                drawRow(
                    widths,
                    listOf(p.label, p.range, amount(p.income), amount(p.expenses), amount(p.net), p.count.toString()),
                    numeric,
                    bodyPaint,
                    fill = if (index % 2 == 1) stripeFill else null,
                    netColumn = 4,
                    netValue = p.net
                )
            }
            y += 18f
        }

        private fun drawBreakdown(p: PeriodFigures) {
            ensureSpace(rowH * 3 + 28f)
            sectionTitle("${labels.breakdown} — ${p.label}")
            canvas.drawText(p.range, margin, y, mutedPaint)
            y += 10f
            val widths = floatArrayOf(210f, 85f, 85f, 88f, 55f)
            val header = listOf(labels.bank, labels.income, labels.expenses, labels.net, labels.count)
            val numeric = setOf(1, 2, 3, 4)
            drawRow(widths, header, numeric, headingPaint, fill = headerFill)
            if (p.byBank.isEmpty()) {
                drawRow(widths, listOf(labels.noActivity, "—", "—", "—", "0"), numeric, mutedPaint)
            } else {
                p.byBank.forEachIndexed { index, row ->
                    if (ensureSpace(rowH)) drawRow(widths, header, numeric, headingPaint, fill = headerFill)
                    drawRow(
                        widths,
                        listOf(row.name, amount(row.income), amount(row.expenses), amount(row.net), row.count.toString()),
                        numeric,
                        bodyPaint,
                        fill = if (index % 2 == 1) stripeFill else null,
                        netColumn = 3,
                        netValue = row.net
                    )
                }
                ensureSpace(rowH)
                drawRow(
                    widths,
                    listOf(labels.total, amount(p.income), amount(p.expenses), amount(p.net), p.count.toString()),
                    numeric,
                    headingPaint,
                    fill = totalFill,
                    netColumn = 3,
                    netValue = p.net
                )
            }
            y += 18f
        }

        private fun drawDisclaimer() {
            val maxWidth = contentRight - margin
            val lines = wrap(labels.disclaimer, mutedPaint, maxWidth)
            ensureSpace(lines.size * 12f + 8f)
            lines.forEach { line ->
                canvas.drawText(line, margin, y, mutedPaint)
                y += 12f
            }
        }

        private fun drawFooter() {
            val lineY = pageHeight - margin - 14f
            canvas.drawLine(margin, lineY, contentRight, lineY, border)
            val base = pageHeight - margin
            val pageLabel = "${labels.page} $pageNumber"
            val pageWidthText = mutedPaint.measureText(pageLabel)
            val attribution = fit(
                report.labels.attribution.ifBlank { "TapBook · ${report.developer}" },
                mutedPaint,
                contentRight - margin - pageWidthText - 12f
            )
            canvas.drawText(attribution, margin, base, mutedPaint)
            canvas.drawText(pageLabel, contentRight - pageWidthText, base, mutedPaint)
        }

        private fun sectionTitle(text: String) {
            ensureSpace(rowH * 2 + 20f)
            canvas.drawText(fit(text, sectionPaint, contentRight - margin), margin, y + 12f, sectionPaint)
            y += 22f
        }

        private fun drawRow(
            widths: FloatArray,
            cells: List<String>,
            numeric: Set<Int>,
            paint: TextPaint,
            fill: Paint? = null,
            netColumn: Int = -1,
            netValue: Double = 0.0
        ) {
            val top = y
            val rect = RectF(margin, top, margin + widths.sum(), top + rowH)
            if (fill != null) canvas.drawRect(rect, fill)
            canvas.drawRect(rect, border)
            var x = margin
            cells.forEachIndexed { i, raw ->
                val w = widths[i]
                if (i > 0) canvas.drawLine(x, top, x, top + rowH, border)
                val cellPaint = if (i == netColumn) {
                    TextPaint(paint).apply { color = if (netValue < 0) negative else positive }
                } else {
                    paint
                }
                val text = fit(raw, cellPaint, w - 10f)
                val baseline = top + 15f
                if (i in numeric) {
                    canvas.drawText(text, x + w - 5f - cellPaint.measureText(text), baseline, cellPaint)
                } else {
                    canvas.drawText(text, x + 5f, baseline, cellPaint)
                }
                x += w
            }
            y += rowH
        }

        private fun amount(value: Double): String = money.format(value)

        private fun fit(text: String, paint: TextPaint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            var end = text.length
            while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
            return if (end <= 0) "" else text.substring(0, end) + "…"
        }

        private fun wrap(text: String, paint: TextPaint, maxWidth: Float): List<String> {
            val lines = mutableListOf<String>()
            var current = StringBuilder()
            text.split(" ").forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                    current = StringBuilder(candidate)
                } else {
                    lines += current.toString()
                    current = StringBuilder(word)
                }
            }
            if (current.isNotEmpty()) lines += current.toString()
            return lines
        }
    }
}
