package com.tapbook.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Parses a typed date or month into an inclusive timestamp range. */
object DateQuery {

    private val patterns = listOf(
        "yyyy-MM-dd",
        "dd/MM/yyyy",
        "dd-MM-yyyy",
        "dd.MM.yyyy",
        "d MMM yyyy",
        "d MMMM yyyy",
        "MMM d yyyy",
        "MMMM d yyyy"
    )
    private val monthPatterns = listOf(
        "yyyy-MM",
        "MM/yyyy",
        "MMM yyyy",
        "MMMM yyyy"
    )

    fun parse(raw: String, now: Long = System.currentTimeMillis()): Pair<Long, Long>? {
        val q = raw.trim()
        if (q.length < 3) return null
        val locales = listOf(Locale.US, Locale.getDefault()).distinct()
        for (pattern in patterns) {
            for (locale in locales) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, locale).apply { isLenient = false }.parse(q)
                }.getOrNull() ?: continue
                return Formatters.todayBounds(parsed.time)
            }
        }
        for (pattern in monthPatterns) {
            for (locale in locales) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, locale).apply { isLenient = false }.parse(q)
                }.getOrNull() ?: continue
                return Formatters.monthBounds(parsed.time)
            }
        }
        weekdayBounds(q, now)?.let { return it }
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val monthName = q.lowercase()
        val months = (0..11).map { m ->
            cal.set(Calendar.MONTH, m)
            SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time).lowercase() to m
        }
        months.firstOrNull { monthName.contains(it.first) }?.let { (_, m) ->
            cal.timeInMillis = now
            cal.set(Calendar.MONTH, m)
            return Formatters.monthBounds(cal.timeInMillis)
        }
        return null
    }

    private fun weekdayBounds(raw: String, now: Long): Pair<Long, Long>? {
        val q = raw.lowercase()
        val names = listOf(
            Calendar.SUNDAY to listOf("sunday", "sun"),
            Calendar.MONDAY to listOf("monday", "mon"),
            Calendar.TUESDAY to listOf("tuesday", "tue", "tues"),
            Calendar.WEDNESDAY to listOf("wednesday", "wed"),
            Calendar.THURSDAY to listOf("thursday", "thu", "thur"),
            Calendar.FRIDAY to listOf("friday", "fri"),
            Calendar.SATURDAY to listOf("saturday", "sat")
        )
        val wanted = names.firstOrNull { (_, labels) ->
            labels.any { label -> Regex("\\b${Regex.escape(label)}\\b").containsMatchIn(q) }
        }?.first ?: return null
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val today = cal.get(Calendar.DAY_OF_WEEK)
        var delta = today - wanted
        if (delta <= 0) delta += 7
        cal.add(Calendar.DAY_OF_YEAR, -delta)
        return Formatters.todayBounds(cal.timeInMillis)
    }
}
