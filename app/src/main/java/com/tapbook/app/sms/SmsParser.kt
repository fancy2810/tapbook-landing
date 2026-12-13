package com.tapbook.app.sms

/**
 * Extracts cash-in and cash-out details from bank/wallet SMS / notification bodies.
 * Direction is from the **monitored account** perspective:
 * money entering that account → Cash In; money leaving it → Cash Out.
 * Counterparty bank names in the body never flip an inbound credit to Cash Out.
 */
object SmsParser {

    private val creditMarkers = listOf(
        "you have received", "received", "credited", "deposited", "you got",
        "has been credited", "successfully received", "payment received",
        "incoming", "credit alert", "credited with", "deposit of",
        "ተቀብለዋል", "ተቀብለህ", "ገቢ ሆኗል", "ገቢ", "ተሞልቷል", "ገብቷል", "ተጨምሯል",
        "ተላልፏልልዎታል"
    )
    private val debitMarkers = listOf(
        "you have sent", "you sent", "debited", "withdrawn", "you have paid",
        "payment sent", "transferred from your", "successfully transferred",
        "you have successfully transferred", "debit alert",
        "sent to", "paid to", "cash out", "cash-out", "purchase", "withdraw",
        "ልከዋል", "ወጪ", "ተከፍሏል", "ተቀንሷል", "ወጥቷል",
        "አስተላልፈዋል", "አስተላለፉ"
    )
    private val strongCredit = listOf(
        "you have received", "has been credited", "credited with", "payment received",
        "ተቀብለዋል", "ገቢ ሆኗል", "ተላልፏልልዎታል"
    )
    private val strongDebit = listOf(
        "you have sent", "you sent", "has been debited", "debited with",
        "successfully transferred", "you have successfully transferred",
        "ተከፍሏል", "ልከዋል", "ተቀንሷል", "አስተላልፈዋል", "አስተላለፉ"
    )

    /** Own-account debit: CBE "transferred … from account … to account" / Telebirr አስተላልፈዋል. */
    private val ownerDebitCue = Regex(
        "(?i)(?:from\\s+your\\s+(?:telebirr\\s+)?account\\b(?![^\\n.]{0,40}(?:received|credited))|" +
            "your\\s+account\\s+has\\s+been\\s+debited|you have (?:sent|paid)\\b|" +
            "(?:successfully\\s+)?transferred\\b[^\\n.]{0,80}?from\\s+account|" +
            "from\\s+account\\s+[\\d*xX•]+\\s+to\\s+account)" +
            "|ከ\\s*ቴሌ\\s*ብር\\s*አካውንትዎ|ከ\\s*ቴሌብር\\s*አካውንትዎ|አካውንትዎ[^።.\\n]{0,80}አስተላልፈዋል"
    )

    /** Own-account credit — always Cash In even if another bank is named. */
    private val ownerCreditCue = Regex(
        "(?i)(?:you have received|has been credited|credited with|payment received|" +
            "successfully received|transferred to your(?:\\s+telebirr)?\\s+account|" +
            "received (?:into|in) your(?:\\s+telebirr)?\\s+account|deposit of)" +
            "|ተቀብለዋል|ገቢ ሆኗል|ተላልፏልልዎታል|አካውንትዎ[^።.\\n]{0,80}ተቀብለዋል"
    )

    private val transferredToOther = Regex("(?i)transferred to(?!\\s+your\\b)")
    private val amharicDebitTransfer = Regex("ተላልፏል(?!ልዎታል)")
    /** CBE/bank outbound: transferred … from account X to account Y. */
    private val bankOutboundTransfer = Regex(
        "(?i)(?:successfully\\s+)?transferred\\b|from\\s+account\\s+[\\d*xX•]{4,}\\s+to\\s+account"
    )

    /** Principal right after "transferred ETB 5,000.00" — before fee/VAT lines. */
    private val transferredPrincipal = Regex(
        "(?i)(?:successfully\\s+)?transferred\\s+" +
            "(?:(ETB|USD|GBP|EUR|KES|UGX|TZS|Br|Birr|ብር)\\s*)?" +
            "([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"
    )
    private val feeAmountPrefix = Regex(
        "(?i)(?:service\\s*charge|vat(?:\\s*\\([^)]*\\))?|disaster\\s*recovery|with\\s+total\\s+of|total\\s+of)\\s*" +
            "(?:of\\s*)?(?:ETB|USD|Br|Birr|ብር)?\\s*$"
    )

    private val amountNearCredit = Regex(
        "(?i)(?:received|credited(?: with)?|deposited|you got|incoming|ገቢ|sent|debited|transferred|ወጪ|አስተላልፈዋል)[^0-9]{0,24}" +
            "(?:(ETB|USD|GBP|EUR|KES|UGX|TZS|Br|Birr|ብር|\\$|£|€)\\s*)?" +
            "([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"
    )
    private val currencyThenAmount = Regex(
        "(?i)\\b(ETB|USD|GBP|EUR|KES|UGX|TZS|Br|Birr|ብር)\\s*" +
            "([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"
    )
    private val amountThenCurrency = Regex(
        "(?i)([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)\\s*" +
            "(ETB|USD|GBP|EUR|KES|UGX|TZS|Br|Birr|ብር)"
    )
    private val symbolAmount = Regex("(?i)([\\$£€])\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{2})?|[0-9]+(?:\\.[0-9]{2})?)")

    private val fromPattern = Regex(
        "(?i)(?:from|sender(?: name)?|payer|by)\\s*[:\\-]?\\s*" +
            "([A-Za-z\\u1200-\\u137F][A-Za-z\\u1200-\\u137F '.-]{1,48})"
    )
    private val fromAmharicPerson = Regex(
        "ከ\\s*(?!ቴሌ|ቴሌብር|አካውንት)([A-Za-z\\u1200-\\u137F][A-Za-z\\u1200-\\u137F '.-]{1,48})\\s*\\("
    )
    private val toAmharicPattern = Regex(
        "ወደ\\s*([A-Za-z\\u1200-\\u137F][A-Za-z\\u1200-\\u137F '.-]{1,48})\\s*\\("
    )
    private val toPattern = Regex(
        "(?i)(?:to|transferred to|sent to|recipient)\\s*[:\\-]?\\s*" +
            "([A-Za-z\\u1200-\\u137F][A-Za-z\\u1200-\\u137F '.-]{1,48})"
    )
    private val toBankPattern = Regex(
        "(?i)ወደ\\s*((?:Bank of Abyssinia|Abyssinia Bank|Amhara Bank|Awash Bank|CBE Birr|" +
            "Commercial Bank(?: of Ethiopia)?|CBE|" +
            "አቢሲኒያ|አማራ ባንክ|አዋሽ ባንክ|ንግድ ባንክ)[^\\n|።.]{0,20})"
    )
    private val fromBankPattern = Regex(
        "(?i)(?:from|ከ)\\s*((?:Bank of Abyssinia|Amhara Bank|Awash Bank|CBE Birr|" +
            "Commercial Bank(?: of Ethiopia)?|CBE|Telebirr|" +
            "አቢሲኒያ|አማራ ባንክ|አዋሽ ባንክ|ንግድ ባንክ|ቴሌ\\s*ብር)[^\\n|().]{0,20})"
    )
    /** CBE "(Bikila Fufa Emana)" / "(Hani Ahmed Mussa)" — person name in parentheses. */
    private val parenPersonName = Regex(
        "\\(\\s*([A-Za-z\\u1200-\\u137F][A-Za-z\\u1200-\\u137F .'-]{1,46})\\s*\\)"
    )
    /** Prefer name immediately after the counterparty account id. */
    private val parenAfterAccount = Regex(
        "(?i)(?:to|from)\\s+account\\s+[\\d*xX•]+\\s*\\(\\s*" +
            "([A-Za-z\\u1200-\\u137F][A-Za-z\\u1200-\\u137F .'-]{1,46})\\s*\\)"
    )
    private val phonePattern = Regex("(?:\\+?251|0)?9\\d{8}|\\+?\\d{10,13}")
    private val reasonPattern = Regex(
        "(?i)(?:reason|note|remark|narration|description|desc|payment for)\\s*[:\\-]?\\s*([^\\n.|]{2,48})" +
            "|(?:for|against|ለ)\\s*[:\\-]\\s*([^\\n.|]{2,48})"
    )
    private val referencePattern = Regex(
        "(?i)(?:txn(?: id)?|trx(?: id)?|tn|transaction(?: id)?|ref(?:erence)?|ft|" +
            "የግብይት\\s*(?:መለያ|ቁጥር)|መለያ)\\s*[:\\#\\-]?\\s*([A-Z0-9\\-]{5,24})"
    )

    fun parse(sender: String, body: String): ParsedPayment? {
        val original = body.trim()
        if (original.isEmpty()) return null
        if (TransactionGuard.isNonTransaction(original)) return null
        val text = BalanceRedactor.strip(original).ifBlank { original }
        val direction = detectDirection(text) ?: detectDirection(original) ?: return null

        val (amount, currency) = extractAmount(text) ?: extractAmount(original) ?: return null
        val channel = resolveMonitoredChannel(sender, original, direction)
        val phone = phonePattern.find(original)?.value ?: phonePattern.find(text)?.value
        val reference = cleanRef(
            referencePattern.find(text)?.groupValues?.getOrNull(1)
                ?: referencePattern.find(original)?.groupValues?.getOrNull(1)
        )
        val counterparty = extractCounterparty(text, direction, phone)
            ?: extractCounterparty(original, direction, phone)
            ?: reference
        val reason = extractReason(text, original, counterparty) ?: reference

        // Cash Out: owner "from account …3645"; Cash In: credited account / first owner tail.
        val accountSuffix = when (direction) {
            TxDirection.CASH_OUT ->
                AccountDigits.extractFromAccount(original)
                    ?: AccountDigits.extractFromAccount(text)
                    ?: AccountDigits.extract(original)
                    ?: AccountDigits.extract(text)
            else ->
                AccountDigits.extract(original) ?: AccountDigits.extract(text)
        }

        val transfer = TransferDetector.detect(original, channel, direction)
        val displayName = if (transfer.isTransfer) {
            TransferDetector.displayLabel(transfer.peerLabel)
        } else {
            CounterpartyNames.sanitize(counterparty)
        }

        return ParsedPayment(
            amount = amount,
            currency = normalizeCurrency(currency),
            payerName = displayName,
            payerPhone = phone?.takeIf { it.isNotBlank() },
            channel = channel,
            reason = NoteText.clean(reason, counterparty),
            reference = reference,
            senderId = sender.ifBlank { channel.displayName },
            direction = direction,
            accountSuffix = accountSuffix,
            isTransfer = transfer.isTransfer,
            transferPeer = transfer.peerLabel
        )
    }

    fun looksLikeIncomingCredit(body: String): Boolean = detectDirection(body) == TxDirection.CASH_IN

    private fun resolveMonitoredChannel(
        sender: String,
        body: String,
        direction: TxDirection
    ): PaymentChannel {
        val detected = PaymentChannel.detect(sender, body)
        // Only force Telebirr when the SMS is clearly about a Telebirr account —
        // generic "has been credited" must not remap CBE/BOA alerts to Telebirr.
        val teleOwn = body.contains("ቴሌ ብር አካውንት") ||
            body.contains("ቴሌብር አካውንት") ||
            body.contains("ቴሌ ብር") ||
            body.contains("ቴሌብር") ||
            Regex("(?i)(?:your\\s+)?telebirr\\s+account|\\btelebirr\\b").containsMatchIn(body) ||
            Regex("(?i)from\\s+your\\s+telebirr\\s+account").containsMatchIn(body)
        if (teleOwn) return PaymentChannel.TELEBIRR
        return detected
    }

    private fun detectDirection(body: String): TxDirection? {
        // Own-account cues win over counterparty bank names / "transfer" wording.
        if (ownerDebitCue.containsMatchIn(body) || bankOutboundTransfer.containsMatchIn(body)) {
            // "transferred to your account" is inbound — ownerCreditCue handles that first below
            // only when bankOutbound is the sole hit without "to your".
            if (!ownerCreditCue.containsMatchIn(body)) return TxDirection.CASH_OUT
        }
        if (ownerCreditCue.containsMatchIn(body)) return TxDirection.CASH_IN

        val lower = body.lowercase()
        val credit = creditMarkers.any { markerHit(body, lower, it) }
        val debit = debitMarkers.any { markerHit(body, lower, it) } ||
            transferredToOther.containsMatchIn(body) ||
            amharicDebitTransfer.containsMatchIn(body) ||
            bankOutboundTransfer.containsMatchIn(body)
        if (!credit && !debit) return null
        if (credit && !debit) return TxDirection.CASH_IN
        if (debit && !credit) return TxDirection.CASH_OUT

        val strongIn = strongCredit.any { markerHit(body, lower, it) }
        val strongOut = strongDebit.any { markerHit(body, lower, it) } ||
            (transferredToOther.containsMatchIn(body) && !ownerCreditCue.containsMatchIn(body)) ||
            (bankOutboundTransfer.containsMatchIn(body) && !ownerCreditCue.containsMatchIn(body))
        // Inbound into the monitored account always beats weak/ambiguous debit wording.
        if (strongIn) return TxDirection.CASH_IN
        if (strongOut) return TxDirection.CASH_OUT
        if (credit) return TxDirection.CASH_IN
        return TxDirection.CASH_OUT
    }

    private fun markerHit(body: String, lower: String, marker: String): Boolean {
        if (marker.any { it.code > 127 }) return body.contains(marker)
        return lower.contains(marker.lowercase())
    }

    private fun extractCounterparty(text: String, direction: TxDirection, phone: String?): String? {
        // Prefer "(Person Name)" tied to to/from account (CBE), then any letter-only paren.
        val accountParen = parenAfterAccount.findAll(text).mapNotNull { match ->
            cleanName(match.groupValues.getOrNull(1), phone = null)
                ?.takeIf { CounterpartyNames.isPerson(it) }
        }.toList()
        val parenNames = parenPersonName.findAll(text).mapNotNull { match ->
            val raw = match.groupValues.getOrNull(1) ?: return@mapNotNull null
            // Skip VAT(15%) / fee percentages.
            if (raw.any { it.isDigit() } || raw.contains('%')) return@mapNotNull null
            cleanName(raw, phone = null)?.takeIf { CounterpartyNames.isPerson(it) }
        }.toList()
        val parenFirst = when (direction) {
            TxDirection.CASH_OUT -> accountParen.lastOrNull() ?: parenNames.firstOrNull()
            else -> accountParen.firstOrNull() ?: parenNames.firstOrNull()
        }
        val candidates = if (direction == TxDirection.CASH_OUT) {
            listOfNotNull(
                parenFirst,
                toAmharicPattern.find(text)?.groupValues?.getOrNull(1),
                toBankPattern.find(text)?.groupValues?.getOrNull(1),
                toPattern.find(text)?.groupValues?.getOrNull(1)
            )
        } else {
            listOfNotNull(
                parenFirst,
                fromAmharicPerson.find(text)?.groupValues?.getOrNull(1),
                fromBankPattern.find(text)?.groupValues?.getOrNull(1),
                fromPattern.find(text)?.groupValues?.getOrNull(1)
            )
        }
        val named = candidates.mapNotNull { cleanName(it, phone = null) }.firstOrNull()
        if (named != null) return named
        // Bank destination/source is a valid display label when no person name exists.
        val bank = candidates.map { it.trim() }.firstOrNull { CounterpartyNames.isLabel(it) }
        if (bank != null) return CounterpartyNames.sanitize(bank)
        return cleanName(null, phone)
    }

    private fun extractAmount(body: String): Pair<Double, String>? {
        val working = BalanceRedactor.strip(body).ifBlank { body }
        fun accept(rawAmount: String, rawCurrency: String, start: Int, end: Int): Pair<Double, String>? {
            if (TransactionGuard.amountInCallOrShortCodeContext(working, start, end)) return null
            if (BalanceRedactor.amountIsRemainingBalance(working, start, end)) return null
            if (amountIsFeeOrTax(working, start)) return null
            val amount = parseMoney(rawAmount) ?: return null
            return amount to rawCurrency
        }

        // CBE: "successfully transferred ETB 5,000.00" before fee/VAT lines.
        transferredPrincipal.find(working)?.let { m ->
            val currency = m.groupValues[1].ifBlank { guessCurrency(working) }
            accept(m.groupValues[2], currency, m.range.first, m.range.last + 1)?.let { return it }
        }

        val tagged = buildList {
            currencyThenAmount.findAll(working).forEach { add(it.range to (it.groupValues[2] to it.groupValues[1])) }
            amountThenCurrency.findAll(working).forEach { add(it.range to (it.groupValues[1] to it.groupValues[2])) }
            symbolAmount.findAll(working).forEach { add(it.range to (it.groupValues[2] to it.groupValues[1])) }
        }
        for ((range, pair) in tagged) {
            accept(pair.first, pair.second, range.first, range.last + 1)?.let { return it }
        }

        amountNearCredit.findAll(working).forEach { m ->
            val currency = m.groupValues[1].ifBlank { guessCurrency(working) }
            accept(m.groupValues[2], currency, m.range.first, m.range.last + 1)?.let { return it }
        }
        return null
    }

    private fun amountIsFeeOrTax(body: String, matchStart: Int): Boolean {
        val start = (matchStart - 48).coerceAtLeast(0)
        val prefix = body.substring(start, matchStart)
        return feeAmountPrefix.containsMatchIn(prefix) ||
            Regex("(?i)(?:service\\s*charge|vat|disaster\\s*recovery)\\b").containsMatchIn(prefix)
    }

    private fun parseMoney(raw: String): Double? {
        val compact = raw.replace(",", "")
        val digits = compact.replace(".", "")
        if (!compact.contains('.') && digits.length >= 8) return null
        val amount = compact.toDoubleOrNull() ?: return null
        if (amount <= 0.0 || amount >= 1_000_000_000) return null
        return amount
    }

    private fun guessCurrency(body: String): String {
        val lower = body.lowercase()
        return when {
            "etb" in lower || "birr" in lower || "ብር" in lower || " br" in lower -> "ETB"
            "usd" in lower || "$" in body -> "USD"
            "gbp" in lower || "£" in body -> "GBP"
            "eur" in lower || "€" in body -> "EUR"
            "kes" in lower || "ksh" in lower -> "KES"
            else -> "ETB"
        }
    }

    private fun normalizeCurrency(raw: String): String {
        return when (raw.trim().uppercase()) {
            "BR", "BIRR", "ብር" -> "ETB"
            "$" -> "USD"
            "£" -> "GBP"
            "€" -> "EUR"
            "KSH" -> "KES"
            else -> raw.trim().uppercase().ifBlank { "ETB" }
        }
    }

    private fun cleanName(raw: String?, phone: String?): String? {
        val stripped = raw?.trim()
            ?.replace(Regex("\\(\\s*(?:\\+?251|0)?[\\d*]{6,}.*"), "")
            ?.replace(Regex("(?:\\+?251|0)?9[\\d*]{8}"), "")
            ?.replace(Regex("[*|]+"), " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trimEnd(',', '.', '-', ':', ')', '።', '|')
            ?.trim()
        val name = stripped
            ?.takeIf { it.length >= 2 }
            ?.takeIf { it.any { ch -> ch.isLetter() } }
            ?.takeIf { CounterpartyNames.isPerson(it) || CounterpartyNames.isLabel(it) }
            ?.let { CounterpartyNames.sanitize(it) }
        return name ?: phone?.takeIf { stripped.isNullOrBlank() }?.let { CounterpartyNames.sanitize(it) }
    }

    private fun cleanRef(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (value.equals("null", ignoreCase = true)) return null
        if (value.all { it == '|' || it == '*' || it.isWhitespace() }) return null
        return value.take(24)
    }

    private fun extractReason(text: String, original: String, counterparty: String?): String? {
        listOf(text, original).forEach { src ->
            reasonPattern.findAll(src).forEach { match ->
                val raw = match.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: return@forEach
                if (raw.contains("*") || raw.contains("|") ||
                    (counterparty != null && raw.contains(counterparty, ignoreCase = true))
                ) {
                    return@forEach
                }
                NoteText.clean(raw, counterparty)?.let { return it }
            }
        }
        return null
    }
}
