package com.tapbook.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.theme.CashInGreen
import com.tapbook.app.ui.theme.CashOutRed

@Composable
fun DirectionToggleBar(
    copy: UiCopy,
    showIn: Boolean,
    showOut: Boolean,
    onToggleIn: () -> Unit,
    onToggleOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxWidth(), color = Color.White, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DirectionButton(
                label = copy.cashIn,
                selected = showIn,
                color = CashInGreen,
                onClick = onToggleIn,
                modifier = Modifier.weight(1f)
            )
            DirectionButton(
                label = copy.cashOut,
                selected = showOut,
                color = CashOutRed,
                onClick = onToggleOut,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun DirectionButton(
    label: String,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) color else Color.White,
            contentColor = if (selected) Color.White else color
        ),
        border = BorderStroke(1.dp, color)
    ) {
        Text(if (selected) "✓ $label" else label, fontWeight = FontWeight.SemiBold)
    }
}
