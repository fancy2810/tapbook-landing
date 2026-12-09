package com.tapbook.app.sms

import java.security.MessageDigest

/**
 * Stable identity across SMS + NotificationListener for the same payment.
 * Prefers bank transaction reference; otherwise amount + direction + channel +
 * a short body stem (so truncated NLS text still matches the full SMS) + time bucket.
 */
object PaymentFingerprint {
    /** SMS vs notification clocks can differ by a few minutes. */
    const val WINDOW_MS = 180_000L

    fun of(parsed: ParsedPayment, body: String, timestamp: Long): String {
        val ref = parsed.reference?.trim()?.uppercase().orEmpty()
        val amountKey = "%.2f".format(parsed.amount)
        val material = if (ref.length >= 5) {
            // Reference is unique enough across SMS/NLS even if channel detect differs slightly.
            "ref|$ref|$amountKey|${parsed.currency}"
        } else {
            // Omit direction so SMS/NLS of the same payment still collide after direction fixes.
            val stem = bodyStem(body)
            "body|${parsed.channel.id}|$amountKey|${parsed.currency}|$stem|${timestamp / WINDOW_MS}"
        }
        return sha256(material)
    }

    /** Letters/digits only, collapsed — stable across truncated notification text. */
    fun bodyStem(body: String): String {
        val compact = body.lowercase()
            .replace(Regex("[^a-z0-9\\u1200-\\u137f]+"), "")
        return compact.take(96)
    }

    fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
