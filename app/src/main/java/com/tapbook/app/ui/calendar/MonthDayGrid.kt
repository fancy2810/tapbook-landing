package com.tapbook.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tapbook.app.ui.theme.ChipInk
import com.tapbook.app.ui.theme.HeaderBlue
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Local-calendar month grid that always emits consecutive day numbers 1..N
 * (so 20, 21, 22 never drop because of UTC DatePicker quirks).
 */
@Composable
fun MonthDayGrid(
    onPickDay: (Long) -> Unit,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis()
) {
    val origin = remember { mutableStateOf(startOfMonth(now)) }
    val monthCal = Calendar.getInstance().apply { timeInMillis = origin.value }
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDow = (monthCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        .get(Calendar.DAY_OF_WEEK)
    val lead = (firstDow - Calendar.SUNDAY + 7) % 7
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val title = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(origin.value))
    val cells = buildList {
        repeat(lead) { add(null) }
        for (day in 1..daysInMonth) add(day)
        while (size % 7 != 0) add(null)
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                origin.value = Calendar.getInstance().apply {
                    timeInMillis = origin.value
                    add(Calendar.MONTH, -1)
                }.timeInMillis
            }) { Text("<", fontSize = 20.sp, color = ChipInk) }
            Text(title, fontWeight = FontWeight.SemiBold, color = ChipInk)
            val next = Calendar.getInstance().apply {
                timeInMillis = origin.value
                add(Calendar.MONTH, 1)
            }
            val canForward = next.get(Calendar.YEAR) < today.get(Calendar.YEAR) ||
                (next.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                    next.get(Calendar.MONTH) <= today.get(Calendar.MONTH))
            IconButton(onClick = { if (canForward) origin.value = next.timeInMillis }, enabled = canForward) {
                Text(">", fontSize = 20.sp, color = if (canForward) ChipInk else Color.LightGray)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(it, modifier = Modifier.size(36.dp), fontWeight = FontWeight.Bold, color = ChipInk, fontSize = 12.sp)
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                week.forEach { day ->
                    val disabled = day == null || isAfterToday(monthCal, day, today)
                    val selected = day != null &&
                        monthCal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                        monthCal.get(Calendar.MONTH) == today.get(Calendar.MONTH) &&
                        day == today.get(Calendar.DAY_OF_MONTH)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .then(
                                if (selected) Modifier.background(HeaderBlue)
                                else Modifier.border(1.dp, Color(0xFFE5E7EB), CircleShape)
                            )
                            .clickable(enabled = !disabled && day != null) {
                                onPickDay(localNoon(monthCal, day!!))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day?.toString().orEmpty(),
                            color = when {
                                disabled -> Color(0xFFD1D5DB)
                                selected -> Color.White
                                else -> ChipInk
                            },
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

private fun startOfMonth(now: Long): Long = Calendar.getInstance().apply {
    timeInMillis = now
    set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 12)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun localNoon(month: Calendar, day: Int): Long = (month.clone() as Calendar).apply {
    set(Calendar.DAY_OF_MONTH, day)
    set(Calendar.HOUR_OF_DAY, 12)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun isAfterToday(month: Calendar, day: Int, today: Calendar): Boolean {
    val probe = (month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
    return probe.get(Calendar.YEAR) > today.get(Calendar.YEAR) ||
        (probe.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            probe.get(Calendar.MONTH) > today.get(Calendar.MONTH)) ||
        (probe.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            probe.get(Calendar.MONTH) == today.get(Calendar.MONTH) &&
            day > today.get(Calendar.DAY_OF_MONTH))
}
