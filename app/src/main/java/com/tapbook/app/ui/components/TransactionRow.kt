package com.tapbook.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.sms.PaymentChannel
import com.tapbook.app.ui.theme.CashInGreen
import com.tapbook.app.ui.theme.CashOutRed
import com.tapbook.app.ui.theme.HeaderBlue
import com.tapbook.app.ui.theme.TransferBlue
import com.tapbook.app.util.Formatters

private val ColNum = 40.dp
private val ColName = 88.dp
private val ColBank = 84.dp
private val ColNote = 100.dp
private val ColWhen = 100.dp
private val ColAmt = 84.dp

@Composable
fun TransactionTable(
    rows: List<TransactionEntity>,
    copy: UiCopy,
    canEditReason: Boolean,
    onReasonClick: (TransactionEntity) -> Unit,
    canDelete: Boolean = false,
    onDeleteRequest: (TransactionEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.horizontalScroll(scroll)) {
            HeaderRow(copy)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            rows.forEachIndexed { index, tx ->
                TransactionRow(
                    index = index + 1,
                    tx = tx,
                    copy = copy,
                    canEditReason = canEditReason,
                    onReasonClick = { onReasonClick(tx) },
                    canDelete = canDelete,
                    onDeleteRequest = { onDeleteRequest(tx) }
                )
                if (index != rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(copy: UiCopy) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeadCell(copy.colNumber, ColNum)
        HeadCell(copy.colName, ColName)
        HeadCell(copy.colBank, ColBank)
        HeadCell(copy.colNote, ColNote)
        HeadCell(copy.colDateTime, ColWhen)
        HeadCell(copy.colAmount, ColAmt)
    }
}

@Composable
private fun HeadCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        modifier = Modifier.width(width),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        maxLines = 2,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRow(
    tx: TransactionEntity,
    copy: UiCopy,
    onReasonClick: () -> Unit,
    canEditReason: Boolean = true,
    canDelete: Boolean = false,
    onDeleteRequest: () -> Unit = {},
    modifier: Modifier = Modifier,
    index: Int = 1
) {
    val name = tx.counterpartyName.ifBlank { copy.unspecified }
    val bank = PaymentChannel.fromId(tx.channelId).ledgerLabel
    val customNote = com.tapbook.app.sms.NoteText.userNote(tx.reason)
    val amountColor = when {
        tx.isTransfer -> TransferBlue
        tx.isCashIn -> CashInGreen
        else -> CashOutRed
    }
    val signed = when {
        tx.isTransfer -> "⇆ ${Formatters.money(tx.amount, tx.currency)}"
        tx.isCashIn -> Formatters.money(tx.amount, tx.currency)
        else -> "-${Formatters.money(tx.amount, tx.currency)}"
    }
    Row(
        modifier = modifier
            .then(
                if (canDelete) {
                    Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = onDeleteRequest
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = index.toString(),
            modifier = Modifier.width(ColNum),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1
        )
        Text(
            text = name,
            modifier = Modifier.width(ColName),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (tx.isTransfer) TransferBlue else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = bank,
            modifier = Modifier.width(ColBank),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = HeaderBlue,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = when {
                tx.isTransfer && customNote.isNullOrBlank() -> tx.counterpartyName
                !customNote.isNullOrBlank() -> customNote
                canEditReason -> copy.tapToAddReason
                else -> copy.unspecified
            },
            modifier = Modifier
                .width(ColNote)
                .then(if (canEditReason) Modifier.clickable(onClick = onReasonClick) else Modifier),
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                tx.isTransfer -> TransferBlue
                canEditReason -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = Formatters.dateTime(tx.timestamp),
            modifier = Modifier.width(ColWhen),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2
        )
        Text(
            text = signed,
            modifier = Modifier.width(ColAmt),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = amountColor,
            maxLines = 2
        )
    }
}

fun transactionLockSummary(tx: TransactionEntity, copy: UiCopy): String {
    val channel = PaymentChannel.fromId(tx.channelId).ledgerLabel
    return "${Formatters.money(tx.amount, tx.currency)} · $channel · ${Formatters.dateTime(tx.timestamp)}"
}
