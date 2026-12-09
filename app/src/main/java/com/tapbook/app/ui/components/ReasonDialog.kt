package com.tapbook.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.localization.UiCopy

/** Note-only editor. Full transaction delete is a separate long-press confirmation. */
@Composable
fun ReasonDialog(
    copy: UiCopy,
    tx: TransactionEntity,
    summary: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val value = remember(tx.id) {
        mutableStateOf(
            com.tapbook.app.sms.NoteText.userNote(tx.reason).orEmpty()
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.editReason) },
        text = {
            OutlinedTextField(
                value = value.value,
                onValueChange = { value.value = it },
                placeholder = { Text(copy.tapToAddReason) },
                supportingText = { Text(summary) },
                singleLine = false
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.value) }) { Text(copy.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.cancel) }
        }
    )
}
