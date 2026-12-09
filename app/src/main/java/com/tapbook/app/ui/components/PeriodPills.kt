package com.tapbook.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.navigation.PeriodFilter
import com.tapbook.app.ui.theme.ChipInk
import com.tapbook.app.ui.theme.HeaderBlue
import androidx.compose.ui.graphics.Color

@Composable
fun PeriodPills(
    copy: UiCopy,
    period: PeriodFilter,
    onPeriod: (PeriodFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PeriodFilter.entries.forEach { filter ->
            val selected = period == filter
            val label = when (filter) {
                PeriodFilter.ALL -> copy.all
                PeriodFilter.DAILY -> copy.daily
                PeriodFilter.WEEKLY -> copy.weekly
                PeriodFilter.MONTHLY -> copy.monthly
                PeriodFilter.YEARLY -> copy.yearly
            }
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = if (selected) 3.dp else 1.dp,
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) HeaderBlue else Color(0xFFD1D5DB)),
                modifier = Modifier.clickable { onPeriod(filter) }
            ) {
                Text(
                    text = label,
                    color = ChipInk,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
