package com.tapbook.app.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.tapbook.app.data.local.entity.NotebookEntryEntity
import com.tapbook.app.data.local.entity.NotebookEntryKind
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.util.Formatters

@Composable
fun NotebookScreen(
    copy: UiCopy,
    currency: String,
    entries: List<NotebookEntryEntity>,
    viewOnly: Boolean,
    onAdd: (NotebookEntryKind, String, String, Double, Double, String) -> Unit,
    onDelete: (Long) -> Unit,
    onCopyReport: () -> Unit,
    onShareReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kind = remember { mutableStateOf(NotebookEntryKind.CASH) }
    val party = remember { mutableStateOf("") }
    val product = remember { mutableStateOf("") }
    val quantity = remember { mutableStateOf("") }
    val amount = remember { mutableStateOf("") }
    val note = remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(copy.notebook, style = MaterialTheme.typography.headlineSmall)
            Text(
                copy.notebookBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCopyReport, modifier = Modifier.weight(1f)) {
                    Text(copy.notebookCopy)
                }
                Button(onClick = onShareReport, modifier = Modifier.weight(1f)) {
                    Text(copy.notebookShare)
                }
            }
        }
        if (!viewOnly) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(copy.notebookAdd, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = kind.value == NotebookEntryKind.CREDIT,
                                onClick = { kind.value = NotebookEntryKind.CREDIT },
                                label = { Text(copy.notebookCredit) }
                            )
                            FilterChip(
                                selected = kind.value == NotebookEntryKind.DEBT,
                                onClick = { kind.value = NotebookEntryKind.DEBT },
                                label = { Text(copy.notebookDebt) }
                            )
                            FilterChip(
                                selected = kind.value == NotebookEntryKind.CASH,
                                onClick = { kind.value = NotebookEntryKind.CASH },
                                label = { Text(copy.notebookCash) }
                            )
                        }
                        OutlinedTextField(
                            value = party.value,
                            onValueChange = { party.value = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(copy.notebookParty) },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = product.value,
                            onValueChange = { product.value = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(copy.notebookProduct) },
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = quantity.value,
                                onValueChange = { quantity.value = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                modifier = Modifier.weight(1f),
                                label = { Text(copy.notebookQuantity) },
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = amount.value,
                                onValueChange = { amount.value = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                modifier = Modifier.weight(1f),
                                label = { Text(copy.notebookAmount) },
                                singleLine = true
                            )
                        }
                        OutlinedTextField(
                            value = note.value,
                            onValueChange = { note.value = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(copy.notebookNote) }
                        )
                        Button(
                            onClick = {
                                val qty = quantity.value.toDoubleOrNull() ?: 0.0
                                val amt = amount.value.toDoubleOrNull() ?: 0.0
                                if (party.value.isBlank() && product.value.isBlank() &&
                                    note.value.isBlank() && qty <= 0.0 && amt <= 0.0
                                ) {
                                    return@Button
                                }
                                onAdd(kind.value, party.value, product.value, qty, amt, note.value)
                                party.value = ""
                                product.value = ""
                                quantity.value = ""
                                amount.value = ""
                                note.value = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(copy.notebookAdd)
                        }
                    }
                }
            }
        }
        item {
            Text(copy.notebook, style = MaterialTheme.typography.titleMedium)
        }
        if (entries.isEmpty()) {
            item {
                Text(
                    copy.notebookEmpty,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(
                count = entries.size,
                key = { entries[it].id }
            ) { index ->
                val row = entries[index]
                NotebookEntryCard(
                    copy = copy,
                    currency = currency,
                    index = index + 1,
                    row = row,
                    viewOnly = viewOnly,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun NotebookEntryCard(
    copy: UiCopy,
    currency: String,
    index: Int,
    row: NotebookEntryEntity,
    viewOnly: Boolean,
    onDelete: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "$index. ${kindLabel(copy, row.entryKind)}",
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    Formatters.money(row.amount, row.currency.ifBlank { currency }),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (row.partyName.isNotBlank()) {
                Text("${copy.notebookParty}: ${row.partyName}")
            }
            if (row.productType.isNotBlank()) {
                Text("${copy.notebookProduct}: ${row.productType}")
            }
            if (row.quantity > 0.0) {
                val qty = if (row.quantity % 1.0 == 0.0) {
                    row.quantity.toLong().toString()
                } else {
                    String.format("%.2f", row.quantity)
                }
                Text("${copy.notebookQuantity}: $qty")
            }
            if (row.note.isNotBlank()) {
                Text("${copy.notebookNote}: ${row.note}")
            }
            Text(
                Formatters.dateTime(row.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!viewOnly) {
                TextButton(onClick = { onDelete(row.id) }) {
                    Text(copy.delete, color = Color(0xFFC62828))
                }
            }
        }
    }
}

private fun kindLabel(copy: UiCopy, kind: NotebookEntryKind): String = when (kind) {
    NotebookEntryKind.CREDIT -> copy.notebookCredit
    NotebookEntryKind.DEBT -> copy.notebookDebt
    NotebookEntryKind.CASH -> copy.notebookCash
}
