package com.tapbook.app.sms

/**
 * Drops remaining / current wallet balance so it is never stored, shown, or logged.
 * Transaction amount, party, reference, and time stay intact.
 */
object BalanceRedactor {

    private val lineHints = listOf(
        "remaining balance", "remaining bal", "current balance", "available balance",
        "your balance", "new balance", "acct balance", "account balance",
        "wallet balance", "new balance is", "bal:", "balance is", "balance:",
        "available:", "remaining:", "available bal", "avail bal", "current bal",
        "የቀረ", "ቀሪ ባላንስ", "የሂሳብ ቀሪ", "ባላንስዎ", "የአሁን ባላንስ", "ያለዎት ቀሪ"
    )

    private val remainingClause = Regex(
        "(?i)(?:" +
            "(?:your\\s+|the\\s+|new\\s+)?" +
            "(?:available|current|remaining|acct|wallet)\\s*(?:balance|bal\\.?)|" +
            "(?:account|new)\\s+balance|" +
            "available\\s+bal|avail\\.?\\s*bal|current\\s+bal|" +
            "የቀረ|ቀሪ\\s*ባላንስ|የሂሳብ\\s*ቀሪ|ባላንስዎ|የአሁን\\s*ባላንስ|ያለዎት\\s*ቀሪ|ቀሪው" +
            ")" +
            "\\s*(?:is|:|of|=)?\\s*" +
            "(?:ETB|USD|Br|Birr|ብር|\\$)?\\s*" +
            "[0-9,][0-9,]*(?:\\.[0-9]{1,2})?" +
            "(?:\\s*(?:ETB|USD|Br|Birr|ብር))?"
    )

    private val remainingBeforeAmount = Regex(
        "(?i)(?:remaining|available|current|new|wallet|account)\\s+(?:balance|bal)\\b|" +
            "available\\s+bal|avail\\.?\\s*bal|current\\s+bal|" +
            "የቀረ|ቀሪ\\s*ባላንስ|የሂሳብ\\s*ቀሪ|ባላንስዎ|የአሁን\\s*ባላንስ|ያለዎት\\s*ቀሪ|\\bቀሪ\\b"
    )

    fun strip(raw: String): String {
        var text = raw
        text = remainingClause.replace(text, " ")
        text = Regex(
            "(?i)(your |new |available |current |remaining )?balance\\s*(is|:)?\\s*" +
                "(ETB|USD|Br|Birr|ብር)?\\s*[0-9,][0-9,]*(?:\\.[0-9]{1,2})?"
        ).replace(text, " ")
        text = Regex("(?:^|[\\s.,])ቀሪ[^\\n.]{0,40}[0-9,][0-9,]*(?:\\.[0-9]{1,2})?").replace(text, " ")
        return text
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun looksLikeAccountBalance(line: String): Boolean {
        val lower = line.lowercase()
        return lineHints.any { lower.contains(it) }
    }

    /** True when this amount span is the remaining/available wallet figure, not the transfer. */
    fun amountIsRemainingBalance(body: String, matchStart: Int, matchEnd: Int): Boolean {
        val start = (matchStart - 42).coerceAtLeast(0)
        val prefix = body.substring(start, matchStart)
        return remainingBeforeAmount.containsMatchIn(prefix)
    }
}
