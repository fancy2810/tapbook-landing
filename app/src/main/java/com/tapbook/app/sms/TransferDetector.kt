package com.tapbook.app.sms

/**
 * Detects bank↔wallet / own-account transfers in Ethiopian SMS/notification text.
 * A transfer is money moving between the owner's own rails (e.g. CBE → Telebirr),
 * not a payment to a third party.
 */
object TransferDetector {

    data class Result(
        val isTransfer: Boolean,
        /** Counterparty rail for display (Telebirr, CBE, BOA, …). */
        val peerLabel: String?
    )

    private val peerPatterns: List<Pair<Regex, String>> = listOf(
        Regex("(?i)\\btele\\s*birr\\b|ቴሌ\\s*ብር|ቴሌብር") to "Telebirr",
        Regex("(?i)\\bcbe\\s*birr\\b|ሲቢኢ\\s*ብር") to "CBE Birr",
        Regex("(?i)\\bcommercial bank(?: of ethiopia)?\\b|\\bcbe\\b|ንግድ ባንክ") to "CBE",
        Regex("(?i)\\bbank of abyssinia\\b|\\bboa\\b|አቢሲኒያ") to "BOA",
        Regex("(?i)\\bawash bank\\b|አዋሽ") to "Awash",
        Regex("(?i)\\bamhara bank\\b|አማራ ባንክ") to "Amhara Bank",
        Regex("(?i)\\bm-?pesa\\b") to "M-Pesa",
        Regex("(?i)\\babay bank\\b|አባይ") to "Abay Bank",
        Regex("(?i)\\boromia bank\\b") to "Oromia Bank"
    )

    /** Strong cues that this SMS is an own-account / rail-to-rail move. */
    private val transferCues = listOf(
        Regex("(?i)transfer(?:red)?\\s+to\\s+own\\s+wallet"),
        Regex("(?i)transfer(?:red)?\\s+to\\s+(?:your\\s+)?(?:telebirr|cbe|boa|awash)"),
        Regex("(?i)transferred\\s+to\\s+telebirr"),
        Regex("(?i)transfer\\s+from\\s+cbe"),
        Regex("(?i)from\\s+your\\s+(?:telebirr\\s+)?account\\b"),
        // CBE-style: "successfully transferred ETB … from account … to account/Telebirr"
        Regex(
            "(?i)(?:successfully\\s+)?transferred\\b[^\\n.]{0,120}?" +
                "from\\s+account\\s+[\\d*xX•]+\\s+to\\s+(?:account\\b|telebirr|cbe|boa|awash)"
        ),
        Regex("(?i)from\\s+account\\s+[\\d*xX•]+\\s+to\\s+(?:account\\b|telebirr|cbe\\b|boa\\b|awash)"),
        Regex("(?i)to\\s+account\\s+[\\d*xX•]+\\s+from\\s+account"),
        Regex("ወደ\\s*ቴሌ\\s*ብር\\s*የተላለፈ|ወደ\\s*ቴሌብር\\s*የተላለፈ"),
        Regex("ከ\\s*CBE\\s*የተላከ|ከ\\s*ሲቢኢ\\s*የተላከ|ከ\\s*ንግድ\\s*ባንክ"),
        Regex("የራስ\\s*ዝውውር"),
        Regex("አካውንትዎ[^።.\\n]{0,80}አስተላልፈዋል"),
        Regex("(?i)own\\s+account\\s+transfer|self[- ]transfer|internal\\s+transfer")
    )

    fun detect(body: String, monitored: PaymentChannel, direction: TxDirection): Result {
        val text = body.trim()
        if (text.isEmpty()) return Result(false, null)
        val cue = transferCues.any { it.containsMatchIn(text) }
        if (!cue) {
            // "… to Telebirr/CBE/BOA/Awash" when peer ≠ monitored rail.
            val peer = extractPeer(text, monitored)
            val toPeer = Regex(
                "(?i)(?:transferred|transfer|sent).{0,80}?\\bto\\s+" +
                    "(?:your\\s+)?(?:telebirr|cbe|boa|awash|account\\b)"
            ).containsMatchIn(text) ||
                Regex("ወደ\\s*(?:ቴሌ|CBE|አቢሲኒያ|አዋሽ)").containsMatchIn(text)
            if (peer != null && toPeer && !labelEquals(peer, monitored.ledgerLabel)) {
                return Result(true, peer)
            }
            return Result(false, null)
        }
        // Own-account debit/credit with bank names → transfer even if a person paren exists.
        val peer = extractPeer(text, monitored)
            ?: defaultPeer(direction, monitored)
        return Result(true, peer)
    }

    fun displayLabel(peerLabel: String?, am: Boolean = false): String {
        val peer = peerLabel?.takeIf { it.isNotBlank() } ?: if (am) "አካውንት" else "Account"
        return if (am) "ዝውውር ⇆ $peer" else "Transfer ⇆ $peer"
    }

    fun looksLikeStored(txKind: String?, payerName: String?, reason: String?): Boolean {
        if (TransactionKind.from(txKind).isTransfer) return true
        val blob = listOfNotNull(payerName, reason).joinToString(" ")
        return blob.contains("Transfer ⇆") || blob.contains("ዝውውር ⇆") ||
            blob.contains("⇆")
    }

    private fun extractPeer(text: String, monitored: PaymentChannel): String? {
        val monitoredLabel = monitored.ledgerLabel
        val hits = peerPatterns.mapNotNull { (regex, label) ->
            if (regex.containsMatchIn(text) && !labelEquals(label, monitoredLabel)) label else null
        }.distinct()
        // Prefer the peer named after "to" / "ወደ".
        val toSlice = Regex("(?i)(?:to|ወደ)[^\\n.]{0,60}").find(text)?.value.orEmpty()
        hits.firstOrNull { label ->
            peerPatterns.any { (re, lab) -> lab == label && re.containsMatchIn(toSlice) }
        }?.let { return it }
        return hits.firstOrNull()
    }

    private fun defaultPeer(direction: TxDirection, monitored: PaymentChannel): String? =
        when (direction) {
            TxDirection.CASH_OUT -> null // unknown destination
            TxDirection.CASH_IN -> null
        }

    private fun labelEquals(a: String, b: String): Boolean =
        a.equals(b, ignoreCase = true) ||
            (a.equals("CBE", true) && b.equals("CBE Birr", true)) ||
            (a.equals("CBE Birr", true) && b.equals("CBE", true))
}
