package com.tapbook.app.sms

/** Single ledger name: real counterparty / clean label, never wallet clutter or "null". */
object CounterpartyNames {

    private val generic = listOf(
        "ቴሌብርአካውንትዎ",
        "ቴሌብርአካውንት",
        "ቴሌብር",
        "telebirraccount",
        "yourtelebirr",
        "youraccount",
        "አካውንትዎ",
        "አካውንት",
        "cbeaccount",
        "dearcustomer"
    )

    private val bankLabels = listOf(
        "bank of abyssinia", "abyssinia bank", "abyssinia", "boa",
        "amhara bank", "amhara", "awash bank", "awash",
        "commercial bank of ethiopia", "cbe birr", "cbe",
        "telebirr", "m-pesa", "mpesa",
        "አቢሲኒያ", "አማራ ባንክ", "አዋሽ ባንክ", "ንግድ ባንክ", "ቴሌ ብር", "ቴሌብር"
    )

    fun display(payerName: String?, payerPhone: String?, reference: String? = null): String {
        val name = sanitize(payerName)
        if (name != null && (isPerson(name) || isLabel(name))) return name
        val phone = sanitize(payerPhone)
        if (!phone.isNullOrBlank()) return phone
        return sanitize(reference).orEmpty()
    }

    fun isPerson(value: String): Boolean {
        val cleaned = sanitize(value) ?: return false
        val compact = cleaned.lowercase().replace(" ", "")
        if (cleaned.equals("you", true) || cleaned.lowercase().startsWith("your")) return false
        if (cleaned.equals("account", true) || cleaned.equals("customer", true)) return false
        if (generic.any { compact.contains(it.replace(" ", "")) }) return false
        if (isLabel(cleaned)) return false
        if (cleaned.any { it.isDigit() || it == '*' }) return false
        if (!cleaned.any { it.isLetter() }) return false
        return true
    }

    /** Bank / wallet destination or source label (valid Name fallback). */
    fun isLabel(value: String): Boolean {
        val cleaned = sanitize(value) ?: return false
        val lower = cleaned.lowercase()
        return bankLabels.any { lower.contains(it) }
    }

    /** Drops literal "null", pipes, and empty junk. */
    fun sanitize(raw: String?): String? {
        if (raw == null) return null
        var value = raw.trim()
        if (value.isEmpty()) return null
        if (value.equals("null", ignoreCase = true)) return null
        if (value.equals("undefined", ignoreCase = true)) return null
        value = value.replace(Regex("[|]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (value.isEmpty() || value == "-" || value == "—" || value == "*") return null
        if (value.all { !it.isLetterOrDigit() }) return null
        return value.take(48)
    }
}
