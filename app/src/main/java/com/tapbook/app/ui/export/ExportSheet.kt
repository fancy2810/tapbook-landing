package com.tapbook.app.ui.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.navigation.ReportKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    copy: UiCopy,
    taxiMode: Boolean,
    reportsEnabled: Boolean = true,
    onSelect: (ReportKind) -> Unit,
    onUpgrade: () -> Unit = {},
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(copy.exportPdf, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            if (!reportsEnabled) {
                Text(
                    copy.reportsCorporateOnly,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                TextButton(onClick = onUpgrade, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.upgradeToCorporate)
                }
            } else {
                TextButton(onClick = { onSelect(ReportKind.DAILY) }, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.daily)
                }
                TextButton(onClick = { onSelect(ReportKind.WEEKLY) }, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.weekly)
                }
                if (taxiMode) {
                    TextButton(onClick = { onSelect(ReportKind.TRIP) }, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.thisTrip)
                    }
                }
                TextButton(onClick = { onSelect(ReportKind.MONTHLY) }, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.monthly)
                }
            }
        }
    }
}
