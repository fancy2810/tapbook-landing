package com.tapbook.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.theme.CashInGreen
import com.tapbook.app.ui.theme.CashOutRed
import com.tapbook.app.ui.theme.ChipInk
import com.tapbook.app.util.Formatters

@Composable
fun TotalsBar(
    copy: UiCopy,
    cashIn: Double,
    cashOut: Double,
    currency: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TotalCell(copy.totalCashIn, Formatters.money(cashIn, currency), CashInGreen)
            TotalCell(copy.totalCashOut, Formatters.money(cashOut, currency), CashOutRed)
            TotalCell(copy.balance, Formatters.money(cashIn - cashOut, currency), ChipInk)
        }
    }
}

@Composable
private fun TotalCell(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}
