package com.tapbook.app.pdf

import com.tapbook.app.data.local.entity.TransactionEntity

/** One bank / wallet line inside a period. */
data class BreakdownRow(
    val name: String,
    val income: Double,
    val expenses: Double,
    val count: Int
) {
    val net: Double get() = income - expenses
}

/** Income / expenses for one reporting window (today, this week, this month, this year). */
data class PeriodFigures(
    val label: String,
    val range: String,
    val income: Double,
    val expenses: Double,
    val count: Int,
    val byBank: List<BreakdownRow>
) {
    val net: Double get() = income - expenses
}

data class FinancialReport(
    val businessName: String,
    val businessAddress: String,
    val accountLabel: String,
    val currency: String,
    val generatedAt: Long,
    val periods: List<PeriodFigures>,
    val labels: FinancialReportLabels = FinancialReportLabels.forLanguage("en"),
    val developer: String = DEVELOPER
) {
    val isEmpty: Boolean get() = periods.all { it.count == 0 }

    companion object {
        const val DEVELOPER = "Sisay Taye"
    }
}

object FinancialSummary {

    /** Totals + per-bank breakdown; [bankName] maps a channelId to its display label. */
    fun period(
        label: String,
        range: String,
        transactions: List<TransactionEntity>,
        bankName: (String) -> String
    ): PeriodFigures {
        val income = transactions.filter { it.isRevenue }.sumOf { it.amount }
        val expenses = transactions.filter { it.isExpense }.sumOf { it.amount }
        val byBank = transactions
            .groupBy { bankName(it.channelId) }
            .map { (name, rows) ->
                BreakdownRow(
                    name = name,
                    income = rows.filter { it.isRevenue }.sumOf { it.amount },
                    expenses = rows.filter { it.isExpense }.sumOf { it.amount },
                    count = rows.size
                )
            }
            .sortedWith(compareByDescending<BreakdownRow> { it.income + it.expenses }.thenBy { it.name })
        return PeriodFigures(
            label = label,
            range = range,
            income = income,
            expenses = expenses,
            count = transactions.size,
            byBank = byBank
        )
    }

    /** Rows whose timestamp falls inside [from, to] (inclusive). */
    fun within(transactions: List<TransactionEntity>, from: Long, to: Long): List<TransactionEntity> =
        transactions.filter { it.timestamp in from..to }
}

data class FinancialReportLabels(
    val reportTitle: String,
    val menuLabel: String,
    val menuBody: String,
    val generated: String,
    val accountType: String,
    val currency: String,
    val summary: String,
    val period: String,
    val range: String,
    val income: String,
    val expenses: String,
    val net: String,
    val count: String,
    val breakdown: String,
    val bank: String,
    val total: String,
    val noActivity: String,
    val daily: String,
    val weekly: String,
    val monthly: String,
    val yearly: String,
    val disclaimer: String,
    val attribution: String,
    val page: String,
    val failed: String
) {
    companion object {
        fun forLanguage(code: String): FinancialReportLabels = if (code == "am") AMHARIC else ENGLISH

        private val ENGLISH = FinancialReportLabels(
            reportTitle = "Financial Report",
            menuLabel = "Financial Report PDF",
            menuBody = "Daily, weekly, monthly and yearly income, expenses and net by bank — ready to share.",
            generated = "Generated",
            accountType = "Account",
            currency = "Currency",
            summary = "Summary",
            period = "Period",
            range = "Date range",
            income = "Income",
            expenses = "Expenses",
            net = "Net",
            count = "Txns",
            breakdown = "Category / bank breakdown",
            bank = "Bank / wallet",
            total = "Total",
            noActivity = "No transactions in this period",
            daily = "Daily",
            weekly = "Weekly",
            monthly = "Monthly",
            yearly = "Yearly",
            disclaimer = "Figures are compiled from payment messages recorded by TapBook on this device. " +
                "Bank balances are never included. Verify against official bank statements.",
            attribution = "TapBook · Developed and operated individually by Sisay Taye · tapbook.et",
            page = "Page",
            failed = "Could not create the PDF report. Please try again."
        )

        private val AMHARIC = FinancialReportLabels(
            reportTitle = "የፋይናንስ ሪፖርት",
            menuLabel = "የፋይናንስ ሪፖርት PDF",
            menuBody = "የዕለት፣ የሳምንት፣ የወር እና የዓመት ገቢ፣ ወጪ እና የተጣራ በባንክ — ለማጋራት ዝግጁ።",
            generated = "የተዘጋጀበት",
            accountType = "መለያ",
            currency = "ገንዘብ",
            summary = "ማጠቃለያ",
            period = "ጊዜ",
            range = "የቀን ክልል",
            income = "ገቢ",
            expenses = "ወጪ",
            net = "የተጣራ",
            count = "ብዛት",
            breakdown = "በምድብ / በባንክ",
            bank = "ባንክ / ዋሌት",
            total = "ድምር",
            noActivity = "በዚህ ጊዜ ግብይት የለም",
            daily = "የዕለት",
            weekly = "የሳምንት",
            monthly = "የወር",
            yearly = "የዓመት",
            disclaimer = "አሃዞቹ TapBook በዚህ ስልክ ከመዘገባቸው የክፍያ መልዕክቶች የተሰበሰቡ ናቸው። " +
                "የባንክ ቀሪ ሂሳብ አይካተትም። ከባንክ መግለጫ ጋር ያረጋግጡ።",
            attribution = "TapBook · Developed and operated individually by Sisay Taye · tapbook.et",
            page = "ገጽ",
            failed = "PDF ሪፖርቱን መፍጠር አልተቻለም። እንደገና ይሞክሩ።"
        )
    }
}
