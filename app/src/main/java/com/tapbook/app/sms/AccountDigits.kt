package com.tapbook.app.sms

/**
 * Trailing-digit filter for bank/wallet accounts.
 *
 * - Channel ticked, no digit keys for it → allow every Cash In / Cash Out on that bank/wallet.
 * - Digit keys ticked for it → only SMS whose **owner** account id ends with those digits.
 * Counterparty phone tails (2519****8651) are never treated as the monitored account.
 */
object AccountDigits {

    private const val MIN_LEN = 2
    private const val MAX_LEN = 6

    private val maskedTail = Regex("(?:\\*{2,}|[xX]{2,}|•{2,})(\\d{2,6})(?!\\d)")
    private val leadMaskTail = Regex("(?<!\\d)\\d[\\d*xX•]{2,32}?(\\d{2,6})(?!\\d)")
    private val spacedMaskTail = Regex("(?<!\\d)(\\d)\\s*[\\-*xX•]{2,}\\s*(\\d{2,6})(?!\\d)")
    private val accountLabel = Regex(
        "(?i)(?:account|acc(?:ount)?\\s*(?:no\\.?|number|#)?|a/?c|የሂሳብ|አካውንት(?:ዎ)?)\\s*[:\\-#.]?\\s*[\\d*xX•\\s]{0,24}?(\\d{2,6})(?!\\d)"
    )
    private val endingTail = Regex(
        "(?i)(?:ending(?:\\s+in)?|last\\s+(?:digits?|\\d))\\s*[:\\-]?\\s*(\\d{2,6})(?!\\d)"
    )
    private val parenTail = Regex("\\(\\s*(?:\\+?251|0)?[\\d*xX•]{4,}(\\d{2,6})\\s*\\)")
    private val mobileParen = Regex("\\(\\s*(?:\\+?251|0)?9[\\d*xX•]{4,}\\d{2,6}\\s*\\)")
    private val fullAccount = Regex("(?<!\\d)(\\d{8,20})(?!\\d)(?:\\s*/\\s*[A-Za-z]+)?")

    private val fakeSuffixes = setOf(
        "00", "11", "99",
        "000", "111", "999",
        "0000", "1111", "9999",
        "00000", "11111", "99999",
        "000000", "111111", "999999"
    )

    fun extract(body: String, phone: String? = null): String? =
        extractAll(body, phone, ownerOnly = true).firstOrNull()

    /** CBE: "from account 1*********3645" — group 2 is the visible tail. */
    private val fromAccountTail = Regex(
        "(?i)from\\s+(?:your\\s+)?(?:a/?c|account|acc(?:ount)?(?:\\s*no\\.?)?)\\s*[:\\-#.]?\\s*" +
            "(\\d[*xX•]*)(\\d{2,6})(?!\\d)"
    )
    private val toAccountTail = Regex(
        "(?i)to\\s+(?:a/?c|account|acc(?:ount)?(?:\\s*no\\.?)?)\\s*[:\\-#.]?\\s*" +
            "(\\d[*xX•]*)(\\d{2,6})(?!\\d)"
    )

    /** Owner account on CBE-style "from account 1*********3645 to account …". */
    fun extractFromAccount(body: String): String? {
        val raw = fromAccountTail.find(body)?.groupValues?.getOrNull(2) ?: return null
        val digits = normalize(raw)
        return digits.takeIf { isRealSuffix(it) }
    }

    fun extractToAccount(body: String): String? {
        val raw = toAccountTail.find(body)?.groupValues?.getOrNull(2) ?: return null
        val digits = normalize(raw)
        return digits.takeIf { isRealSuffix(it) }
    }

    /**
     * @param ownerOnly when true, skips counterparty mobile paren tails and phone fallback.
     */
    fun extractAll(
        body: String,
        phone: String? = null,
        ownerOnly: Boolean = true
    ): List<String> {
        val found = linkedSetOf<String>()
        fun take(raw: String?) {
            val digits = normalize(raw.orEmpty())
            if (isRealSuffix(digits)) found.add(digits)
        }
        val mobileSpans = mobileParen.findAll(body).map { it.range }.toList()
        fun inMobile(range: IntRange): Boolean =
            mobileSpans.any { span -> range.first >= span.first && range.last <= span.last }

        fromAccountTail.findAll(body).forEach { take(it.groupValues.getOrNull(2)) }
        accountLabel.findAll(body).forEach { match ->
            if (ownerOnly && inMobile(match.range)) return@forEach
            take(match.groupValues.getOrNull(1))
        }
        endingTail.findAll(body).forEach { take(it.groupValues.getOrNull(1)) }
        if (!ownerOnly) {
            toAccountTail.findAll(body).forEach { take(it.groupValues.getOrNull(2)) }
        }
        maskedTail.findAll(body).forEach { match ->
            // ****8651 inside (2519****8651) is a phone, not an owner account tail.
            if (ownerOnly && inMobile(match.range)) return@forEach
            take(match.groupValues.getOrNull(1))
        }
        leadMaskTail.findAll(body).forEach { match ->
            if (ownerOnly && inMobile(match.range)) return@forEach
            // Require a real mask (* / x / •). Pure digit runs like TN ZX112233 are not accounts.
            if (!match.value.any { ch -> ch == '*' || ch == 'x' || ch == 'X' || ch == '•' }) return@forEach
            take(match.groupValues.getOrNull(1))
        }
        spacedMaskTail.findAll(body).forEach { match ->
            if (ownerOnly && inMobile(match.range)) return@forEach
            take(match.groupValues.getOrNull(2))
        }
        parenTail.findAll(body).forEach { match ->
            // (2519****8651) / (09****1234) are counterparties, not the monitored A/C.
            if (ownerOnly && mobileParen.containsMatchIn(match.value)) return@forEach
            take(match.groupValues.getOrNull(1))
        }
        fullAccount.findAll(body).forEach { match ->
            val digits = match.groupValues[1].filter { it.isDigit() }
            // Skip Ethiopian mobile MSISDNs used as full "account" numbers.
            if (ownerOnly && (digits.startsWith("2519") || (digits.startsWith("09") && digits.length == 10))) {
                return@forEach
            }
            if (digits.length >= 8) {
                take(digits.takeLast(4))
                take(digits.takeLast(6))
            }
        }
        if (!ownerOnly && found.isEmpty()) {
            phone?.filter { it.isDigit() }?.takeIf { it.length >= 9 }?.let { take(it.takeLast(4)) }
        }
        return found.toList()
    }

    fun normalize(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length > MAX_LEN -> digits.takeLast(MAX_LEN)
            digits.length >= MIN_LEN -> digits
            else -> ""
        }
    }

    fun isRealSuffix(suffix: String): Boolean {
        val digits = normalize(suffix)
        if (digits.length !in MIN_LEN..MAX_LEN) return false
        if (digits in fakeSuffixes) return false
        if (digits.all { it == digits[0] }) return false
        return true
    }

    fun isPlaceholder(suffix: String, label: String = ""): Boolean {
        if (!isRealSuffix(suffix)) return true
        val hay = label.lowercase()
        return hay.contains("sample") || hay.contains("placeholder")
    }

    fun display(suffix: String): String {
        val digits = normalize(suffix)
        return if (digits.isBlank()) "" else "...$digits"
    }

    fun key(channelId: String, suffix: String): String =
        "${channelId.trim().lowercase()}:${normalize(suffix)}"

    fun decodeKeys(raw: String): Set<String> =
        raw.split(',').map { it.trim() }.filter { it.contains(':') }.map { token ->
            val channel = token.substringBefore(':').trim().lowercase()
            val tail = normalize(token.substringAfter(':'))
            "$channel:$tail"
        }.filter { it.substringAfter(':').isNotBlank() && isRealSuffix(it.substringAfter(':')) }.toSet()

    fun encodeKeys(keys: Collection<String>): String =
        decodeKeys(keys.joinToString(",")).joinToString(",")

    /** True when the user explicitly enabled trailing-digit filter(s) for this bank/wallet. */
    fun hasDigitFilter(trackedCsv: String, channelId: String): Boolean {
        val channel = channelId.trim().lowercase()
        return decodeKeys(trackedCsv).any { it.substringBefore(':') == channel }
    }

    fun sameTail(left: String, right: String): Boolean {
        val a = normalize(left)
        val b = normalize(right)
        if (a.length < MIN_LEN || b.length < MIN_LEN) return false
        return a == b || a.endsWith(b) || b.endsWith(a)
    }

    fun bodyMatches(body: String, tracked: String): Boolean {
        val want = normalize(tracked)
        if (!isRealSuffix(want)) return false
        if (extractAll(body, ownerOnly = true).any { sameTail(it, want) }) return true
        val digitRuns = Regex("(?:\\d[\\d*xX•]{3,}|\\d{6,})").findAll(body).map { match ->
            match.value.filter { it.isDigit() }
        }
        return digitRuns.any { run ->
            // Ignore pure mobile MSISDNs when matching tracked bank tails.
            if (run.startsWith("2519") || (run.startsWith("09") && run.length == 10)) return@any false
            run.length >= want.length && run.endsWith(want)
        }
    }

    /**
     * Unticked bank → false via [AppSettingsEntity.tracks] before this is called.
     * Bank ticked, no digit keys → allow all accounts on that bank.
     * Digit keys ticked → require owner-account trailing-digit match.
     */
    fun allows(
        trackedCsv: String,
        channelId: String,
        suffix: String?,
        body: String? = null
    ): Boolean {
        val keys = decodeKeys(trackedCsv)
        if (keys.isEmpty()) return true
        val channel = channelId.trim().lowercase()
        val trackedTails = keys
            .filter { it.substringBefore(':') == channel }
            .map { it.substringAfter(':') }
            .filter { isRealSuffix(it) }
        if (trackedTails.isEmpty()) return true
        val observed = normalize(suffix.orEmpty())
        if (observed.isNotBlank() && trackedTails.any { sameTail(it, observed) }) return true
        if (!body.isNullOrBlank()) {
            if (trackedTails.any { bodyMatches(body, it) }) return true
            if (extractAll(body, ownerOnly = true).any { obs -> trackedTails.any { sameTail(it, obs) } }) {
                return true
            }
        }
        return false
    }
}
