package com.tapbook.app.sms

/**
 * Ledger notes store only a short reason (e.g. ደብተር), never SMS boilerplate
 * or the literal string "null". When no note exists, [display] may show the tx ref.
 */
object NoteText {

    private val junk = listOf(
        "your balance", "txn", "transaction", "successfully", "thank you",
        "dear customer", "remaining", "available", "telebirr", "cbe birr",
        "confirmed", "you have", "etb", "birr", "current balance",
        "remaining balance", "account balance", "ቀሪ ባላንስ", "null", "undefined"
    )

    fun clean(raw: String?, counterparty: String? = null): String? {
        var value = BalanceRedactor.strip(raw.orEmpty())
        value = value.trim().trimEnd('.', ',', ';', ':', '|')
        value = value.replace(Regex("(?i)^(reason|note|remark|for|narration|ለ)\\s*[:\\-]?\\s*"), "")
        value = value.replace(Regex("(?i)\\b(remaining|current|available|account)\\s+balance\\b.*"), "")
        value = value.replace(Regex("ቀሪ\\s*ባላንስ.*"), "")
        value = value.replace(Regex("[|]+"), " ")
        value = value.replace(Regex("\\s+"), " ").trim()
        if (value.length < 2) return null
        if (value.equals("null", ignoreCase = true)) return null
        if (value.equals("undefined", ignoreCase = true)) return null
        val lower = value.lowercase()
        if (BalanceRedactor.looksLikeAccountBalance(value)) return null
        if (junk.any { token ->
                lower == token ||
                    lower.startsWith("$token ") ||
                    (token.contains("balance") && lower.contains(token))
            }
        ) return null
        if (counterparty != null && value.equals(counterparty, ignoreCase = true)) return null
        if (!value.any { it.isLetterOrDigit() }) return null
        return value.take(28)
    }

    /** UI/PDF note: cleaned reason, else transaction reference, else blank. */
    fun display(reason: String?, counterparty: String? = null, reference: String? = null): String {
        userNote(reason)?.let { return it }
        clean(reason, counterparty)?.let { return it }
        val ref = CounterpartyNames.sanitize(reference) ?: return ""
        return ref.take(24)
    }

    /** Free-form user note from Owner/Staff — never stores literal "null". */
    fun userNote(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.equals("null", ignoreCase = true)) return null
        if (value.equals("undefined", ignoreCase = true)) return null
        value = value.replace(Regex("[|]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (value.isEmpty()) return null
        return value.take(80)
    }
}
