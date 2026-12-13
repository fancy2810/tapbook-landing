package com.tapbook.app.ui.billing

import com.tapbook.app.billing.Plan
import com.tapbook.app.billing.PlanAccess

/** Billing period chosen on the plans screen (Ethiopia ETB catalog). */
enum class BillingCycle(
    val months: Int,
    val idSuffix: String
) {
    MONTHLY(1, ""),
    THREE_MONTHS(3, "_3m"),
    SIX_MONTHS(6, "_6m"),
    YEARLY(12, "_1y");

    companion object {
        fun fromPlanId(planId: String?): BillingCycle {
            val id = planId.orEmpty()
            return when {
                id.endsWith("_1y") -> YEARLY
                id.endsWith("_6m") -> SIX_MONTHS
                id.endsWith("_3m") -> THREE_MONTHS
                else -> MONTHLY
            }
        }
    }
}

enum class PlanTier { PERSONAL, CORPORATE }

data class PlanPrice(
    val cycle: BillingCycle,
    val amount: Double,
    val savingsPercent: Int
) {
    val priceLabel: String
        get() = if (amount == amount.toLong().toDouble()) {
            "${amount.toLong()} ETB"
        } else {
            String.format("%.2f ETB", amount)
        }

    val perMonthLabel: String
        get() {
            val monthly = amount / cycle.months
            return if (cycle == BillingCycle.MONTHLY) {
                "$priceLabel / month"
            } else {
                String.format("~%.2f ETB / month", monthly)
            }
        }
}

data class PlanOffer(
    val tier: PlanTier,
    val titleEn: String,
    val titleAm: String,
    val badgeEn: String?,
    val badgeAm: String?,
    val featuresEn: List<String>,
    val featuresAm: List<String>,
    val prices: List<PlanPrice>
) {
    fun price(cycle: BillingCycle): PlanPrice =
        prices.firstOrNull { it.cycle == cycle } ?: prices.first()

    fun title(am: Boolean): String = if (am) titleAm else titleEn
    fun badge(am: Boolean): String? = if (am) badgeAm else badgeEn
    fun features(am: Boolean): List<String> = if (am) featuresAm else featuresEn

    fun toPlan(cycle: BillingCycle, ethiopia: Boolean): Plan {
        val price = price(cycle)
        return PlanCatalog.resolve(tier, cycle, ethiopia, price)
    }
}

/** UI catalog + mapping onto [Plan] rows used by checkout / PlanAccess. */
object PlanCatalog {

    val trialBannerEn = "30-Day Free Trial for All Plans"
    val trialBannerAm = "ለሁሉም ዕቅዶች የ30 ቀን ነፃ የሙከራ ጊዜ"
    val trialSubtitleEn = "የ30 ቀን ነፃ የሙከራ ጊዜ • ለ30 ቀን ምንም ክፍያ የለም"
    val trialSubtitleAm = "የ30 ቀን ነፃ የሙከራ ጊዜ • ለ30 ቀን ምንም ክፍያ የለም"
    val trialCtaEn = "Start 30-Day Free Trial"
    val trialCtaAm = "የ30 ቀን ነፃ ሙከራ ጀምር"
    val trialFinePrintEn = "First 30 days free, cancel anytime"
    val trialFinePrintAm = "የመጀመሪያዎቹ 30 ቀናት ነፃ ናቸው፤ በማንኛውም ጊዜ ማቋረጥ ይችላሉ"
    val subscribeCtaEn = "Subscribe now"
    val subscribeCtaAm = "አሁን ይመዝገቡ"
    val bestValueEn = "Best Value for Businesses"
    val bestValueAm = "ለንግድና ሱቆች ምርጥ ምርጫ"

    val personal = PlanOffer(
        tier = PlanTier.PERSONAL,
        titleEn = "Personal",
        titleAm = "የግል",
        badgeEn = null,
        badgeAm = null,
        featuresEn = listOf(
            "Single Account (ነጠላ አካውንት)",
            "Up to 3 bank/wallet channels (እስከ 3 ባንክ/ዋሌት)",
            "Daily, Weekly & Monthly basic ledger (መሰረታዊ ገቢና ወጪ)",
            "Offline-only access (በስልክ ላይ ብቻ)"
        ),
        featuresAm = listOf(
            "ነጠላ አካውንት",
            "እስከ 3 ባንክ/ዋሌት",
            "መሰረታዊ የዕለት፣ ሳምንትና ወር ገቢና ወጪ",
            "በስልክ ላይ ብቻ (ከመስመር ውጭ)"
        ),
        prices = listOf(
            PlanPrice(BillingCycle.MONTHLY, 30.0, 0),
            PlanPrice(BillingCycle.THREE_MONTHS, 80.0, 11),
            PlanPrice(BillingCycle.SIX_MONTHS, 150.0, 16),
            PlanPrice(BillingCycle.YEARLY, 270.0, 25)
        )
    )

    val corporate = PlanOffer(
        tier = PlanTier.CORPORATE,
        titleEn = "Corporate",
        titleAm = "ድርጅት",
        badgeEn = bestValueEn,
        badgeAm = bestValueAm,
        featuresEn = listOf(
            "Unlimited banks & wallets (ያልተገደበ ባንክና ዋሌት)",
            "Professional legal & audit reports (ደረጃውን የጠበቀ የፋይናንስ ሪፖርት ለኦዲተርና ገቢዎች)",
            "Multi-Account Dashboard (የግልና የስራ መለያ በአንድ ላይ)",
            "Cloud backup & sync (መረጃ ደመና ላይ ማስቀመጥ)",
            "Staff / Cashier Code linking across devices (የሰራተኛ/ሻጭ ኮድ ማገናኛ)",
            "Inventory Management with low-stock alerts & top-selling analysis (የዕቃ ክምችትና ሽያጭ ቁጥጥር)",
            "Digital Invoices sent directly via Telegram (የቴሌግራም ደረሰኝ መላክ)"
        ),
        featuresAm = listOf(
            "ያልተገደበ ባንክና ዋሌት",
            "ደረጃውን የጠበቀ የፋይናንስ ሪፖርት ለኦዲተርና ገቢዎች",
            "የግልና የስራ መለያ በአንድ ላይ",
            "መረጃ ደመና ላይ ማስቀመጥ",
            "የሰራተኛ/ሻጭ ኮድ ማገናኛ",
            "የዕቃ ክምችትና ሽያጭ ቁጥጥር",
            "የቴሌግራም ደረሰኝ መላክ"
        ),
        prices = listOf(
            PlanPrice(BillingCycle.MONTHLY, 199.99, 0),
            PlanPrice(BillingCycle.THREE_MONTHS, 540.0, 10),
            PlanPrice(BillingCycle.SIX_MONTHS, 999.0, 16),
            PlanPrice(BillingCycle.YEARLY, 1_800.0, 25)
        )
    )

    val offers = listOf(personal, corporate)

    fun cycleLabel(cycle: BillingCycle, am: Boolean): String = when (cycle) {
        BillingCycle.MONTHLY -> if (am) "ወርሃዊ" else "Monthly"
        BillingCycle.THREE_MONTHS -> if (am) "3 ወር" else "3 Months"
        BillingCycle.SIX_MONTHS -> if (am) "6 ወር" else "6 Months"
        BillingCycle.YEARLY -> if (am) "1 ዓመት (25% ቁጠባ)" else "1 Year (Save 25%)"
    }

    fun resolve(tier: PlanTier, cycle: BillingCycle, ethiopia: Boolean, price: PlanPrice): Plan {
        val base = when {
            ethiopia && tier == PlanTier.PERSONAL -> Plan.ET_PERSONAL
            ethiopia && tier == PlanTier.CORPORATE -> Plan.ET_CORPORATE
            !ethiopia && tier == PlanTier.PERSONAL -> Plan.INTL_PERSONAL
            else -> Plan.INTL_CORPORATE
        }
        if (!ethiopia) {
            // International keeps USD monthly catalog; cycle packs are Ethiopia-first.
            return if (cycle == BillingCycle.MONTHLY) base else base.copy(
                id = base.id + cycle.idSuffix,
                priceLabel = price.priceLabel.replace("ETB", "USD"),
                amount = price.amount,
                billingMonths = cycle.months,
                durationMs = cycle.months * 30L * 24 * 60 * 60 * 1000
            )
        }
        val id = if (cycle == BillingCycle.MONTHLY) base.id else base.id + cycle.idSuffix
        return base.copy(
            id = id,
            priceLabel = price.priceLabel,
            amount = price.amount,
            billingMonths = cycle.months,
            durationMs = cycle.months * 30L * 24 * 60 * 60 * 1000
        )
    }

    fun offerForPlanId(planId: String?): PlanOffer? {
        val plan = Plan.fromId(planId) ?: return null
        return if (plan.isCorporate) corporate else personal
    }
}

/**
 * Preferred plan/cycle while on trial (Room keeps activePlanId only after payment).
 * Trial expiry is derived from [AppSettingsEntity.trialStartedAt] via [PlanAccess].
 */
object SubscriptionStore {
    private const val PREFS = "tapbook_billing"
    private const val KEY_PLAN = "preferred_plan_id"
    private const val KEY_CYCLE = "preferred_cycle"
    private const val KEY_TIER = "preferred_tier"

    fun savePreference(context: android.content.Context, planId: String, cycle: BillingCycle, tier: PlanTier) {
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLAN, planId)
            .putString(KEY_CYCLE, cycle.name)
            .putString(KEY_TIER, tier.name)
            .apply()
    }

    fun preferredPlanId(context: android.content.Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_PLAN, null)

    fun preferredCycle(context: android.content.Context): BillingCycle {
        val raw = context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_CYCLE, null)
        return runCatching { BillingCycle.valueOf(raw.orEmpty()) }.getOrDefault(BillingCycle.MONTHLY)
    }

    fun preferredTier(context: android.content.Context): PlanTier {
        val raw = context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_TIER, null)
        return runCatching { PlanTier.valueOf(raw.orEmpty()) }.getOrDefault(PlanTier.PERSONAL)
    }

    data class Status(
        val unlocked: Boolean,
        val onTrial: Boolean,
        val trialDaysLeft: Int,
        val trialExpiresAt: Long,
        val paidPlanId: String?,
        val paidExpiresAt: Long?,
        val preferredPlanId: String?,
        val preferredCycle: BillingCycle
    )

    fun status(
        context: android.content.Context,
        settings: com.tapbook.app.data.local.entity.AppSettingsEntity,
        now: Long = System.currentTimeMillis()
    ): Status {
        val onTrial = !PlanAccess.isPaidPlanActive(settings, now) &&
            PlanAccess.isTrialActive(settings.trialStartedAt, now)
        return Status(
            unlocked = PlanAccess.isUnlocked(settings, now),
            onTrial = onTrial,
            trialDaysLeft = PlanAccess.trialDaysRemaining(settings.trialStartedAt, now),
            trialExpiresAt = if (settings.trialStartedAt > 0L) {
                PlanAccess.trialExpiresAt(settings.trialStartedAt)
            } else {
                0L
            },
            paidPlanId = settings.activePlanId.takeIf { PlanAccess.isPaidPlanActive(settings, now) },
            paidExpiresAt = settings.planExpiresAt.takeIf { PlanAccess.isPaidPlanActive(settings, now) },
            preferredPlanId = preferredPlanId(context),
            preferredCycle = preferredCycle(context)
        )
    }
}
