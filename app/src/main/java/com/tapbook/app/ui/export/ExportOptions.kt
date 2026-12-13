package com.tapbook.app.ui.export

/**
 * Options chosen in the Export sheet before a PDF is generated.
 * Kept free of Android UI types so the math / PDF layer can be unit-tested.
 */
enum class ReportFormat {
    /** Simple day-to-day ledger table (landscape). */
    BASIC_LEDGER,
    /** Formal A4 account statement with KPIs and document metadata. */
    PROFESSIONAL_STATEMENT
}

enum class ExportPeriodPreset {
    TODAY,
    WEEK,
    MONTH,
    CUSTOM
}

data class ExportOptions(
    val format: ReportFormat = ReportFormat.PROFESSIONAL_STATEMENT,
    val period: ExportPeriodPreset = ExportPeriodPreset.TODAY,
    /** Inclusive start of day (local millis). Used only when [period] is [ExportPeriodPreset.CUSTOM]. */
    val customFrom: Long? = null,
    /** Inclusive end of day (local millis). Used only when [period] is [ExportPeriodPreset.CUSTOM]. */
    val customTo: Long? = null,
    /** Null / blank = all banks & wallets. Otherwise a [com.tapbook.app.sms.PaymentChannel] id. */
    val channelId: String? = null,
    /** When true, hide starting/closing/net balances and the running-balance column. */
    val hideNetBalance: Boolean = false,
    /** Taxi shortcut: export the active trip instead of a calendar window. */
    val thisTrip: Boolean = false
)

data class ExportKpis(
    val startingBalance: Double,
    val totalIn: Double,
    val totalOut: Double,
    val netChange: Double,
    val closingBalance: Double,
    val count: Int
) {
    companion object {
        fun of(starting: Double, income: Double, expenses: Double, count: Int): ExportKpis {
            val net = income - expenses
            return ExportKpis(
                startingBalance = starting,
                totalIn = income,
                totalOut = expenses,
                netChange = net,
                closingBalance = starting + net,
                count = count
            )
        }
    }
}

object ExportMath {

    fun netOf(transactions: List<com.tapbook.app.data.local.entity.TransactionEntity>): Double {
        // Wallet balance: include transfers. P&L income/expenses exclude them in [kpis].
        val income = transactions.filter { it.isCashIn }.sumOf { it.amount }
        val expenses = transactions.filter { !it.isCashIn }.sumOf { it.amount }
        return income - expenses
    }

    fun kpis(
        beforePeriod: List<com.tapbook.app.data.local.entity.TransactionEntity>,
        inPeriod: List<com.tapbook.app.data.local.entity.TransactionEntity>
    ): ExportKpis {
        val income = inPeriod.filter { it.isRevenue }.sumOf { it.amount }
        val expenses = inPeriod.filter { it.isExpense }.sumOf { it.amount }
        return ExportKpis.of(netOf(beforePeriod), income, expenses, inPeriod.size)
    }

    /** Inclusive local calendar day end for a local midnight start. */
    fun endOfLocalDay(startOfDayMillis: Long): Long =
        startOfDayMillis + 24L * 60 * 60 * 1000 - 1

    /**
     * Material DatePicker returns UTC midnight for the picked calendar day.
     * Convert that to local midnight so Ethiopia/other zones don't shift the day.
     */
    fun localDayFromUtcPicker(utcMillis: Long): Long {
        val utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return java.util.Calendar.getInstance().apply {
            set(
                utc.get(java.util.Calendar.YEAR),
                utc.get(java.util.Calendar.MONTH),
                utc.get(java.util.Calendar.DAY_OF_MONTH)
            )
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
