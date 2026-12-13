package com.tapbook.app.ui.export

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.sms.PaymentChannel
import com.tapbook.app.sms.TrackedChannels
import com.tapbook.app.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    copy: UiCopy,
    languageCode: String,
    countryCode: String,
    taxiMode: Boolean,
    reportsEnabled: Boolean = true,
    professionalReportsEnabled: Boolean = true,
    onExport: (ExportOptions) -> Unit,
    onFinancialReport: (() -> Unit)? = null,
    onUpgrade: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val labels = remember(languageCode) { ExportLabels.forLanguage(languageCode) }
    val format = remember(professionalReportsEnabled) {
        mutableStateOf(
            if (professionalReportsEnabled) ReportFormat.PROFESSIONAL_STATEMENT
            else ReportFormat.BASIC_LEDGER
        )
    }
    val period = remember { mutableStateOf(ExportPeriodPreset.TODAY) }
    val hideBalance = remember { mutableStateOf(false) }
    val channelId = remember { mutableStateOf<String?>(null) }
    val customFrom = remember { mutableStateOf<Long?>(Formatters.startOfDay()) }
    val customTo = remember { mutableStateOf<Long?>(Formatters.startOfDay()) }
    val pickingStart = remember { mutableStateOf(false) }
    val pickingEnd = remember { mutableStateOf(false) }
    val bankMenuOpen = remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val banks = remember(countryCode) {
        TrackedChannels.selectable(countryCode.equals("ET", ignoreCase = true))
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(labels.title, style = MaterialTheme.typography.titleLarge)

            if (!reportsEnabled) {
                Text(copy.reportsCorporateOnly)
                Button(onClick = onUpgrade, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.upgradeToCorporate)
                }
                return@Column
            }

            Text(labels.formatTitle, style = MaterialTheme.typography.titleMedium)
            if (professionalReportsEnabled) {
                FormatOption(
                    title = labels.professional,
                    body = labels.professionalBody,
                    selected = format.value == ReportFormat.PROFESSIONAL_STATEMENT,
                    onClick = { format.value = ReportFormat.PROFESSIONAL_STATEMENT }
                )
            } else {
                Text(
                    copy.reportsCorporateOnly,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onUpgrade, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.upgradeToCorporate)
                }
            }
            FormatOption(
                title = labels.basicLedger,
                body = labels.basicLedgerBody,
                selected = format.value == ReportFormat.BASIC_LEDGER,
                onClick = { format.value = ReportFormat.BASIC_LEDGER }
            )

            HorizontalDivider()
            Text(labels.privacyTitle, style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(labels.hideNetBalance, style = MaterialTheme.typography.titleSmall)
                    Text(
                        labels.hideNetBalanceBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = hideBalance.value,
                    onCheckedChange = { hideBalance.value = it }
                )
            }

            HorizontalDivider()
            Text(labels.periodTitle, style = MaterialTheme.typography.titleMedium)
            PeriodChips(labels, period.value) { period.value = it }
            if (period.value == ExportPeriodPreset.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateChip(
                        label = labels.startDate,
                        value = customFrom.value?.let { dateFmt.format(Date(it)) } ?: labels.pickStart,
                        onClick = { pickingStart.value = true },
                        modifier = Modifier.weight(1f)
                    )
                    DateChip(
                        label = labels.endDate,
                        value = customTo.value?.let { dateFmt.format(Date(it)) } ?: labels.pickEnd,
                        onClick = { pickingEnd.value = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider()
            Text(labels.bankTitle, style = MaterialTheme.typography.titleMedium)
            BankDropdown(
                labels = labels,
                banks = banks,
                selectedId = channelId.value,
                expanded = bankMenuOpen.value,
                onExpandedChange = { bankMenuOpen.value = it },
                onSelect = {
                    channelId.value = it
                    bankMenuOpen.value = false
                }
            )

            Button(
                onClick = {
                    onExport(
                        ExportOptions(
                            format = format.value,
                            period = period.value,
                            customFrom = customFrom.value,
                            customTo = customTo.value,
                            channelId = channelId.value,
                            hideNetBalance = hideBalance.value,
                            thisTrip = false
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Text(labels.generate)
            }

            if (taxiMode) {
                TextButton(
                    onClick = {
                        onExport(
                            ExportOptions(
                                format = format.value,
                                period = period.value,
                                channelId = channelId.value,
                                hideNetBalance = hideBalance.value,
                                thisTrip = true
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(labels.thisTrip) }
            }
            if (onFinancialReport != null) {
                TextButton(onClick = onFinancialReport, modifier = Modifier.fillMaxWidth()) {
                    Text(labels.financialSummary)
                }
            }
        }
    }

    if (pickingStart.value) {
        ExportDatePicker(
            labels = labels,
            initial = customFrom.value ?: Formatters.startOfDay(),
            onDismiss = { pickingStart.value = false },
            onConfirm = { millis ->
                customFrom.value = ExportMath.localDayFromUtcPicker(millis)
                pickingStart.value = false
            }
        )
    }
    if (pickingEnd.value) {
        ExportDatePicker(
            labels = labels,
            initial = customTo.value ?: Formatters.startOfDay(),
            onDismiss = { pickingEnd.value = false },
            onConfirm = { millis ->
                customTo.value = ExportMath.localDayFromUtcPicker(millis)
                pickingEnd.value = false
            }
        )
    }
}

@Composable
private fun FormatOption(
    title: String,
    body: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    OutlinedCard(
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PeriodChips(
    labels: ExportLabels,
    selected: ExportPeriodPreset,
    onSelect: (ExportPeriodPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selected == ExportPeriodPreset.TODAY,
                onClick = { onSelect(ExportPeriodPreset.TODAY) },
                label = { Text(labels.today) }
            )
            FilterChip(
                selected = selected == ExportPeriodPreset.WEEK,
                onClick = { onSelect(ExportPeriodPreset.WEEK) },
                label = { Text(labels.thisWeek) }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selected == ExportPeriodPreset.MONTH,
                onClick = { onSelect(ExportPeriodPreset.MONTH) },
                label = { Text(labels.thisMonth) }
            )
            FilterChip(
                selected = selected == ExportPeriodPreset.CUSTOM,
                onClick = { onSelect(ExportPeriodPreset.CUSTOM) },
                label = { Text(labels.customRange) }
            )
        }
    }
}

@Composable
private fun DateChip(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BankDropdown(
    labels: ExportLabels,
    banks: List<PaymentChannel>,
    selectedId: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String?) -> Unit
) {
    val selectedLabel = selectedId
        ?.let { id -> banks.firstOrNull { it.id == id }?.ledgerLabel }
        ?: labels.allBanks
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            modifier = Modifier
                .menuAnchor(type = MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            DropdownMenuItem(
                text = { Text(labels.allBanks) },
                onClick = { onSelect(null) }
            )
            banks.forEach { bank ->
                DropdownMenuItem(
                    text = { Text(bank.ledgerLabel) },
                    onClick = { onSelect(bank.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportDatePicker(
    labels: ExportLabels,
    initial: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = state.selectedDateMillis ?: return@TextButton
                    onConfirm(picked)
                }
            ) { Text(labels.ok) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(labels.cancel) }
        }
    ) {
        DatePicker(state = state)
    }
}
