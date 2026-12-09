package com.tapbook.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapbook.app.billing.PlanAccess
import com.tapbook.app.data.local.entity.AppMode
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.data.local.entity.TripEntity
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.calendar.MonthDayGrid
import com.tapbook.app.ui.components.PeriodPills
import com.tapbook.app.ui.components.ReasonDialog
import com.tapbook.app.ui.components.TransactionTable
import com.tapbook.app.ui.components.transactionLockSummary
import com.tapbook.app.ui.navigation.PeriodFilter
import com.tapbook.app.ui.theme.ChipInk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeLedgerScreen(
    copy: UiCopy,
    settings: AppSettingsEntity,
    mode: AppMode,
    period: PeriodFilter,
    periodLabel: String,
    previousBalance: Double,
    currency: String,
    showIn: Boolean,
    showOut: Boolean,
    rows: List<TransactionEntity>,
    trip: TripEntity?,
    viewOnly: Boolean,
    onMode: (AppMode) -> Unit,
    onPeriod: (PeriodFilter) -> Unit,
    onShift: (Int) -> Unit,
    onToggleIn: () -> Unit,
    onToggleOut: () -> Unit,
    onStartTrip: () -> Unit,
    onEndTrip: () -> Unit,
    onSaveReason: (Long, String) -> Unit,
    onDeleteTransaction: (Long) -> Unit = {},
    planUnlocked: Boolean = true,
    recordBlock: com.tapbook.app.billing.PlanAccess.RecordBlock? = null,
    onPayFirst: () -> Unit = {},
    onUpgradePlan: () -> Unit = {},
    dateQuery: String = "",
    onDateQuery: (String) -> Unit = {},
    onPickDay: (Long) -> Unit = {},
    canShiftForward: Boolean = true,
    showKeywordSearch: Boolean = false,
    onCloseSearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val editing = remember { mutableStateOf<TransactionEntity?>(null) }
    val pendingDelete = remember { mutableStateOf<TransactionEntity?>(null) }
    val bookOpen = remember { mutableStateOf(false) }
    val showDatePicker = remember { mutableStateOf(false) }
    val bookLabel = when (mode) {
        AppMode.TAXI -> "${copy.appName} · ${copy.taxi}"
        AppMode.SHOP -> "${copy.appName} · ${copy.shop}"
        AppMode.SALARY -> "${copy.appName} · ${copy.salary}"
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ExposedDropdownMenuBox(expanded = bookOpen.value, onExpandedChange = { bookOpen.value = it }) {
                OutlinedTextField(
                    value = bookLabel,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .menuAnchor(type = MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(bookOpen.value) }
                )
                ExposedDropdownMenu(expanded = bookOpen.value, onDismissRequest = { bookOpen.value = false }) {
                    DropdownMenuItem(
                        text = { Text("${copy.appName} · ${copy.shop}") },
                        onClick = { onMode(AppMode.SHOP); bookOpen.value = false }
                    )
                    DropdownMenuItem(
                        text = { Text("${copy.appName} · ${copy.taxi}") },
                        onClick = { onMode(AppMode.TAXI); bookOpen.value = false }
                    )
                    DropdownMenuItem(
                        text = { Text("${copy.appName} · ${copy.salary}") },
                        onClick = { onMode(AppMode.SALARY); bookOpen.value = false }
                    )
                }
            }
        }
        if (!planUnlocked && !viewOnly) {
            item {
                Button(onClick = onPayFirst, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.pleasePayFirst)
                }
                val trialDays = PlanAccess.trialDaysRemaining(settings.trialStartedAt)
                Text(
                    if (trialDays > 0) copy.trialDaysLeft.replace("{n}", trialDays.toString()) else copy.pleasePayFirstBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (!viewOnly && PlanAccess.isTrialActive(settings.trialStartedAt) && !PlanAccess.isPaidPlanActive(settings)) {
            item {
                val days = PlanAccess.trialDaysRemaining(settings.trialStartedAt)
                Text(
                    copy.trialDaysLeft.replace("{n}", days.toString()),
                    style = MaterialTheme.typography.labelLarge,
                    color = HeaderHint
                )
            }
        }
        if (!viewOnly && planUnlocked &&
            (recordBlock == PlanAccess.RecordBlock.DAILY_LIMIT ||
                recordBlock == PlanAccess.RecordBlock.MONTHLY_LIMIT)
        ) {
            item {
                Text(
                    copy.planLimitTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    if (recordBlock == PlanAccess.RecordBlock.DAILY_LIMIT) {
                        copy.dailyLimitReached
                    } else {
                        copy.monthlyLimitReached
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onUpgradePlan, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.upgradeToCorporate)
                }
            }
        }
        // During a live trip the table is trip-scoped; period pills apply again after End trip.
        if (trip == null || mode != AppMode.TAXI) {
            item { PeriodPills(copy = copy, period = period, onPeriod = onPeriod) }
        } else {
            item {
                Text(
                    copy.tripActive,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ChipInk
                )
            }
        }
        if (showKeywordSearch) {
            item {
                OutlinedTextField(
                    value = dateQuery,
                    onValueChange = onDateQuery,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(copy.keywordSearchHint) },
                    trailingIcon = {
                        IconButton(onClick = onCloseSearch) {
                            Icon(Icons.Filled.Close, contentDescription = copy.closeSearch)
                        }
                    }
                )
            }
        }
        if (period != PeriodFilter.ALL) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { onShift(-1) }) {
                        Text("<", style = MaterialTheme.typography.titleLarge, color = ChipInk)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(periodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ChipInk)
                        IconButton(onClick = { showDatePicker.value = true }) {
                            Icon(Icons.Filled.DateRange, contentDescription = copy.calendar, tint = ChipInk)
                        }
                    }
                    IconButton(onClick = { onShift(1) }, enabled = canShiftForward) {
                        Text(">", style = MaterialTheme.typography.titleLarge, color = if (canShiftForward) ChipInk else Color.LightGray)
                    }
                }
            }
        }
        if (mode == AppMode.TAXI && !viewOnly) {
            item {
                OutlinedButton(
                    onClick = { if (trip == null) onStartTrip() else onEndTrip() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (trip == null) copy.startTrip else copy.endTrip)
                }
            }
        }
        if (rows.isEmpty()) {
            item {
                Text(
                    when (mode) {
                        AppMode.SHOP -> copy.emptyShop
                        AppMode.TAXI -> copy.emptyTaxi
                        AppMode.SALARY -> copy.emptySalary
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            item {
                TransactionTable(
                    rows = rows,
                    copy = copy,
                    canEditReason = true,
                    onReasonClick = { editing.value = it },
                    canDelete = !viewOnly,
                    onDeleteRequest = { pendingDelete.value = it }
                )
            }
        }
    }
    if (showDatePicker.value) {
        AlertDialog(
            onDismissRequest = { showDatePicker.value = false },
            title = { Text(copy.calendar) },
            text = {
                MonthDayGrid(
                    onPickDay = {
                        onPickDay(it)
                        showDatePicker.value = false
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showDatePicker.value = false }) { Text(copy.done) }
            }
        )
    }
    editing.value?.let { tx ->
        ReasonDialog(
            copy = copy,
            tx = tx,
            summary = transactionLockSummary(tx, copy),
            onSave = {
                onSaveReason(tx.id, it)
                editing.value = null
            },
            onDismiss = { editing.value = null }
        )
    }
    pendingDelete.value?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete.value = null },
            title = { Text(copy.deleteTransactionTitle) },
            text = {
                Text("${copy.deleteTransactionBody}\n\n${transactionLockSummary(tx, copy)}")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        pendingDelete.value = null
                    }
                ) {
                    Text(copy.delete, color = Color(0xFFC62828))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete.value = null }) { Text(copy.cancel) }
            }
        )
    }
}

private val HeaderHint = Color(0xFF1565C0)
