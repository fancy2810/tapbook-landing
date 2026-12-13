package com.tapbook.app.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import com.tapbook.app.ui.calendar.MonthDayGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.sms.PaymentChannel
import com.tapbook.app.util.Formatters
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun AccountSummaryScreen(
    copy: UiCopy,
    currency: String,
    rows: List<TransactionEntity>,
    modifier: Modifier = Modifier
) {
    val groups = rows.groupBy { it.channelId }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(copy.accountSummary, style = MaterialTheme.typography.headlineSmall) }
        if (groups.isEmpty()) {
            item { Text(copy.emptyLedger) }
        } else {
            groups.forEach { (channel, txs) ->
                val inn = txs.filter { it.isRevenue }.sumOf { it.amount }
                val out = txs.filter { it.isExpense }.sumOf { it.amount }
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(PaymentChannel.fromId(channel).displayName, fontWeight = FontWeight.SemiBold)
                        Text("${copy.totalCashIn}: ${Formatters.money(inn, currency)}")
                        Text("${copy.totalCashOut}: ${Formatters.money(out, currency)}")
                        Text("${copy.balance}: ${Formatters.money(inn - out, currency)}")
                    }
                }
            }
        }
    }
}

@Composable
fun NamesScreen(copy: UiCopy, rows: List<TransactionEntity>, modifier: Modifier = Modifier) {
    val names = rows.map { it.counterpartyName }.filter { it.isNotBlank() }.distinct().sorted()
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(copy.transactionNames, style = MaterialTheme.typography.headlineSmall) }
        if (names.isEmpty()) item { Text(copy.emptyLedger) }
        items(names) { Text(it) }
    }
}

@Composable
fun CalendarToolScreen(
    copy: UiCopy,
    onPickDay: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(copy.calendar, style = MaterialTheme.typography.headlineSmall)
        MonthDayGrid(onPickDay = onPickDay)
    }
}

@Composable
fun CalculatorScreen(copy: UiCopy, modifier: Modifier = Modifier) {
    var display by remember { mutableStateOf("0") }
    var acc by remember { mutableStateOf<BigDecimal?>(null) }
    var op by remember { mutableStateOf<Char?>(null) }
    var fresh by remember { mutableStateOf(true) }
    fun num(d: String) {
        display = if (fresh || display == "0") d else display + d
        fresh = false
    }
    fun apply(next: Char?) {
        val value = display.toBigDecimalOrNull() ?: return
        acc = when (op) {
            '+' -> (acc ?: BigDecimal.ZERO) + value
            '-' -> (acc ?: BigDecimal.ZERO) - value
            '*' -> (acc ?: BigDecimal.ONE) * value
            '/' -> if (value.compareTo(BigDecimal.ZERO) == 0) acc else (acc ?: BigDecimal.ZERO).divide(value, 8, RoundingMode.HALF_UP)
            else -> value
        }
        display = (acc ?: value).stripTrailingZeros().toPlainString()
        op = next
        fresh = true
    }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(copy.cashCalculator, style = MaterialTheme.typography.headlineSmall)
        Text(display, fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
        listOf(
            listOf("7", "8", "9", "/"),
            listOf("4", "5", "6", "*"),
            listOf("1", "2", "3", "-"),
            listOf("0", ".", "=", "+")
        ).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    OutlinedButton(
                        onClick = {
                            when (key) {
                                in "0".."9", "." -> num(key)
                                "=" -> apply(null)
                                else -> apply(key.first())
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(key) }
                }
            }
        }
        OutlinedButton(onClick = { display = "0"; acc = null; op = null; fresh = true }, modifier = Modifier.fillMaxWidth()) {
            Text("C")
        }
    }
}

@Composable
fun TransferScreen(
    copy: UiCopy,
    settings: AppSettingsEntity,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(copy.transfer, style = MaterialTheme.typography.headlineSmall)
        Text(copy.ownerRoleBody)
        Text(settings.joinCode ?: "—", style = MaterialTheme.typography.headlineSmall)
        OutlinedButton(
            onClick = {
                val code = settings.joinCode ?: return@OutlinedButton
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(code))
                onCopied()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(copy.copyCode) }
    }
}

@Composable
fun HowToScreen(copy: UiCopy, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(copy.howToUse, style = MaterialTheme.typography.headlineSmall)
        Text(copy.howToBody)
    }
}

@Composable
fun BusinessProfileDialog(
    copy: UiCopy,
    name: String,
    address: String,
    onName: (String) -> Unit,
    onAddress: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.yourNameAddress) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = onName, label = { Text(copy.nameHint) }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = onAddress, label = { Text(copy.addressHint) })
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onSave) { Text(copy.save) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(copy.cancel) } }
    )
}
