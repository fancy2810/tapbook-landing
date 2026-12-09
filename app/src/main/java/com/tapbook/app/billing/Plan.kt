package com.tapbook.app.billing

/**
 * Manual plans only. There is no auto-renewal or background debit.
 * First-release tiers: Personal (quota) and Corporate (unlimited + PDF reports).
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
    val allowsReports: Boolean = false
) {
    enum class Region { ETHIOPIA, INTERNATIONAL }
    enum class Tier { PERSONAL, CORPORATE }

    val isCorporate: Boolean get() = tier == Tier.CORPORATE
    val isPersonal: Boolean get() = tier == Tier.PERSONAL

    companion object {
        private const val DAY = 24L * 60 * 60 * 1000

        /** Personal income/expense — ~7/day and ~180/month. */
        val ET_PERSONAL = Plan(
            id = "et_personal",
            title = "Personal",
            priceLabel = "59.99 ETB",
            amount = 59.99,
            currency = "ETB",
            durationMs = 30 * DAY,
            region = Region.ETHIOPIA,
            tier = Tier.PERSONAL,
            dailyLimit = 7,
            monthlyLimit = 180,
            allowsReports = false
        )

        /** Corporate — unlimited transactions + Daily/Weekly/Monthly PDF. */
        val ET_CORPORATE = Plan(
            id = "et_corporate",
            title = "Corporate",
            priceLabel = "299 ETB",
            amount = 299.0,
            currency = "ETB",
            durationMs = 30 * DAY,
            region = Region.ETHIOPIA,
            tier = Tier.CORPORATE,
            dailyLimit = null,
            monthlyLimit = null,
            allowsReports = true
        )

        val INTL_PERSONAL = Plan(
            id = "intl_personal",
            title = "Personal",
            priceLabel = "$59.99",
            amount = 59.99,
            currency = "USD",
            durationMs = 30 * DAY,
            region = Region.INTERNATIONAL,
            tier = Tier.PERSONAL,
            dailyLimit = 7,
            monthlyLimit = 180,
            allowsReports = false
        )

        val INTL_CORPORATE = Plan(
            id = "intl_corporate",
            title = "Corporate",
            priceLabel = "$299",
            amount = 299.0,
            currency = "USD",
            durationMs = 30 * DAY,
            region = Region.INTERNATIONAL,
            tier = Tier.CORPORATE,
            dailyLimit = null,
            monthlyLimit = null,
            allowsReports = true
        )

        // Legacy IDs (still paid until expiry; treated as Corporate privileges).
        val ET_DAILY = Plan("et_daily", "Daily", "10 ETB", 10.0, "ETB", DAY, Region.ETHIOPIA, Tier.CORPORATE, null, null, true)
        val ET_WEEKLY = Plan("et_weekly", "Weekly", "60 ETB", 60.0, "ETB", 7 * DAY, Region.ETHIOPIA, Tier.CORPORATE, null, null, true)
        val ET_MONTHLY = Plan("et_monthly", "Monthly", "200 ETB", 200.0, "ETB", 30 * DAY, Region.ETHIOPIA, Tier.CORPORATE, null, null, true)
        val INTL_MONTHLY = Plan("intl_monthly", "Monthly", "$7.99", 7.99, "USD", 30 * DAY, Region.INTERNATIONAL, Tier.CORPORATE, null, null, true)

        val ethiopia = listOf(ET_PERSONAL, ET_CORPORATE)
        val international = listOf(INTL_PERSONAL, INTL_CORPORATE)

        private val allKnown = ethiopia + international + listOf(ET_DAILY, ET_WEEKLY, ET_MONTHLY, INTL_MONTHLY)

        fun fromId(id: String?): Plan? = allKnown.firstOrNull { it.id == id }

        fun forCountry(isEthiopia: Boolean): List<Plan> = if (isEthiopia) ethiopia else international
    }
}
