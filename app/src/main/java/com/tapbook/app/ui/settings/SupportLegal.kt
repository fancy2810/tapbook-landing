package com.tapbook.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tapbook.app.R

object SupportContacts {
    const val TELEGRAM_HANDLE = "@sisaytaye"
    const val TELEGRAM_URL = "https://t.me/sisaytaye"
    const val SUPPORT_EMAIL = "tayesisay8@gmail.com"
    const val DELETION_SUBJECT = "TapBook account & data deletion request"
    const val WEBSITE_URL = "https://tapbook.et"
    const val DEFAULT_PHONE = "0921261754"
    const val DEVELOPER = "Sisay Taye"
}

/** Personal support number lives in app preferences; it is not part of the ledger database. */
object SupportContactStore {
    private const val PREFS = "tapbook_support"
    private const val KEY_PHONE = "personal_contact"

    fun phone(context: Context): String =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PHONE, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: SupportContacts.DEFAULT_PHONE

    fun savePhone(context: Context, value: String) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PHONE, value.trim())
            .apply()
    }
}

private class SupportLabels(am: Boolean) {
    val helpTitle = if (am) "እገዛ እና ድጋፍ" else "Help & Support"
    val telegram = if (am) "በቴሌግራም ያግኙን" else "Telegram support"
    val email = if (am) "በኢሜይል ያግኙን" else "Email support"
    val website = if (am) "ድረ-ገጽ" else "Website"
    val phone = if (am) "የድጋፍ ስልክ" else "Support phone"
    val phoneHint = if (am) "ለመደወል ይንኩ · ለማስተካከል እርሳሱን ይንኩ" else "Tap to call · tap the pencil to edit"
    val editPhoneTitle = if (am) "የድጋፍ ስልክ ቁጥር" else "Support phone number"
    val editPhoneLabel = if (am) "ስልክ ቁጥር" else "Phone number"
    val save = if (am) "አስቀምጥ" else "Save"
    val cancel = if (am) "ሰርዝ" else "Cancel"
    val reset = if (am) "ወደ መጀመሪያው መልስ" else "Reset"
    val emailCopied = if (am) "ኢሜይሉ ተቀድቷል" else "Email address copied"
    val legalTitle = if (am) "ሕጋዊ መረጃ" else "Legal"
    val privacy = if (am) "የግላዊነት ፖሊሲ (Privacy Policy)" else "Privacy Policy"
    val terms = if (am) "የአገልግሎት ውል (Terms of Service)" else "Terms of Service"
    val legalSubtitle = if (am) "ሙሉውን ለማንበብ ይንኩ" else "Tap to read in full"
    val deletion = if (am) "የመለያ እና የመረጃ መሰረዝ" else "Account & Data Deletion"
    val deletionSubtitle = if (am) "መለያና መረጃ እንዴት እንደሚሰረዝ" else "How to delete your account and data"
    val requestDeletion = if (am) "መረጃ እንዲሰረዝ ይጠይቁ" else "Request account & data deletion"
    val attribution = if (am) {
        "TapBook በግል ገንቢ ${SupportContacts.DEVELOPER} የተሰራ እና የሚተዳደር ነው። " +
            "ድርጅት፣ ኩባንያ፣ ፈቃድ ያለው ባንክ ወይም የሂሳብ ድርጅት አይደለም።"
    } else {
        "TapBook is developed and operated individually by ${SupportContacts.DEVELOPER}. " +
            "It is not an organization, company, licensed bank, or accounting firm."
    }
    val close = if (am) "ዝጋ" else "Close"
}

@Composable
fun SupportAndLegalSections(languageCode: String) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val labels = remember(languageCode) { SupportLabels(languageCode == "am") }
    val phone = remember { mutableStateOf(SupportContactStore.phone(context)) }
    val editingPhone = remember { mutableStateOf(false) }
    val openDoc = remember { mutableStateOf<LegalDocument?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionCard(title = labels.helpTitle) {
            ActionRow(
                icon = painterResource(R.drawable.ic_telegram),
                iconTint = Color.Unspecified,
                title = labels.telegram,
                subtitle = SupportContacts.TELEGRAM_HANDLE,
                onClick = { openUrl(context, SupportContacts.TELEGRAM_URL) }
            )
            RowDivider()
            ActionRow(
                icon = rememberVectorPainter(Icons.Filled.Email),
                title = labels.email,
                subtitle = SupportContacts.SUPPORT_EMAIL,
                onClick = {
                    val sent = sendEmail(context, SupportContacts.SUPPORT_EMAIL)
                    if (!sent) {
                        clipboard.setText(AnnotatedString(SupportContacts.SUPPORT_EMAIL))
                        Toast.makeText(context, labels.emailCopied, Toast.LENGTH_SHORT).show()
                    }
                }
            )
            RowDivider()
            ActionRow(
                icon = rememberVectorPainter(Icons.Filled.Home),
                title = labels.website,
                subtitle = SupportContacts.WEBSITE_URL.removePrefix("https://"),
                onClick = { openUrl(context, SupportContacts.WEBSITE_URL) }
            )
            RowDivider()
            ActionRow(
                icon = rememberVectorPainter(Icons.Filled.Phone),
                title = "${labels.phone}: ${phone.value}",
                subtitle = labels.phoneHint,
                onClick = { dial(context, phone.value) },
                trailing = {
                    IconButton(onClick = { editingPhone.value = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = labels.editPhoneTitle)
                    }
                }
            )
            RowDivider()
            ActionRow(
                icon = rememberVectorPainter(Icons.Filled.Delete),
                title = labels.requestDeletion,
                subtitle = SupportContacts.SUPPORT_EMAIL,
                onClick = {
                    val sent = sendEmail(
                        context,
                        SupportContacts.SUPPORT_EMAIL,
                        subject = SupportContacts.DELETION_SUBJECT,
                        body = LegalText.DELETION_EMAIL_BODY
                    )
                    if (!sent) {
                        clipboard.setText(AnnotatedString(SupportContacts.SUPPORT_EMAIL))
                        Toast.makeText(context, labels.emailCopied, Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        SectionCard(title = labels.legalTitle) {
            ActionRow(
                icon = rememberVectorPainter(Icons.Filled.Lock),
                title = labels.privacy,
                subtitle = labels.legalSubtitle,
                onClick = { openDoc.value = LegalDocument.PRIVACY }
            )
            RowDivider()
            ActionRow(
                icon = rememberVectorPainter(Icons.Filled.Info),
                title = labels.terms,
                subtitle = labels.legalSubtitle,
                onClick = { openDoc.value = LegalDocument.TERMS }
            )
            RowDivider()
            ActionRow(
                icon = rememberVectorPainter(Icons.Filled.Delete),
                title = labels.deletion,
                subtitle = labels.deletionSubtitle,
                onClick = { openDoc.value = LegalDocument.DELETION }
            )
            Text(
                labels.attribution,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
            )
        }
    }

    if (editingPhone.value) {
        val draft = remember { mutableStateOf(phone.value) }
        AlertDialog(
            onDismissRequest = { editingPhone.value = false },
            title = { Text(labels.editPhoneTitle) },
            text = {
                OutlinedTextField(
                    value = draft.value,
                    onValueChange = { input ->
                        draft.value = input.filter { it.isDigit() || it == '+' || it == ' ' }.take(20)
                    },
                    label = { Text(labels.editPhoneLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        SupportContactStore.savePhone(context, draft.value)
                        phone.value = SupportContactStore.phone(context)
                        editingPhone.value = false
                    }
                ) { Text(labels.save) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { draft.value = SupportContacts.DEFAULT_PHONE }) {
                        Text(labels.reset)
                    }
                    TextButton(onClick = { editingPhone.value = false }) { Text(labels.cancel) }
                }
            }
        )
    }

    openDoc.value?.let { doc ->
        LegalDocumentDialog(
            document = doc,
            closeLabel = labels.close,
            onDismiss = { openDoc.value = null }
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column { content() }
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    )
}

@Composable
private fun ActionRow(
    icon: Painter,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegalDocumentDialog(
    document: LegalDocument,
    closeLabel: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        document.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = closeLabel)
                    }
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        LegalText.LAST_UPDATED,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(document.intro, style = MaterialTheme.typography.bodyMedium)
                    document.sections.forEach { (heading, body) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                heading,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(body, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, url, Toast.LENGTH_LONG).show()
    }
}

private fun sendEmail(
    context: Context,
    address: String,
    subject: String = "TapBook support",
    body: String? = null
): Boolean {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address"))
        .putExtra(Intent.EXTRA_SUBJECT, subject)
        .apply { if (body != null) putExtra(Intent.EXTRA_TEXT, body) }
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun dial(context: Context, number: String) {
    val digits = number.filter { it.isDigit() || it == '+' }
    if (digits.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

enum class LegalDocument(
    val title: String,
    val intro: String,
    val sections: List<Pair<String, String>>
) {
    PRIVACY("Privacy Policy", LegalText.PRIVACY_INTRO, LegalText.privacySections),
    TERMS("Terms of Service", LegalText.TERMS_INTRO, LegalText.termsSections),
    DELETION("Account & Data Deletion", LegalText.DELETION_INTRO, LegalText.deletionSections)
}

object LegalText {
    const val LAST_UPDATED = "Last updated: December 2026"

    private val contactBlock =
        "• Email: ${SupportContacts.SUPPORT_EMAIL}\n" +
            "• Telegram: ${SupportContacts.TELEGRAM_HANDLE}\n" +
            "• Phone: ${SupportContacts.DEFAULT_PHONE}\n" +
            "• Website: ${SupportContacts.WEBSITE_URL}\n" +
            "• Developer: ${SupportContacts.DEVELOPER}"

    const val PRIVACY_INTRO =
        "This Privacy Policy explains how TapBook handles your information. TapBook is developed " +
            "and operated individually by Sisay Taye. TapBook is not an organization, company, " +
            "licensed bank, or accounting firm."

    val privacySections = listOf(
        "1. Who is responsible" to
            "TapBook is an independent app built and maintained by one individual developer, " +
            "Sisay Taye. References to \"we\" or \"us\" in this policy mean that developer.",
        "2. Information TapBook uses" to
            "• Bookkeeping entries you create or edit yourself, such as amounts, notes, items sold, " +
            "trips, and notebook entries.\n" +
            "• Payment SMS messages and payment app notifications that you explicitly allow TapBook " +
            "to read, and only from the payment accounts you select in Settings.\n" +
            "• Basic app settings such as your role (Owner or Sales), mode, language, country, plan " +
            "status, and a random device identifier created by the app.",
        "3. How SMS and notification data is used" to
            "SMS and notification access (READ_SMS / RECEIVE_SMS / Notification Listener) is " +
            "optional and used only for local, offline capture of Ethiopian bank and telecom " +
            "payment alerts that you authorize — for example Telebirr, CBE, CBE Birr, BOA, and " +
            "Awash. TapBook reads those messages on your device to log amount, direction (Cash In, " +
            "Cash Out, or self-account Transfer), date, payment channel, counterparty or reference, " +
            "and account ending digits. Remaining wallet balances are never stored. Processing is " +
            "completely local and private on your phone unless you choose Corporate Join Code sync. " +
            "Messages from chat and social apps (Telegram, WhatsApp, Facebook Messenger, and " +
            "similar) are skipped; personal conversations are never recorded.",
        "4. Where your data is stored" to
            "Your ledger is stored locally on your phone by default. Cloud sync is used only when " +
            "you share a Join Code between an Owner and Sales device: payment entries for that " +
            "workspace are then stored with our cloud database provider (Supabase) so the connected " +
            "devices can see the same records. The app also sends minimal technical information " +
            "(device identifier, role, mode, plan or trial status, country, and last-seen time) to " +
            "help keep the service working.",
        "5. Receipts and plan payments" to
            "Receipt images you attach are processed on your device to read text. TapBook never " +
            "auto-debits your account and does not store card details; plan payments are made " +
            "manually by you through the payment method you choose.",
        "6. We do not sell your data" to
            "Your personal data is never sold, rented, or traded to third parties. It is not used " +
            "for advertising profiles. It is shared only with the service providers needed to run " +
            "the features you use (such as cloud sync), or when required by law.",
        "7. Account & Data Deletion" to
            "TapBook has no username or password; your \"account\" is the data stored on your " +
            "device plus, for Corporate Owners and their Sales devices, the shared cloud workspace.\n" +
            "• Request deletion: email ${SupportContacts.SUPPORT_EMAIL} (subject \"Account & data " +
            "deletion\"), message ${SupportContacts.TELEGRAM_HANDLE} on Telegram, or use the contact " +
            "options at ${SupportContacts.WEBSITE_URL}. Include your Join Code if you have one. Your " +
            "cloud workspace, its payment entries, and its Sales member records are deleted within " +
            "30 days, and you will be told when it is done.\n" +
            "• Delete on your device: delete individual entries in the app, or open Android " +
            "Settings → Apps → TapBook → Storage → Clear storage, or uninstall TapBook. This " +
            "permanently erases everything stored on that phone.\n" +
            "• A Sales device can tap Leave workspace in Settings; an Owner can remove Sales devices " +
            "in Settings.\n" +
            "Full steps are in Settings → Legal → Account & Data Deletion.",
        "8. Security" to
            "Reasonable measures are used to protect your data, including encrypted connections " +
            "for cloud sync. No method of storage or transmission is completely secure, so please " +
            "protect your phone with a screen lock.",
        "9. Your permissions" to
            "SMS and notification access are optional and can be turned off at any time in your " +
            "phone's settings. They exist solely so TapBook can capture bank/telecom payment SMS " +
            "locally for your ledger. Without them, TapBook cannot record payments automatically, " +
            "but you can still add entries manually.",
        "10. Children" to
            "TapBook is intended for adults managing business or personal finances and is not " +
            "directed at children.",
        "11. Changes to this policy" to
            "This policy may be updated as the app changes. The latest version is always available " +
            "in the app and at ${SupportContacts.WEBSITE_URL}.",
        "12. Contact" to
            "For privacy questions or deletion requests, contact Sisay Taye:\n$contactBlock"
    )

    const val TERMS_INTRO =
        "These Terms of Service apply to your use of TapBook. TapBook is developed and operated " +
            "individually by Sisay Taye. By installing or using TapBook you agree to these terms."

    val termsSections = listOf(
        "1. What TapBook is" to
            "TapBook is a bookkeeping and transaction tracking tool. It helps you record and review " +
            "income and expenses from payment messages you authorize and from entries you add " +
            "yourself.",
        "2. What TapBook is not" to
            "TapBook is not a bank, payment provider, wallet, lender, or accounting firm, and it is " +
            "not operated by an organization or company. It does not hold, move, or process your " +
            "money, and it does not provide financial, tax, accounting, or legal advice.",
        "3. You verify your own records" to
            "Automatically recorded transactions depend on the content and format of messages sent " +
            "by your bank or payment provider and may be incomplete or incorrect. You are " +
            "responsible for checking your records against your official bank or wallet statements " +
            "before relying on them for any decision, report, or filing.",
        "4. Your account and devices" to
            "You are responsible for your phone, the permissions you grant, and who you share your " +
            "Join Code with. Anyone who joins with your code as Sales can view the shared " +
            "workspace records. An Owner can remove Sales devices at any time.",
        "5. Plans, free trial, and payments" to
            "New Owners receive a one-time 30-day free trial with no charge. After the trial, " +
            "recording and advanced features require a paid plan. Ethiopia catalog (manual " +
            "payment, no auto-renewal):\n" +
            "• Personal — 30 ETB per month (multi-month packs: 3 months 80 ETB, 6 months 150 ETB, " +
            "1 year 270 ETB). Basic ledger, up to 3 banks/wallets, offline-first.\n" +
            "• Corporate — 199.99 ETB per month (3 months 540 ETB, 6 months 999 ETB, 1 year " +
            "1,800 ETB). Unlimited channels, professional reports, cloud sync, and Staff join " +
            "codes.\n" +
            "Payments are made manually by you; TapBook never auto-debits your account. Prices and " +
            "limits are shown in the app and may change with notice.",
        "6. Acceptable use" to
            "Do not use TapBook for unlawful purposes, to record data you are not authorized to " +
            "access, or to interfere with the app or its cloud service.",
        "7. Availability" to
            "TapBook is provided \"as is\" and \"as available\". Features, cloud sync, and support " +
            "may change, be interrupted, or be discontinued. Keep your own copies of important " +
            "records, for example by exporting reports.",
        "8. Limitation of liability" to
            "To the maximum extent permitted by law, Sisay Taye is not liable for any indirect, " +
            "incidental, or consequential loss, or for any loss of money, profit, or data arising " +
            "from use of TapBook, including errors in automatically recorded transactions. Where " +
            "liability cannot be excluded, it is limited to the amount you paid for TapBook in the " +
            "three months before the claim.",
        "9. Privacy" to
            "Your use of TapBook is also covered by the TapBook Privacy Policy, available in " +
            "Settings and at ${SupportContacts.WEBSITE_URL}.",
        "10. Account & Data Deletion" to
            "You may stop using TapBook and delete your data at any time. Request deletion of your " +
            "account and cloud workspace data by emailing ${SupportContacts.SUPPORT_EMAIL}, " +
            "messaging ${SupportContacts.TELEGRAM_HANDLE} on Telegram, or via " +
            "${SupportContacts.WEBSITE_URL}; requests are completed within 30 days. Data on your " +
            "phone can be erased by clearing TapBook's storage in Android Settings or uninstalling " +
            "the app. Deleted data cannot be recovered, so export any reports you need first. Plan " +
            "fees already paid are not refunded because of a deletion request.",
        "11. Changes to these terms" to
            "These terms may be updated from time to time. Continuing to use TapBook after an " +
            "update means you accept the updated terms.",
        "12. Contact" to
            "Questions about these terms can be sent to Sisay Taye:\n$contactBlock"
    )

    const val DELETION_INTRO =
        "TapBook does not use a username or password. Your data lives on your phone and, if you " +
            "use a Corporate Join Code, in a shared cloud workspace. This page explains how to " +
            "delete both."

    const val DELETION_EMAIL_BODY =
        "Hello Sisay,\n\nPlease delete my TapBook account and cloud data.\n\n" +
            "Join Code (if any): \nRole (Owner or Sales): \nPhone model: \n\nThank you."

    val deletionSections = listOf(
        "1. Request account & cloud data deletion" to
            "Contact the developer, Sisay Taye, through any of these channels:\n" +
            "$contactBlock\n" +
            "Use the subject \"Account & data deletion\" and include your Join Code (shown in " +
            "Settings) and whether you are an Owner or Sales device, so the right workspace is " +
            "found. You can also tap \"Request account & data deletion\" under Help & Support to " +
            "open a pre-filled email.",
        "2. What gets deleted" to
            "• The cloud workspace linked to your Join Code.\n" +
            "• All payment entries synced to that workspace.\n" +
            "• Sales member records (device names and identifiers) for that workspace.\n" +
            "• Technical records tied to your device identifier.\n" +
            "Requests are completed within 30 days and you will be told when it is done. Records " +
            "the law requires us to keep, if any, are kept only as long as required.",
        "3. Clear data on your phone yourself" to
            "• Delete single entries: open a payment or notebook entry and delete it.\n" +
            "• Erase everything: Android Settings → Apps → TapBook → Storage → Clear storage " +
            "(or Clear data). This removes your ledger, settings, and Join Code from the phone.\n" +
            "• Uninstalling TapBook also erases all of its data on that phone.\n" +
            "Personal accounts never upload the ledger, so clearing storage removes all of it.",
        "4. Sales and Owner devices" to
            "• Sales: tap Leave workspace in Settings to disconnect from the Owner and remove " +
            "shared payments from your phone.\n" +
            "• Owner: remove Sales devices in Settings → Sales members. Entries an Owner deletes " +
            "are also removed from the shared cloud workspace.",
        "5. Before you delete" to
            "Deletion is permanent and cannot be undone. Export any PDF reports you need first. " +
            "Deleting data does not cancel or refund a plan you have already paid for."
    )
}
