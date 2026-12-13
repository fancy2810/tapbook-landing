package com.tapbook.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tapbook.app.data.local.entity.AccountType

/** Bilingual labels for the Personal / Corporate account choice. */
data class AccountTypeLabels(
    val title: String,
    val personal: String,
    val personalBody: String,
    val corporate: String,
    val corporateBody: String,
    val required: String,
    val settingsTitle: String,
    val personalNoCode: String,
    val switchToCorporate: String,
    val switchConfirmTitle: String,
    val switchConfirmBody: String,
    val switched: String,
    val cancel: String
) {
    fun name(type: AccountType): String = if (type == AccountType.PERSONAL) personal else corporate

    companion object {
        fun forLanguage(code: String): AccountTypeLabels = if (code == "am") AMHARIC else ENGLISH

        private val ENGLISH = AccountTypeLabels(
            title = "Account type",
            personal = "Personal",
            personalBody = "Just for you. No join code is created and nothing is shared — your book stays on this phone.",
            corporate = "Corporate",
            corporateBody = "For a business with staff/sales. You get a join code to share; staff see live payments only — never your bank balance.",
            required = "Choose Personal or Corporate to continue.",
            settingsTitle = "Account type",
            personalNoCode = "Personal account — no join code. Your records are never shared with other devices.",
            switchToCorporate = "Switch to Corporate",
            switchConfirmTitle = "Switch to Corporate?",
            switchConfirmBody = "A join code will be created so staff/sales can see your live payments. Bank balances stay private.",
            switched = "Corporate account active — share your join code with staff.",
            cancel = "Cancel"
        )

        private val AMHARIC = AccountTypeLabels(
            title = "የመለያ አይነት",
            personal = "የግል",
            personalBody = "ለእርስዎ ብቻ። የመቀላቀያ ኮድ አይፈጠርም፤ ምንም አይጋራም — መዝገብዎ በዚህ ስልክ ይቆያል።",
            corporate = "ድርጅት",
            corporateBody = "ሰራተኞች/ሻጮች ላሉት ንግድ። የሚጋራ የመቀላቀያ ኮድ ያገኛሉ፤ ሰራተኞች የቀጥታ ክፍያዎችን ብቻ ያያሉ — የባንክ ቀሪ ሂሳብዎን አያዩም።",
            required = "ለመቀጠል የግል ወይም ድርጅት ይምረጡ።",
            settingsTitle = "የመለያ አይነት",
            personalNoCode = "የግል መለያ — የመቀላቀያ ኮድ የለም። መዝገብዎ ለሌሎች ስልኮች አይጋራም።",
            switchToCorporate = "ወደ ድርጅት ቀይር",
            switchConfirmTitle = "ወደ ድርጅት ይቀየር?",
            switchConfirmBody = "ሰራተኞች/ሻጮች የቀጥታ ክፍያዎችዎን እንዲያዩ የመቀላቀያ ኮድ ይፈጠራል። የባንክ ቀሪ ሂሳብ ግላዊ ሆኖ ይቆያል።",
            switched = "የድርጅት መለያ ነቅቷል — የመቀላቀያ ኮድዎን ለሰራተኞች ያጋሩ።",
            cancel = "ይቅር"
        )
    }
}

@Composable
fun AccountTypePicker(
    labels: AccountTypeLabels,
    selected: AccountType?,
    onSelect: (AccountType) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(labels.title, style = MaterialTheme.typography.titleMedium)
        AccountTypeOption(
            title = labels.personal,
            body = labels.personalBody,
            selected = selected == AccountType.PERSONAL,
            onClick = { onSelect(AccountType.PERSONAL) }
        )
        AccountTypeOption(
            title = labels.corporate,
            body = labels.corporateBody,
            selected = selected == AccountType.CORPORATE,
            onClick = { onSelect(AccountType.CORPORATE) }
        )
        if (selected == null) {
            Text(
                labels.required,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun AccountTypeOption(
    title: String,
    body: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    OutlinedCard(
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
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
