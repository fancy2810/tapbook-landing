package com.tapbook.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapbook.app.localization.AppCountry
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.sms.TrackedChannels

@Composable
fun ChannelPicker(
    copy: UiCopy,
    countryCode: String,
    selectedIds: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ethiopia = AppCountry.fromCode(countryCode).isEthiopia
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(copy.trackedAccounts, style = MaterialTheme.typography.titleMedium)
        Text(copy.trackedAccountsBody, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TrackedChannels.selectable(ethiopia).forEach { channel ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = channel.id in selectedIds,
                    onCheckedChange = { onToggle(channel.id, it) }
                )
                Text(channel.displayName)
            }
        }
    }
}
