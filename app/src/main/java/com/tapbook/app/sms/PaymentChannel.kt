package com.tapbook.app.sms

/**
 * Known payment rails. Ethiopian wallets/banks are grouped for the local dropdown;
 * cards and global wallets appear for international regions.
 */
enum class PaymentChannel(
    val id: String,
    val displayName: String,
    val region: Region,
    val senderHints: List<String>,
    val bodyHints: List<String>
) {
    TELEBIRR(
        "telebirr",
        "Telebirr",
        Region.ETHIOPIA,
        listOf("telebirr", "ethiotelecom", "127", "829", "tele birr"),
        listOf(
            "telebirr", "tele birr", "ethio telecom",
            "ቴሌብር", "ቴሌ ብር", "ቴሌብር አካውንት", "ቴሌ ብር አካውንት"
        )
    ),
    CBE_BIRR(
        "cbe_birr",
        "CBE Birr",
        Region.ETHIOPIA,
        listOf("cbebirr", "cbe birr", "cbe-birr"),
        listOf("cbe birr", "cbebirr", "ሲቢኢ ብር", "ሲ.ቢ.ኢ ብር")
    ),
    CBE(
        "cbe",
        "Commercial Bank of Ethiopia",
        Region.ETHIOPIA,
        listOf("cbe", "combanketh", "cbebank", "cbe alert"),
        listOf(
            "commercial bank of ethiopia", "cbe account",
            "የኢትዮጵያ ንግድ ባንክ", "ንግድ ባንክ"
        )
    ),
    MPESA(
        "mpesa",
        "M-Pesa",
        Region.ETHIOPIA,
        listOf("mpesa", "m-pesa", "safaricom"),
        listOf("m-pesa", "mpesa")
    ),
    ABYSSINIA(
        "abyssinia",
        "Bank of Abyssinia",
        Region.ETHIOPIA,
        listOf("boa alert", "boaalert", "bankofabyssinia", "abyssinia", "abysinia", "boa"),
        listOf(
            "bank of abyssinia", "abyssinia bank", "bankofabyssinia",
            "abyssinia", "abysinia", "አቢሲኒያ", "የአቢሲኒያ ባንክ",
            "boa a/c", "boa account", "boa"
        )
    ),
    AMHARA(
        "amhara",
        "Amhara Bank",
        Region.ETHIOPIA,
        listOf("amharabank", "amhara bank", "amhara"),
        listOf("amhara bank", "amharabank", "አማራ ባንክ", "የአማራ ባንክ")
    ),
    AWASH(
        "awash",
        "Awash Bank",
        Region.ETHIOPIA,
        listOf("awashbank", "awash bank", "awash"),
        listOf("awash bank", "awashbank", "አዋሽ ባንክ", "የአዋሽ ባንክ")
    ),
    ABAY(
        "abay",
        "Abay Bank",
        Region.ETHIOPIA,
        listOf("abaybank", "abay bank", "abay"),
        listOf("abay bank", "abaybank", "አባይ")
    ),
    OROMIA(
        "oromia",
        "Oromia Bank",
        Region.ETHIOPIA,
        listOf("oromia", "orint", "cooporomia"),
        listOf("oromia bank", "cooperative bank of oromia")
    ),
    SIINQEE(
        "siinqee",
        "Siinqee Bank",
        Region.ETHIOPIA,
        listOf("siinqee", "sinqee"),
        listOf("siinqee")
    ),
    OTHER_ET(
        "other_et",
        "Other Ethiopian bank",
        Region.ETHIOPIA,
        emptyList(),
        emptyList()
    ),
    PAYPAL(
        "paypal",
        "PayPal",
        Region.INTERNATIONAL,
        listOf("paypal"),
        listOf("paypal")
    ),
    VENMO(
        "venmo",
        "Venmo",
        Region.INTERNATIONAL,
        listOf("venmo"),
        listOf("venmo")
    ),
    ZELLE(
        "zelle",
        "Zelle",
        Region.INTERNATIONAL,
        listOf("zelle"),
        listOf("zelle")
    ),
    WISE(
        "wise",
        "Wise",
        Region.INTERNATIONAL,
        listOf("wise", "transferwise"),
        listOf("wise.com", "transferwise")
    ),
    REVOLUT(
        "revolut",
        "Revolut",
        Region.INTERNATIONAL,
        listOf("revolut"),
        listOf("revolut")
    ),
    CARD(
        "card",
        "Card",
        Region.INTERNATIONAL,
        listOf("visa", "mastercard", "amex", "stripe"),
        listOf("visa", "mastercard", "card ending")
    ),
    GENERIC_BANK(
        "bank",
        "Bank transfer",
        Region.INTERNATIONAL,
        emptyList(),
        emptyList()
    );

    enum class Region { ETHIOPIA, INTERNATIONAL }

    /** Compact label for ledger rows / PDF (e.g. BOA, Telebirr, CBE). */
    val ledgerLabel: String
        get() = when (this) {
            TELEBIRR -> "Telebirr"
            CBE_BIRR -> "CBE Birr"
            CBE -> "CBE"
            MPESA -> "M-Pesa"
            ABYSSINIA -> "BOA"
            AMHARA -> "Amhara Bank"
            AWASH -> "Awash Bank"
            ABAY -> "Abay Bank"
            OROMIA -> "Oromia Bank"
            SIINQEE -> "Siinqee"
            OTHER_ET -> "Other bank"
            else -> displayName
        }

    companion object {
        fun ethiopianDropdown(): List<PaymentChannel> = entries.filter { it.region == Region.ETHIOPIA }

        fun internationalOptions(): List<PaymentChannel> = entries.filter { it.region == Region.INTERNATIONAL }

        fun fromId(id: String): PaymentChannel =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GENERIC_BANK

        fun detect(sender: String, body: String): PaymentChannel {
            if (UnauthorizedSenders.blocked(sender, body)) return GENERIC_BANK
            val from = sender.lowercase()
            val haystack = "$sender $body".lowercase()
            val ranked = entries.filter { it.senderHints.isNotEmpty() || it.bodyHints.isNotEmpty() }
            // SMS/app sender is authoritative for which rail is monitored.
            // Body hints only break ties / fill in when the sender is generic
            // (so "transferred to Bank of Abyssinia" does not steal a Telebirr cash-out).
            val best = ranked.mapNotNull { ch ->
                val senderHit = ch.senderHints.filter { from.contains(it) }.maxOfOrNull { it.length } ?: 0
                val bodyHit = ch.bodyHints.filter { haystack.contains(it) }.maxOfOrNull { it.length } ?: 0
                val score = when {
                    senderHit > 0 -> 1_000 + senderHit
                    bodyHit > 0 -> bodyHit
                    else -> 0
                }
                if (score <= 0) null else ch to score
            }.maxWithOrNull(compareBy({ it.second }, { it.first.displayName.length }))
            val chosen = best?.first ?: return GENERIC_BANK
            if (chosen == CBE && UnauthorizedSenders.blocked(sender, body)) return GENERIC_BANK
            return chosen
        }
    }
}
