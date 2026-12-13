package com.tapbook.app.ui.billing

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tapbook.app.billing.CheckoutIntent
import com.tapbook.app.billing.PaymentReceiverConfig
import com.tapbook.app.billing.Plan
import com.tapbook.app.localization.AppCountry
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.sms.PaymentChannel
import com.tapbook.app.util.Formatters
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(
    copy: UiCopy,
    countryCode: String,
    languageCode: String,
    settings: com.tapbook.app.data.local.entity.AppSettingsEntity,
    subscriptionStatus: SubscriptionStore.Status,
    checkout: CheckoutIntent?,
    proofRef: String,
    paidAmount: String,
    receiverOnReceipt: String,
    receiptUri: Uri?,
    creditBalance: Double,
    lastOverpayment: Double,
    refundRequested: Boolean,
    onStartTrial: (Plan, BillingCycle, PlanTier) -> Unit,
    onSubscribe: (Plan, BillingCycle, PlanTier) -> Unit,
    onPay: (Plan, PaymentChannel) -> Unit,
    onProofRef: (String) -> Unit,
    onPaidAmount: (String) -> Unit,
    onReceiverOnReceipt: (String) -> Unit,
    onAttachReceipt: () -> Unit,
    onSubmitProof: () -> Unit,
    onDismissCheckout: () -> Unit,
    onRequestRefund: () -> Unit,
    onCopyPaymentDetail: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ethiopia = AppCountry.fromCode(countryCode).isEthiopia
    val channels = PaymentReceiverConfig.planPaymentChannels()
    val selectedChannel = remember(ethiopia) { mutableStateOf(channels.first()) }
    val channelMenu = remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(copy.plans, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = if (ethiopia) copy.ethiopiaPlans else copy.internationalPlan,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        item {
            BillingPlansSection(
                copy = copy,
                languageCode = languageCode,
                settings = settings,
                status = subscriptionStatus,
                onStartTrial = onStartTrial,
                onSubscribe = { plan, cycle, tier ->
                    onSubscribe(plan, cycle, tier)
                    onPay(plan, selectedChannel.value)
                }
            )
        }
        item {
            Text(
                text = if (ethiopia) copy.paymentMethodsEt else copy.paymentMethodsIntl,
                style = MaterialTheme.typography.titleMedium
            )
            ExposedDropdownMenuBox(
                expanded = channelMenu.value,
                onExpandedChange = { channelMenu.value = it },
                modifier = Modifier.padding(top = 8.dp)
            ) {
                OutlinedTextField(
                    value = selectedChannel.value.displayName,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .menuAnchor(type = MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(channelMenu.value) }
                )
                ExposedDropdownMenu(expanded = channelMenu.value, onDismissRequest = { channelMenu.value = false }) {
                    channels.forEach { channel ->
                        DropdownMenuItem(
                            text = { Text(channel.displayName) },
                            onClick = {
                                selectedChannel.value = channel
                                channelMenu.value = false
                            }
                        )
                    }
                }
            }
        }
        item {
            Text(
                text = copy.checkoutHint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            PaymentAccountsCopyBlock(
                copy = copy,
                onCopy = onCopyPaymentDetail
            )
        }
        if (creditBalance > 0.009 || lastOverpayment > 0.009) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${copy.creditBalanceLabel}: ${Formatters.money(creditBalance, "ETB")}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (lastOverpayment > 0.009) {
                            Text(
                                copy.overpaymentNoted,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (refundRequested) {
                            Text(copy.refundRequested, color = MaterialTheme.colorScheme.primary)
                        } else if (creditBalance > 0.009) {
                            OutlinedButton(onClick = onRequestRefund, modifier = Modifier.fillMaxWidth()) {
                                Text(copy.requestRefund)
                            }
                        }
                    }
                }
            }
        }
    }

    checkout?.let {
        AlertDialog(
            onDismissRequest = onDismissCheckout,
            title = { Text("${copy.payNow} ${it.plan.priceLabel}") },
            text = {
                val dest = PaymentReceiverConfig.destination(it.channel)
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(it.instructions)
                    Text(
                        "${copy.receiverOnReceipt}: ${PaymentReceiverConfig.RECEIVER_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    PaymentAccountsCopyBlock(
                        copy = copy,
                        onCopy = onCopyPaymentDetail,
                        highlightAccount = dest.account
                    )
                    OutlinedTextField(
                        value = proofRef,
                        onValueChange = onProofRef,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(copy.receiptIdHint) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = paidAmount,
                        onValueChange = onPaidAmount,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(copy.paidAmountHint) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = receiverOnReceipt,
                        onValueChange = onReceiverOnReceipt,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(copy.receiverOnReceipt) },
                        placeholder = { Text("${PaymentReceiverConfig.RECEIVER_NAME} / ${dest.account}") },
                        singleLine = true
                    )
                    OutlinedButton(onClick = onAttachReceipt, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.attachReceipt)
                    }
                    if (receiptUri != null) {
                        Text(copy.receiptAttached, color = MaterialTheme.colorScheme.primary)
                        AsyncImage(
                            model = receiptUri,
                            contentDescription = copy.attachReceipt,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = onSubmitProof) { Text(copy.submitReceipt) }
            },
            dismissButton = {
                TextButton(onClick = onDismissCheckout) { Text(copy.cancel) }
            }
        )
    }
}

@Composable
private fun PlanCard(copy: UiCopy, plan: Plan, onPay: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(planTitle(copy, plan), style = MaterialTheme.typography.titleMedium)
            Text(plan.priceLabel, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(
                planBody(copy, plan),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onPay, modifier = Modifier.fillMaxWidth()) {
                Text("${copy.payNow} ${plan.priceLabel}")
            }
        }
    }
}

private fun planTitle(copy: UiCopy, plan: Plan): String = when (plan.tier) {
    Plan.Tier.PERSONAL -> copy.planPersonal
    Plan.Tier.CORPORATE -> copy.planCorporate
}

private fun planBody(copy: UiCopy, plan: Plan): String = when (plan.tier) {
    Plan.Tier.PERSONAL -> copy.personalPlanBody
    Plan.Tier.CORPORATE -> copy.corporatePlanBody
}

@Composable
private fun PaymentAccountsCopyBlock(
    copy: UiCopy,
    onCopy: (String) -> Unit,
    highlightAccount: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Telebirr / CBE Birr share the same phone number — one copy control.
        CopyablePaymentValue(
            label = copy.telebirrNumberLabel,
            value = PaymentReceiverConfig.TELEBIRR_NUMBER,
            copyLabel = copy.copyNumber,
            copiedLabel = copy.accountCopied,
            emphasized = highlightAccount == PaymentReceiverConfig.TELEBIRR_NUMBER ||
                highlightAccount == PaymentReceiverConfig.CBE_BIRR_NUMBER,
            onCopy = onCopy
        )
        CopyablePaymentValue(
            label = copy.cbeAccountLabel,
            value = PaymentReceiverConfig.CBE_ACCOUNT,
            copyLabel = copy.copyNumber,
            copiedLabel = copy.accountCopied,
            emphasized = highlightAccount == PaymentReceiverConfig.CBE_ACCOUNT,
            onCopy = onCopy
        )
    }
}

@Composable
private fun CopyablePaymentValue(
    label: String,
    value: String,
    copyLabel: String,
    copiedLabel: String,
    emphasized: Boolean,
    onCopy: (String) -> Unit
) {
    if (value.isBlank()) return
    val justCopied = remember(value) { mutableStateOf(false) }
    LaunchedEffect(justCopied.value) {
        if (!justCopied.value) return@LaunchedEffect
        delay(2_000)
        justCopied.value = false
    }
    fun copyNow() {
        onCopy(value)
        justCopied.value = true
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = ::copyNow)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (emphasized) FontWeight.Bold else FontWeight.SemiBold,
                color = if (emphasized) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            if (justCopied.value) {
                Text(
                    copiedLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        OutlinedButton(onClick = ::copyNow) {
            Text(if (justCopied.value) copiedLabel else copyLabel)
        }
    }
}
