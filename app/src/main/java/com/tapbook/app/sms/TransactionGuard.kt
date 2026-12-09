package com.tapbook.app.sms

/**
 * Rejects non-transaction SMS/notifications so amounts are never guessed
 * from PIN errors, OTPs, helplines (e.g. "ወደ 126 ይደውሉ"), or promo text.
 */
object TransactionGuard {

    private val rejectAlways = listOf(
        "otp", "one time password", "one-time password", "verification code",
        "your code is", "auth code", "authentication code",
        "wrong pin", "incorrect pin", "invalid pin", "invalid password",
        "wrong password", "incorrect password", "pin you entered",
        "enter your pin", "enter pin", "secret number", "passcode",
        "የሚስጥር ቁጥር", "የይለፍ ቃል", "ትክክል አይደለም", "የተሳሳተ ፒን", "የተሳሳተ የሚስጥር",
        "ፒን ትክክል አይደለም", "ያስገቡት የሚስጥር"
    )

    private val rejectUnlessTransfer = listOf(
        "promo", "congratulations", "airtime", "data bundle", "win a prize",
        "customer care", "customer service", "helpline", "short code",
        "reset your", "try again", "please try", "dial *",
        "ይቅርታ", "ይደውሉ", "እንደገና ይሞክሩ", "አልተሳካም"
    )

    private val transferVerbs = listOf(
        "received", "credited", "deposited", "you got", "has been credited",
        "successfully received", "payment received", "incoming", "credit alert",
        "you have sent", "you sent", "debited", "withdrawn", "you have paid",
        "payment sent", "transferred to", "transferred from", "successfully transferred",
        "you have successfully transferred", "debit alert", "sent to", "paid to",
        "cash out", "purchase", "withdraw", "from account", "to account",
        "ተቀብለዋል", "ተቀብለህ", "ገቢ ሆኗል", "ልከዋል", "ተከፍሏል", "ተቀንሷል",
        "ተሞልቷል", "ገብቷል", "ተጨምሯል", "ወጥቷል", "አስተላልፈዋል", "አስተላለፉ",
        "ተላልፏልልዎታል"
    )

    private val callOrShortCode = Regex(
        "(?i)(?:call|dial|phone|ይደውሉ|ደውሉ|short\\s*code|helpline)\\s*[:\\-]?\\s*\\d{2,6}\\b" +
            "|ወደ\\s*\\d{2,6}\\b" +
            "|\\bto\\s+\\d{2,6}\\s*(?:call|dial|ይደውሉ)"
    )

    fun isNonTransaction(body: String): Boolean {
        val text = body.trim()
        if (text.isEmpty()) return false
        val lower = text.lowercase()
        if (rejectAlways.any { lower.contains(it) }) return true
        val transfer = hasTransferVerb(text)
        if (!transfer && rejectUnlessTransfer.any { lower.contains(it) }) return true
        if (!transfer && callOrShortCode.containsMatchIn(text)) return true
        return false
    }

    fun hasTransferVerb(body: String): Boolean {
        val lower = body.lowercase()
        return transferVerbs.any { marker ->
            if (marker.any { it.code > 127 }) body.contains(marker)
            else lower.contains(marker.lowercase())
        } ||
            body.contains("ገቢ") ||
            body.contains("ወጪ") ||
            body.contains("አስተላልፈዋል") ||
            body.contains("ተላልፏል")
    }

    fun amountInCallOrShortCodeContext(body: String, matchStart: Int, matchEnd: Int): Boolean {
        val start = (matchStart - 18).coerceAtLeast(0)
        val end = (matchEnd + 18).coerceAtMost(body.length)
        val window = body.substring(start, end)
        return callOrShortCode.containsMatchIn(window) ||
            Regex("ወደ\\s*\\d").containsMatchIn(window)
    }

    private val shortCodes = setOf(126L, 127L, 180L, 804L, 829L, 902L, 907L, 911L, 940L, 980L, 991L, 999L, 8397L)

    fun looksLikeFalseHelplineEntry(
        amount: Double,
        rawSms: String,
        payerName: String? = null,
        reference: String? = null
    ): Boolean {
        if (rawSms.isNotBlank() && isNonTransaction(rawSms)) return true
        if (amount != amount.toLong().toDouble()) return false
        val whole = amount.toLong()
        if (rawSms.isNotBlank() &&
            (Regex("ወደ\\s*$whole\\b").containsMatchIn(rawSms) ||
                Regex("(?i)(?:call|dial|ይደውሉ)\\s*[:\\-]?\\s*$whole\\b").containsMatchIn(rawSms))
        ) {
            return true
        }
        if (whole !in shortCodes) return false
        val named = !payerName.isNullOrBlank() && payerName.any { it.isLetter() }
        if (named || !reference.isNullOrBlank()) return false
        return true
    }
}
