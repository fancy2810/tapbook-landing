package com.tapbook.app.notebook

import com.tapbook.app.data.local.entity.NotebookEntryEntity
import com.tapbook.app.data.local.entity.NotebookEntryKind
import com.tapbook.app.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Plain-text notebook report for Copy / Share to the owner. */
object NotebookReport {

    fun format(
        entries: List<NotebookEntryEntity>,
        title: String,
        kindCredit: String,
        kindDebt: String,
        kindCash: String,
        colProduct: String,
        colQty: String,
        colAmount: String,
        colParty: String,
        colNote: String,
        emptyLabel: String
    ): String {
        if (entries.isEmpty()) return "$title\n\n$emptyLabel"
        val dateFmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
        val body = StringBuilder()
        body.append(title).append('\n')
        body.append("—".repeat(28)).append('\n')
        entries.sortedBy { it.createdAt }.forEachIndexed { index, row ->
            val kindLabel = when (row.entryKind) {
                NotebookEntryKind.CREDIT -> kindCredit
                NotebookEntryKind.DEBT -> kindDebt
                NotebookEntryKind.CASH -> kindCash
            }
            body.append("${index + 1}. [$kindLabel] ").append(dateFmt.format(Date(row.createdAt))).append('\n')
            if (row.partyName.isNotBlank()) {
                body.append("   $colParty: ${row.partyName}").append('\n')
            }
            if (row.productType.isNotBlank()) {
                body.append("   $colProduct: ${row.productType}").append('\n')
            }
            if (row.quantity > 0.0) {
                body.append("   $colQty: ${formatQty(row.quantity)}").append('\n')
            }
            body.append("   $colAmount: ${Formatters.money(row.amount, row.currency)}").append('\n')
            if (row.note.isNotBlank()) {
                body.append("   $colNote: ${row.note}").append('\n')
            }
            body.append('\n')
        }
        val credit = entries.filter { it.entryKind == NotebookEntryKind.CREDIT }.sumOf { it.amount }
        val debt = entries.filter { it.entryKind == NotebookEntryKind.DEBT }.sumOf { it.amount }
        val cash = entries.filter { it.entryKind == NotebookEntryKind.CASH }.sumOf { it.amount }
        val currency = entries.firstOrNull()?.currency ?: "ETB"
        body.append("—".repeat(28)).append('\n')
        body.append("$kindCredit: ${Formatters.money(credit, currency)}\n")
        body.append("$kindDebt: ${Formatters.money(debt, currency)}\n")
        body.append("$kindCash: ${Formatters.money(cash, currency)}\n")
        return body.toString().trimEnd()
    }

    private fun formatQty(qty: Double): String =
        if (qty % 1.0 == 0.0) qty.toLong().toString()
        else String.format(Locale.US, "%.2f", qty)
}
