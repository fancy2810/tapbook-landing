package com.tapbook.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapbook.app.data.local.entity.AppMode
import com.tapbook.app.localization.UiCopy

@Composable
fun ModeSwitcher(
    mode: AppMode,
    copy: UiCopy,
    onChange: (AppMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = mode == AppMode.TAXI,
            onClick = { onChange(AppMode.TAXI) },
            label = { Text(copy.taxi) }
        )
        FilterChip(
            selected = mode == AppMode.SHOP,
            onClick = { onChange(AppMode.SHOP) },
            label = { Text(copy.shop) }
        )
        FilterChip(
            selected = mode == AppMode.SALARY,
            onClick = { onChange(AppMode.SALARY) },
            label = { Text(copy.salary) }
        )
    }
}
