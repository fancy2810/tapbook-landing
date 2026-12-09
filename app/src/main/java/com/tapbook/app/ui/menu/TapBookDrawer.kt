package com.tapbook.app.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.ui.navigation.Screen
import com.tapbook.app.ui.theme.HeaderBlue

@Composable
fun TapBookDrawer(
    copy: UiCopy,
    current: Screen,
    trialLabel: String,
    onSelect: (Screen, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(HeaderBlue)
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            Text(copy.appName, color = Color.White, fontWeight = FontWeight.Bold)
            if (trialLabel.isNotBlank()) {
                Text(trialLabel, color = Color.White.copy(alpha = 0.9f))
            }
        }
        DrawerLink(copy.summary, current == Screen.HOME, Screen.HOME, onSelect)
        DrawerLink(copy.accountSummary, current == Screen.ACCOUNT_SUMMARY, Screen.ACCOUNT_SUMMARY, onSelect)
        DrawerLink(copy.allTransactions, false, Screen.HOME, onSelect, extra = "all")
        DrawerLink(copy.accounts, current == Screen.ACCOUNTS, Screen.ACCOUNTS, onSelect)
        DrawerLink(copy.transfer, current == Screen.TRANSFER, Screen.TRANSFER, onSelect)
        DrawerLink(copy.report, false, Screen.HOME, onSelect, extra = "report")
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        DrawerLink(copy.transactionNames, current == Screen.NAMES, Screen.NAMES, onSelect)
        DrawerLink(copy.notebook, current == Screen.NOTEBOOK, Screen.NOTEBOOK, onSelect)
        DrawerLink(copy.calendar, current == Screen.CALENDAR, Screen.CALENDAR, onSelect)
        DrawerLink(copy.cashCalculator, current == Screen.CALCULATOR, Screen.CALCULATOR, onSelect)
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        DrawerLink(copy.planAndTrial, current == Screen.PLANS, Screen.PLANS, onSelect)
        DrawerLink(copy.settings, current == Screen.SETTINGS, Screen.SETTINGS, onSelect)
        DrawerLink(copy.role, current == Screen.ACCOUNTS, Screen.ACCOUNTS, onSelect)
        Spacer(Modifier.height(8.dp))
        DrawerLink(copy.howToUse, current == Screen.HOW_TO, Screen.HOW_TO, onSelect)
    }
}

@Composable
private fun DrawerLink(
    label: String,
    selected: Boolean,
    screen: Screen,
    onSelect: (Screen, String?) -> Unit,
    extra: String? = null
) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected && extra == null,
        onClick = { onSelect(screen, extra) }
    )
}

data class DrawerAction(val screen: Screen, val extra: String? = null)
