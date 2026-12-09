package com.tapbook.app.sponsor

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Live window for a sponsorship banner. endsAtMs <= 0 means no expiry (built-ins).
 */
object SponsorSchedule {

    fun isLive(
        isActive: Boolean,
        startsAtMs: Long,
        endsAtMs: Long,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isActive) return false
        if (startsAtMs > 0L && now < startsAtMs) return false
        if (endsAtMs > 0L && now >= endsAtMs) return false
        return true
    }

    fun isExpired(endsAtMs: Long, now: Long = System.currentTimeMillis()): Boolean =
        endsAtMs > 0L && now >= endsAtMs

    /** Parse Supabase timestamptz / epoch millis / epoch seconds. */
    fun parseInstant(raw: Any?): Long {
        when (raw) {
            null -> return 0L
            is Number -> {
                val n = raw.toLong()
                return if (n in 1..999_999_999_999L) n * 1000L else n
            }
            is String -> {
                val text = raw.trim()
                if (text.isEmpty() || text.equals("null", true)) return 0L
                text.toLongOrNull()?.let { n ->
                    return if (n in 1..999_999_999_999L) n * 1000L else n
                }
                val patterns = listOf(
                    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                    "yyyy-MM-dd'T'HH:mm:ssXXX",
                    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss'Z'",
                    "yyyy-MM-dd HH:mm:ssXXX",
                    "yyyy-MM-dd HH:mm:ss"
                )
                for (pattern in patterns) {
                    runCatching {
                        val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        return fmt.parse(text)?.time ?: 0L
                    }
                }
            }
        }
        return 0L
    }
}
