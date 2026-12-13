package com.tapbook.app.billing

/**
 * Manual plans only. There is no auto-renewal or background debit.
 * Catalog: Personal (quota, basic ledger) and Corporate (unlimited + professional reports).
 * Multi-month packs use the same tier privileges; [billingMonths] drives expiry.
 * Legacy daily/weekly/monthly IDs stay resolvable so existing activations keep working.
 */
data class Plan(
    val id: String,
    val title: String,
    val priceLabel: String,
    val amount: Double,
    val currency: String,
    val durationMs: Long,
    val region: Region,
    val tier: Tier = Tier.PERSONAL,
    val dailyLimit: Int? = null,
    val monthlyLimit: Int? = null,
    val allowsReports: Boolean = false,
    /** Professional / audit PDF & corporate tools (Corporate + trial). */
    val allowsProfessionalReports: Boolean = false,
    /** Max tracked bank/wallet channels; null = unlimited. */
    val maxChannels: Int? = null,
    val billingMonths: Int = 1
) {
    enum class Region { ETHIOPIA, INTERNATIONAL }
    enum class Tier { PERSONAL, CORPORATE }

    val isCorporate: Boolean get() = tier == Tier.CORPORATE
    val isPersonal: Boolean get() = tier == Tier.PERSONAL

    companion object {
        private const val DAY = 24L * 60 * 60 * 1000

        /** Personal — basic ledger, up to 3 channels, ~7/day and ~180/month. */
        val ET_PERSONAL = Plan(
            id = "et_personal",
            title = "Personal",
            priceLabel = "30 ETB",
            amount = 30.0,
            currency = "ETB",
            durationMs = 30 * DAY,
            region = Region.ETHIOPIA,
            tier = Tier.PERSONAL,
            dailyLimit = 7,
            monthlyLimit = 180,
            allowsReports = true,
            allowsProfessionalReports = false,
            maxChannels = 3,
            billingMonths = 1
        )

        /** Corporate — unlimited + professional reports + cloud/staff tools. */
        val ET_CORPORATE = Plan(
            id = "et_corporate",
            title = "Corporate",
            priceLabel = "199.99 ETB",
            amount = 199.99,
            currency = "ETB",
            durationMs = 30 * DAY,
            region = Region.ETHIOPIA,
            tier = Tier.CORPORATE,
            dailyLimit = null,
            monthlyLimit = null,
            allowsReports = true,
            allowsProfessionalReports = true,
            maxChannels = null,
            billingMonths = 1
        )

        val INTL_PERSONAL = Plan(
            id = "intl_personal",
            title = "Personal",
            priceLabel = "$4.99",
            amount = 4.99,
            currency = "USD",
            durationMs = 30 * DAY,
            region = Region.INTERNATIONAL,
            tier = Tier.PERSONAL,
            dailyLimit = 7,
            monthlyLimit = 180,
            allowsReports = true,
            allowsProfessionalReports = false,
            maxChannels = 3,
            billingMonths = 1
        )

        val INTL_CORPORATE = Plan(
            id = "intl_corporate",
            title = "Corporate",
            priceLabel = "$19.99",
            amount = 19.99,
            currency = "USD",
            durationMs = 30 * DAY,
            region = Region.INTERNATIONAL,
            tier = Tier.CORPORATE,
            dailyLimit = null,
            monthlyLimit = null,
            allowsReports = true,
            allowsProfessionalReports = true,
            maxChannels = null,
            billingMonths = 1
        )

        // Multi-month Ethiopia packs (same privileges as monthly tier).
        val ET_PERSONAL_3M = ET_PERSONAL.copy(
            id = "et_personal_3m",
            priceLabel = "80 ETB",
            amount = 80.0,
            durationMs = 90 * DAY,
            billingMonths = 3
        )
        val ET_PERSONAL_6M = ET_PERSONAL.copy(
            id = "et_personal_6m",
            priceLabel = "150 ETB",
            amount = 150.0,
            durationMs = 180 * DAY,
            billingMonths = 6
        )
        val ET_PERSONAL_1Y = ET_PERSONAL.copy(
            id = "et_personal_1y",
            priceLabel = "270 ETB",
            amount = 270.0,
            durationMs = 365 * DAY,
            billingMonths = 12
        )
        val ET_CORPORATE_3M = ET_CORPORATE.copy(
            id = "et_corporate_3m",
            priceLabel = "540 ETB",
            amount = 540.0,
            durationMs = 90 * DAY,
            billingMonths = 3
        )
        val ET_CORPORATE_6M = ET_CORPORATE.copy(
            id = "et_corporate_6m",
            priceLabel = "999 ETB",
            amount = 999.0,
            durationMs = 180 * DAY,
            billingMonths = 6
        )
        val ET_CORPORATE_1Y = ET_CORPORATE.copy(
            id = "et_corporate_1y",
            priceLabel = "1,800 ETB",
            amount = 1_800.0,
            durationMs = 365 * DAY,
            billingMonths = 12
        )

        // Legacy IDs (still paid until expiry; treated as Corporate privileges).
        val ET_DAILY = Plan(
            "et_daily", "Daily", "10 ETB", 10.0, "ETB", DAY, Region.ETHIOPIA,
            Tier.CORPORATE, null, null, true, true, null, 0
        )
        val ET_WEEKLY = Plan(
            "et_weekly", "Weekly", "60 ETB", 60.0, "ETB", 7 * DAY, Region.ETHIOPIA,
            Tier.CORPORATE, null, null, true, true, null, 0
        )
        val ET_MONTHLY = Plan(
            "et_monthly", "Monthly", "200 ETB", 200.0, "ETB", 30 * DAY, Region.ETHIOPIA,
            Tier.CORPORATE, null, null, true, true, null, 1
        )
        val INTL_MONTHLY = Plan(
            "intl_monthly", "Monthly", "$7.99", 7.99, "USD", 30 * DAY, Region.INTERNATIONAL,
            Tier.CORPORATE, null, null, true, true, null, 1
        )

        val ethiopia = listOf(ET_PERSONAL, ET_CORPORATE)
        val international = listOf(INTL_PERSONAL, INTL_CORPORATE)

        private val allKnown = ethiopia + international + listOf(
            ET_PERSONAL_3M, ET_PERSONAL_6M, ET_PERSONAL_1Y,
            ET_CORPORATE_3M, ET_CORPORATE_6M, ET_CORPORATE_1Y,
            ET_DAILY, ET_WEEKLY, ET_MONTHLY, INTL_MONTHLY
        )

        fun fromId(id: String?): Plan? {
            if (id.isNullOrBlank()) return null
            allKnown.firstOrNull { it.id == id }?.let { return it }
            // Dynamic cycle packs created via PlanCatalog.copy — rebuild from base + suffix.
            return when {
                id.startsWith("et_personal") -> cycleVariant(ET_PERSONAL, id)
                id.startsWith("et_corporate") -> cycleVariant(ET_CORPORATE, id)
                id.startsWith("intl_personal") -> cycleVariant(INTL_PERSONAL, id)
                id.startsWith("intl_corporate") -> cycleVariant(INTL_CORPORATE, id)
                else -> null
            }
        }

        private fun cycleVariant(base: Plan, id: String): Plan? {
            val months = when {
                id.endsWith("_1y") -> 12
                id.endsWith("_6m") -> 6
                id.endsWith("_3m") -> 3
                id == base.id -> 1
                else -> return null
            }
            if (months == 1) return base
            return allKnown.firstOrNull { it.id == id } ?: base.copy(
                id = id,
                billingMonths = months,
                durationMs = months * 30L * DAY
            )
        }

        fun forCountry(isEthiopia: Boolean): List<Plan> = if (isEthiopia) ethiopia else international
    }
}
