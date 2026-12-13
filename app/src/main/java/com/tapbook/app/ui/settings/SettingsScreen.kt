package com.tapbook.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapbook.app.billing.Plan
import com.tapbook.app.data.local.entity.AppMode
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.DeviceRole
import com.tapbook.app.localization.AppCountry
import com.tapbook.app.localization.AppLanguage
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.pdf.FinancialReportLabels
import com.tapbook.app.sync.WorkspaceMember
import com.tapbook.app.ui.components.ChannelPicker
import com.tapbook.app.ui.components.ModeSwitcher
import com.tapbook.app.ui.onboarding.AccountTypeLabels

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    copy: UiCopy,
    settings: AppSettingsEntity,
    notifyGranted: Boolean,
    onMode: (AppMode) -> Unit,
    onCountry: (AppCountry) -> Unit,
    onLanguage: (String) -> Unit,
    onToggleChannel: (String, Boolean) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestSms: () -> Unit = {},
    onPlans: () -> Unit,
    onLeaveWorkspace: () -> Unit,
    onCopied: () -> Unit,
    onRole: (DeviceRole) -> Unit = {},
    salesMembers: List<WorkspaceMember> = emptyList(),
    onRefreshSalesMembers: () -> Unit = {},
    onRemoveSalesMembers: (List<String>) -> Unit = {},
    onFinancialReport: () -> Unit = {},
    onSwitchToCorporate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val accountLabels = AccountTypeLabels.forLanguage(settings.languageCode)
    val reportLabels = FinancialReportLabels.forLanguage(settings.languageCode)
    val confirmCorporate = remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateOf(setOf<String>()) }
    val pendingRemoveIds = remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(salesMembers) {
        val live = salesMembers.map { it.deviceId }.toSet()
        selectedIds.value = selectedIds.value.filter { it in live }.toSet()
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(copy.settings, style = MaterialTheme.typography.headlineSmall)
            if (settings.isStaff) {
                Text(copy.staffViewOnly, color = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(copy.mode, style = MaterialTheme.typography.titleMedium)
                ModeSwitcher(mode = settings.mode, copy = copy, onChange = onMode, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            LanguagePicker(copy, settings.languageCode, onLanguage)
        }
        if (settings.isOwner) {
            item {
                CountryPicker(copy, settings.countryCode, onCountry)
            }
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
                    Text(accountLabels.settingsTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        accountLabels.name(settings.account),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (settings.isPersonalAccount) {
                        Text(
                            accountLabels.personalNoCode,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { confirmCorporate.value = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(accountLabels.switchToCorporate)
                        }
                    }
                }
            }
            if (settings.canShareWorkspace) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.joinCode, style = MaterialTheme.typography.titleMedium)
                    Text(settings.joinCode ?: "—", style = MaterialTheme.typography.headlineSmall)
                    OutlinedButton(
                        onClick = {
                            val code = settings.joinCode ?: return@OutlinedButton
                            clipboard.setText(AnnotatedString(code))
                            onCopied()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(copy.copyCode)
                    }
                    Text(copy.ownerRoleBody, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (settings.canShareWorkspace) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.salesMembersTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        copy.salesMembersCount.replace("{n}", salesMembers.size.toString()),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (selectedIds.value.isNotEmpty()) {
                        Text(
                            copy.salesMembersSelected.replace("{n}", selectedIds.value.size.toString()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onRefreshSalesMembers,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(copy.salesMembersRefresh)
                    }
                    if (salesMembers.isEmpty()) {
                        Text(
                            copy.salesMembersEmpty,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        salesMembers.forEachIndexed { index, member ->
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            }
                            val checked = member.deviceId in selectedIds.value
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds.value = if (checked) {
                                            selectedIds.value - member.deviceId
                                        } else {
                                            selectedIds.value + member.deviceId
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { enable ->
                                        selectedIds.value = if (enable) {
                                            selectedIds.value + member.deviceId
                                        } else {
                                            selectedIds.value - member.deviceId
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        member.displayName.ifBlank { member.deviceId.takeLast(8) },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${copy.salesMemberActive} · …${member.deviceId.takeLast(6)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = { pendingRemoveIds.value = listOf(member.deviceId) }
                                ) {
                                    Text(copy.removeSalesMember, color = Color(0xFFC62828))
                                }
                            }
                        }
                        Button(
                            onClick = {
                                pendingRemoveIds.value = selectedIds.value.toList()
                            },
                            enabled = selectedIds.value.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(copy.removeSelectedSales)
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (notifyGranted) copy.smsOn else copy.smsOff, style = MaterialTheme.typography.titleMedium)
                    Text(copy.smsPermissionBody, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onRequestSms, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.grantSms)
                    }
                    if (!notifyGranted) {
                        Button(onClick = onOpenNotificationAccess, modifier = Modifier.fillMaxWidth()) {
                            Text(copy.grantPermission)
                        }
                    }
                }
            }
            item {
                val plan = Plan.fromId(settings.activePlanId)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.plans, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = plan?.let { p ->
                            val name = when (p.tier) {
                                Plan.Tier.PERSONAL -> copy.planPersonal
                                Plan.Tier.CORPORATE -> copy.planCorporate
                            }
                            "$name · ${p.priceLabel}"
                        } ?: copy.noActivePlan,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onPlans, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.plans)
                    }
                }
            }
        } else {
            item {
                Text("${copy.joinCode}: ${settings.joinCode ?: "—"}")
                OutlinedButton(onClick = onLeaveWorkspace, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.leaveWorkspace)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(copy.report, style = MaterialTheme.typography.titleMedium)
                Text(
                    reportLabels.menuBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onFinancialReport, modifier = Modifier.fillMaxWidth()) {
                    Text(reportLabels.menuLabel)
                }
            }
        }
        item {
            SupportAndLegalSections(languageCode = settings.languageCode)
        }
    }
    if (confirmCorporate.value) {
        AlertDialog(
            onDismissRequest = { confirmCorporate.value = false },
            title = { Text(accountLabels.switchConfirmTitle) },
            text = { Text(accountLabels.switchConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCorporate.value = false
                        onSwitchToCorporate()
                    }
                ) { Text(accountLabels.switchToCorporate) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCorporate.value = false }) { Text(accountLabels.cancel) }
            }
        )
    }
    pendingRemoveIds.value?.let { ids ->
        val names = salesMembers
            .filter { it.deviceId in ids }
            .joinToString("\n") { member ->
                "• ${member.displayName.ifBlank { member.deviceId.takeLast(8) }}"
            }
        val multi = ids.size > 1
        AlertDialog(
            onDismissRequest = { pendingRemoveIds.value = null },
            title = {
                Text(if (multi) copy.removeSelectedSalesTitle else copy.removeSalesMemberTitle)
            },
            text = {
                Text(
                    buildString {
                        append(if (multi) copy.removeSelectedSalesBody else copy.removeSalesMemberBody)
                        if (names.isNotBlank()) {
                            append("\n\n")
                            append(names)
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveSalesMembers(ids)
                        selectedIds.value = selectedIds.value - ids.toSet()
                        pendingRemoveIds.value = null
                    }
                ) {
                    Text(
                        if (multi) copy.removeSelectedSales else copy.removeSalesMember,
                        color = Color(0xFFC62828)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveIds.value = null }) { Text(copy.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryPicker(
    copy: UiCopy,
    selectedCode: String,
    onCountry: (AppCountry) -> Unit
) {
    val expanded = remember { mutableStateOf(false) }
    val selected = AppCountry.fromCode(selectedCode)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(copy.country, style = MaterialTheme.typography.titleMedium)
        ExposedDropdownMenuBox(expanded = expanded.value, onExpandedChange = { expanded.value = it }) {
            OutlinedTextField(
                value = selected.displayName,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .menuAnchor(type = MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded.value) }
            )
            ExposedDropdownMenu(expanded = expanded.value, onDismissRequest = { expanded.value = false }) {
                AppCountry.all.forEach { country ->
                    DropdownMenuItem(
                        text = { Text(country.displayName) },
                        onClick = {
                            onCountry(country)
                            expanded.value = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePicker(
    copy: UiCopy,
    selectedCode: String,
    onLanguage: (String) -> Unit
) {
    val expanded = remember { mutableStateOf(false) }
    val selected = AppLanguage.fromCode(selectedCode)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(copy.language, style = MaterialTheme.typography.titleMedium)
        ExposedDropdownMenuBox(expanded = expanded.value, onExpandedChange = { expanded.value = it }) {
            OutlinedTextField(
                value = selected.displayName,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .menuAnchor(type = MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded.value) }
            )
            ExposedDropdownMenu(expanded = expanded.value, onDismissRequest = { expanded.value = false }) {
                AppLanguage.all.forEach { language ->
                    DropdownMenuItem(
                        text = { Text(language.displayName) },
                        onClick = {
                            onLanguage(language.code)
                            expanded.value = false
                        }
                    )
                }
            }
        }
    }
}
