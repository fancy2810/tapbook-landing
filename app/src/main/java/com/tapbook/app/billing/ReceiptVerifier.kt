package com.tapbook.app.billing

/**
 * Strict plan-receipt checks: receiver, amount, recency, and under/over payment.
 */
object ReceiptVerifier {

    const val EPS = 0.009
    private const val MAX_AGE_MS = 48L * 60 * 60 * 1000

    enum class AmountKind { UNDER, EXACT, OVER }

    fun parseAmount(raw: String?): Double? {
        val compact = raw.orEmpty().trim().replace(",", "").replace(Regex("[^0-9.]"), "")
        if (compact.isBlank()) return null
        val amount = compact.toDoubleOrNull() ?: return null
        if (amount <= 0.0 || amount >= 1_000_000) return null
        return amount
    }

    fun classify(paid: Double, price: Double): AmountKind {
        val delta = paid - price
        return when {
            delta < -EPS -> AmountKind.UNDER
            delta > EPS -> AmountKind.OVER
            else -> AmountKind.EXACT
        }
    }

    fun excess(paid: Double, price: Double): Double =
        (paid - price).coerceAtLeast(0.0)

    fun matchesReceiver(haystack: String, dest: PaymentReceiverConfig.Destination): Boolean {
        val hay = haystack.lowercase().replace(Regex("[^a-z0-9\\u1200-\\u137F]"), "")
        if (hay.isBlank()) return false
        val accountDigits = dest.account.filter { it.isDigit() }
        val hayDigits = haystack.filter { it.isDigit() }
        if (accountDigits.length >= 6) {
            val tail = accountDigits.takeLast(6)
            if (hayDigits.contains(tail) || hay.contains(tail)) return true
        }
        val nameParts = PaymentReceiverConfig.RECEIVER_NAME.lowercase()
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
        if (nameParts.isNotEmpty() && nameParts.all { part -> hay.contains(part.replace(" ", "")) }) {
            return true
        }
        return false
    }

    fun dateIsAcceptable(takenAt: Long?, now: Long = System.currentTimeMillis()): Boolean {
        val at = takenAt ?: return false
        if (at > now + 3_600_000L) return false
        return now - at <= MAX_AGE_MS
    }

    fun isAllowedPlanChannel(channel: com.tapbook.app.sms.PaymentChannel): Boolean {
        return channel == com.tapbook.app.sms.PaymentChannel.TELEBIRR ||
            channel == com.tapbook.app.sms.PaymentChannel.CBE_BIRR ||
            channel == com.tapbook.app.sms.PaymentChannel.CBE
    }

    fun destinationConfigured(dest: PaymentReceiverConfig.Destination): Boolean {
        val digits = dest.account.filter { it.isDigit() }
        return digits.length >= 6 && PaymentReceiverConfig.RECEIVER_NAME.isNotBlank()
    }
}
