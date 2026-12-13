package com.tapbook.app.ui.billing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tapbook.app.billing.Plan
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.localization.AppCountry
import com.tapbook.app.localization.UiCopy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tiered plans + trial marketing UI. Hosted inside [PlansScreen] so the existing
 * manual payment / receipt checkout dialog stays unchanged.
 */
@Composable
fun BillingPlansSection(
    copy: UiCopy,
    languageCode: String,
    settings: AppSettingsEntity,
    status: SubscriptionStore.Status,
    onStartTrial: (Plan, BillingCycle, PlanTier) -> Unit,
    onSubscribe: (Plan, BillingCycle, PlanTier) -> Unit
) {
    val am = languageCode == "am"
    val ethiopia = AppCountry.fromCode(settings.countryCode).isEthiopia
    val cycle = remember { mutableStateOf(status.preferredCycle) }
    val initialTier = remember(status.paidPlanId, status.preferredPlanId) {
        Plan.fromId(status.paidPlanId ?: status.preferredPlanId)?.let {
            if (it.isCorporate) PlanTier.CORPORATE else PlanTier.PERSONAL
        } ?: PlanTier.CORPORATE
    }
    val tier = remember { mutableStateOf(initialTier) }
    val selectedOffer = if (tier.value == PlanTier.CORPORATE) PlanCatalog.corporate else PlanCatalog.personal
    val selectedPrice = selectedOffer.price(cycle.value)
    val selectedPlan = selectedOffer.toPlan(cycle.value, ethiopia)
    val trialAvailable = !status.onTrial && status.paidPlanId == null && settings.trialStartedAt <= 0L
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TrialBanner(am = am)
        StatusCard(am = am, status = status, dateFmt = dateFmt)

        Text(
            if (am) "የክፍያ ዑደት" else "Billing cycle",
            style = MaterialTheme.typography.titleMedium
        )
        CycleSelector(am = am, selected = cycle.value, onSelect = { cycle.value = it })

        Text(
            if (am) "ዕቅድ ይምረጡ" else "Choose a plan",
            style = MaterialTheme.typography.titleMedium
        )
        PlanCatalog.offers.forEach { offer ->
            TierCard(
                offer = offer,
                cycle = cycle.value,
                am = am,
                selected = tier.value == offer.tier,
                featured = offer.tier == PlanTier.CORPORATE,
                onSelect = { tier.value = offer.tier }
            )
        }

        val cta = if (trialAvailable) {
            if (am) PlanCatalog.trialCtaAm else PlanCatalog.trialCtaEn
        } else {
            if (am) PlanCatalog.subscribeCtaAm else PlanCatalog.subscribeCtaEn
        }
        Button(
            onClick = {
                if (trialAvailable) {
                    onStartTrial(selectedPlan, cycle.value, tier.value)
                } else {
                    onSubscribe(selectedPlan, cycle.value, tier.value)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$cta · ${selectedPrice.priceLabel}")
        }
        Text(
            if (am) PlanCatalog.trialFinePrintAm else PlanCatalog.trialFinePrintEn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun TrialBanner(am: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B6E4F)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (am) PlanCatalog.trialBannerAm else PlanCatalog.trialBannerEn,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                if (am) PlanCatalog.trialSubtitleAm else PlanCatalog.trialSubtitleEn,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE8F6EE)
            )
        }
    }
}

@Composable
private fun StatusCard(
    am: Boolean,
    status: SubscriptionStore.Status,
    dateFmt: SimpleDateFormat
) {
    val body = when {
        status.paidPlanId != null -> {
            val plan = Plan.fromId(status.paidPlanId)
            val until = status.paidExpiresAt?.let { dateFmt.format(Date(it)) }.orEmpty()
            if (am) "ንቁ ዕቅድ: ${plan?.title ?: status.paidPlanId} · እስከ $until"
            else "Active plan: ${plan?.title ?: status.paidPlanId} · until $until"
        }
        status.onTrial -> {
            if (am) {
                "ነፃ ሙከራ: ${status.trialDaysLeft} ቀናት ይቀራሉ (እስከ ${dateFmt.format(Date(status.trialExpiresAt))})"
            } else {
                "Free trial: ${status.trialDaysLeft} days left (until ${dateFmt.format(Date(status.trialExpiresAt))})"
            }
        }
        else -> if (am) {
            "ምንም ንቁ ዕቅድ የለም — ነፃ ሙከራ ወይም ይመዝገቡ።"
        } else {
            "No active plan — start a free trial or subscribe."
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Text(body, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CycleSelector(
    am: Boolean,
    selected: BillingCycle,
    onSelect: (BillingCycle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(BillingCycle.MONTHLY, BillingCycle.THREE_MONTHS).forEach { c ->
                FilterChip(
                    selected = selected == c,
                    onClick = { onSelect(c) },
                    label = { Text(PlanCatalog.cycleLabel(c, am)) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(BillingCycle.SIX_MONTHS, BillingCycle.YEARLY).forEach { c ->
                FilterChip(
                    selected = selected == c,
                    onClick = { onSelect(c) },
                    label = { Text(PlanCatalog.cycleLabel(c, am)) }
                )
            }
        }
    }
}

@Composable
private fun TierCard(
    offer: PlanOffer,
    cycle: BillingCycle,
    am: Boolean,
    selected: Boolean,
    featured: Boolean,
    onSelect: () -> Unit
) {
    val price = offer.price(cycle)
    OutlinedCard(
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    offer.title(am),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (featured && !offer.badge(am).isNullOrBlank()) {
                    Text(
                        offer.badge(am).orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                price.priceLabel,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                price.perMonthLabel + if (price.savingsPercent > 0) {
                    if (am) " · ${price.savingsPercent}% ቁጠባ" else " · ${price.savingsPercent}% off"
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            offer.features(am).forEach { feature ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(feature, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
