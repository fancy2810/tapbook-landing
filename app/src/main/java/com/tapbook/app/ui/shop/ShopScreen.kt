package com.tapbook.app.ui.shop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.components.ReasonDialog
import com.tapbook.app.ui.components.SummaryCard
import com.tapbook.app.ui.components.TransactionTable
import com.tapbook.app.ui.components.transactionLockSummary
import com.tapbook.app.util.Formatters

@Composable
fun ShopScreen(
    copy: UiCopy,
    today: List<TransactionEntity>,
    todayTotal: Double,
    currency: String,
    onSaveReason: (Long, String) -> Unit,
    onDeleteTransaction: (Long) -> Unit = {},
    viewOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val editing = remember { mutableStateOf<TransactionEntity?>(null) }
    val pendingDelete = remember { mutableStateOf<TransactionEntity?>(null) }
    val cashIn = today.filter { it.isCashIn }.sumOf { it.amount }
    val cashOut = today.filter { !it.isCashIn }.sumOf { it.amount }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SummaryCard(
                title = copy.todayIncome,
                amount = Formatters.money(cashIn - cashOut, currency),
                subtitle = "${copy.cashIn} ${Formatters.money(cashIn, currency)}  ·  ${copy.cashOut} ${Formatters.money(cashOut, currency)}"
            )
        }
        if (today.isEmpty()) {
            item {
                Text(
                    text = copy.emptyShop,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else {
            item {
                TransactionTable(
                    rows = today,
                    copy = copy,
                    canEditReason = true,
                    onReasonClick = { editing.value = it },
                    canDelete = !viewOnly,
                    onDeleteRequest = { pendingDelete.value = it }
                )
            }
        }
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
            text = { Text("${copy.deleteTransactionBody}\n\n${transactionLockSummary(tx, copy)}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        pendingDelete.value = null
                    }
                ) { Text(copy.delete, color = Color(0xFFC62828)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete.value = null }) { Text(copy.cancel) }
            }
        )
    }
}
