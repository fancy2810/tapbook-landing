package com.tapbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapbook.app.localization.UiCopy

@Composable
fun NotifyAccessBanner(
    copy: UiCopy,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = "${copy.smsOff} — ${copy.grantPermission}",
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFB3261E))
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        color = Color.White,
        fontWeight = FontWeight.SemiBold
    )
}
