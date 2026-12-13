package com.tapbook.app.pdf

import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.ui.export.ExportKpis
import com.tapbook.app.ui.export.ExportLabels
import com.tapbook.app.ui.export.ReportFormat

/** Input for both Basic Ledger and Professional Account Statement PDFs. */
data class StatementReport(
    val format: ReportFormat,
    val documentId: String,
    val generatedAt: Long,
    val periodLabel: String,
    val currency: String,
    val transactions: List<TransactionEntity>,
    val kpis: ExportKpis,
    val hideNetBalance: Boolean,
    val bankFilterLabel: String,
    val businessName: String,
    val businessAddress: String,
    val labels: ExportLabels,
    val colNumber: String = "#",
    val colNote: String = "Note",
    val colBank: String = "Bank",
    val colDateTime: String = "Date & Time",
    val colCashIn: String = "Cash In",
    val colCashOut: String = "Cash Out"
)
