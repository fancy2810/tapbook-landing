package com.tapbook.app.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.DetectedAccountEntity
import com.tapbook.app.data.local.entity.DeviceRole
import com.tapbook.app.localization.AppCountry
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.sms.AccountDigits
import com.tapbook.app.sms.PaymentChannel
import com.tapbook.app.sms.TrackedChannels
import com.tapbook.app.ui.components.ChannelPicker
import com.tapbook.app.ui.theme.ChipInk
import com.tapbook.app.ui.theme.HeaderBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    copy: UiCopy,
    settings: AppSettingsEntity,
    detected: List<DetectedAccountEntity>,
    joinCodeInput: String,
    onToggleChannel: (String, Boolean) -> Unit,
    onToggleAccount: (String, String, Boolean) -> Unit,
    onAddAccount: (String, String, String) -> Unit,
    onRole: (DeviceRole) -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoin: () -> Unit,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val selectedKeys = AccountDigits.decodeKeys(settings.trackedAccountKeys)
    val realAccounts = detected.filter { !AccountDigits.isPlaceholder(it.suffix, it.label) }
        .sortedWith(compareBy({ it.channelId }, { it.suffix }))
    val ethiopia = AppCountry.fromCode(settings.countryCode).isEthiopia
    val channels = TrackedChannels.selectable(ethiopia)
    val channelOpen = remember { mutableStateOf(false) }
    val addChannel = remember { mutableStateOf(channels.firstOrNull()?.id.orEmpty()) }
    val addLabel = remember { mutableStateOf("") }
    val addDigits = remember { mutableStateOf("") }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(copy.accounts, style = MaterialTheme.typography.headlineSmall)
            Text(copy.role, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.isOwner,
                    onClick = { onRole(DeviceRole.OWNER) },
                    label = { Text(copy.ownerRole) }
                )
                FilterChip(
                    selected = settings.isStaff,
                    onClick = { onRole(DeviceRole.STAFF) },
                    label = { Text(copy.staffRole) }
                )
            }
            Text(copy.switchRoleBody, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (settings.isOwner) {
            item {
                ChannelPicker(
                    copy = copy,
                    countryCode = settings.countryCode,
                    selectedIds = settings.trackedIds(),
                    onToggle = onToggleChannel
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.detectedAccounts, style = MaterialTheme.typography.titleMedium)
                    Text(copy.selectAccountsDigits, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (realAccounts.isEmpty()) {
                        Text(copy.noDetectedAccounts, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(realAccounts, key = { "${it.channelId}:${it.suffix}" }) { account ->
                val key = AccountDigits.key(account.channelId, account.suffix)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = key in selectedKeys,
                        onCheckedChange = { onToggleAccount(account.channelId, account.suffix, it) }
                    )
                    Column {
                        Text(
                            AccountDigits.display(account.suffix),
                            color = HeaderBlue,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 22.sp
                        )
                        Text(
                            account.label.ifBlank { PaymentChannel.fromId(account.channelId).displayName },
                            color = ChipInk,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            PaymentChannel.fromId(account.channelId).displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.addAccount, style = MaterialTheme.typography.titleMedium)
                    ExposedDropdownMenuBox(expanded = channelOpen.value, onExpandedChange = { channelOpen.value = it }) {
                        OutlinedTextField(
                            value = PaymentChannel.fromId(addChannel.value).displayName,
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier
                                .menuAnchor(type = MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(channelOpen.value) }
                        )
                        ExposedDropdownMenu(expanded = channelOpen.value, onDismissRequest = { channelOpen.value = false }) {
                            channels.forEach { channel ->
                                DropdownMenuItem(
                                    text = { Text(channel.displayName) },
                                    onClick = {
                                        addChannel.value = channel.id
                                        channelOpen.value = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = addLabel.value,
                        onValueChange = { addLabel.value = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(copy.accountLabelHint) }
                    )
                    OutlinedTextField(
                        value = addDigits.value,
                        onValueChange = { addDigits.value = it.filter { ch -> ch.isDigit() }.take(6) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(copy.accountDigitsHint) }
                    )
                    Button(
                        onClick = {
                            onAddAccount(addChannel.value, addDigits.value, addLabel.value)
                            addDigits.value = ""
                            addLabel.value = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = AccountDigits.isRealSuffix(addDigits.value)
                    ) { Text(copy.save) }
                }
            }
            item {
                Text(copy.joinCode, style = MaterialTheme.typography.titleMedium)
                Text(settings.joinCode ?: "—", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(
                    onClick = {
                        val code = settings.joinCode ?: return@OutlinedButton
                        clipboard.setText(AnnotatedString(code))
                        onCopied()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(copy.copyCode) }
            }
        } else {
            item {
                Text(copy.joinCode, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = joinCodeInput.ifBlank { settings.joinCode.orEmpty() },
                    onValueChange = onJoinCodeChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(copy.joinCodeHint) }
                )
                OutlinedButton(onClick = onJoin, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.join)
                }
            }
        }
    }
}
