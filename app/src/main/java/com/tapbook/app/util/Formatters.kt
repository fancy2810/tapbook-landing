package com.tapbook.app.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    fun money(amount: Double, currency: String, locale: Locale = Locale.getDefault()): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "${nf.format(amount)} $currency"
    }

    fun time(timestamp: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

    fun dateTime(timestamp: Long): String =
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(timestamp))

    fun startOfDay(now: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun todayBounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val start = startOfDay(now)
        return start to start + 24L * 60 * 60 * 1000 - 1
    }

    fun clampToToday(origin: Long, now: Long = System.currentTimeMillis()): Long {
        val today = startOfDay(now)
        val day = startOfDay(origin)
        return if (day > today) today else origin
    }

    fun wouldPassToday(filter: com.tapbook.app.ui.navigation.PeriodFilter, origin: Long, delta: Int, now: Long = System.currentTimeMillis()): Boolean {
        if (delta <= 0) return false
        val next = shiftOrigin(filter, origin, delta)
        return startOfDay(next) > startOfDay(now)
    }

    fun monthBounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        return start.timeInMillis to (end.timeInMillis - 1)
    }

    fun weekBounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = now
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return start to start + 7L * 24 * 60 * 60 * 1000 - 1
    }

    fun yearBounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply { add(Calendar.YEAR, 1) }
        return start.timeInMillis to (end.timeInMillis - 1)
    }

    fun periodLabel(filter: com.tapbook.app.ui.navigation.PeriodFilter, origin: Long): String {
        return when (filter) {
            com.tapbook.app.ui.navigation.PeriodFilter.ALL -> "All"
            com.tapbook.app.ui.navigation.PeriodFilter.DAILY ->
                SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(Date(origin))
            com.tapbook.app.ui.navigation.PeriodFilter.WEEKLY -> {
                val (a, b) = weekBounds(origin)
                val fmt = SimpleDateFormat("dd MMM", Locale.getDefault())
                "${fmt.format(Date(a))} – ${fmt.format(Date(b))}"
            }
            com.tapbook.app.ui.navigation.PeriodFilter.MONTHLY ->
                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(origin))
            com.tapbook.app.ui.navigation.PeriodFilter.YEARLY ->
                SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(origin))
        }
    }

    fun shiftOrigin(filter: com.tapbook.app.ui.navigation.PeriodFilter, origin: Long, delta: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = origin }
        when (filter) {
            com.tapbook.app.ui.navigation.PeriodFilter.ALL -> Unit
            com.tapbook.app.ui.navigation.PeriodFilter.DAILY -> cal.add(Calendar.DAY_OF_YEAR, delta)
            com.tapbook.app.ui.navigation.PeriodFilter.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, delta)
            com.tapbook.app.ui.navigation.PeriodFilter.MONTHLY -> cal.add(Calendar.MONTH, delta)
            com.tapbook.app.ui.navigation.PeriodFilter.YEARLY -> cal.add(Calendar.YEAR, delta)
        }
        return cal.timeInMillis
    }
}
