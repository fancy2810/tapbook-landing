package com.tapbook.app.sponsor

import kotlin.math.roundToLong

/**
 * Sponsorship banner pricing for first release.
 * Base rate is 10,000 ETB per month, then scales by booked months,
 * sponsor tier (placement), and reached user count.
 */
object SponsorPricing {

    const val BASE_MONTHLY_ETB = 10_000.0
    const val CURRENCY = "ETB"

    enum class SponsorTier(val id: String, val multiplier: Double) {
        STANDARD("standard", 1.0),   // basic / personal reach
        FEATURED("featured", 1.35),  // mid carousel priority
        PREMIUM("premium", 1.75);    // corporate / top slot

        companion object {
            fun fromId(raw: String?): SponsorTier {
                val key = raw.orEmpty().trim().lowercase()
                return entries.firstOrNull { it.id == key }
                    ?: when (key) {
                        "corporate", "corp" -> PREMIUM
                        "personal", "basic" -> STANDARD
                        else -> STANDARD
                    }
            }
        }
    }

    data class Quote(
        val months: Int,
        val audienceUsers: Int,
        val tier: SponsorTier,
        val baseMonthlyEtb: Double,
        val multiMonthDiscount: Double,
        val audienceMultiplier: Double,
        val tierMultiplier: Double,
        val totalEtb: Double,
        val perMonthEtb: Double
    ) {
        val priceLabel: String
            get() = "${formatEtb(totalEtb)} $CURRENCY"
        val perMonthLabel: String
            get() = "${formatEtb(perMonthEtb)} $CURRENCY / mo"
    }

    fun audienceMultiplier(userCount: Int): Double {
        val n = userCount.coerceAtLeast(0)
        return when {
            n >= 100_000 -> 2.0
            n >= 25_000 -> 1.5
            n >= 5_000 -> 1.25
            else -> 1.0
        }
    }

    /** Extra months raise total price; packages get a modest multi-month discount. */
    fun multiMonthDiscount(months: Int): Double {
        val m = months.coerceAtLeast(1)
        return when {
            m >= 12 -> 0.25
            m >= 6 -> 0.15
            m >= 3 -> 0.10
            m >= 2 -> 0.05
            else -> 0.0
        }
    }

    fun quote(
        months: Int,
        audienceUsers: Int,
        tier: SponsorTier = SponsorTier.STANDARD
    ): Quote {
        val m = months.coerceAtLeast(1)
        val audience = audienceMultiplier(audienceUsers)
        val discount = multiMonthDiscount(m)
        val gross = BASE_MONTHLY_ETB * m * tier.multiplier * audience
        val total = roundEtb(gross * (1.0 - discount))
        val perMonth = roundEtb(total / m)
        return Quote(
            months = m,
            audienceUsers = audienceUsers.coerceAtLeast(0),
            tier = tier,
            baseMonthlyEtb = BASE_MONTHLY_ETB,
            multiMonthDiscount = discount,
            audienceMultiplier = audience,
            tierMultiplier = tier.multiplier,
            totalEtb = total,
            perMonthEtb = perMonth
        )
    }

    /** Inclusive campaign window from [startsAtMs] for [months] calendar months. */
    fun campaignEndMs(startsAtMs: Long, months: Int): Long {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = startsAtMs }
        cal.add(java.util.Calendar.MONTH, months.coerceAtLeast(1))
        return cal.timeInMillis
    }

    fun formatEtb(amount: Double): String {
        val rounded = roundEtb(amount)
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", rounded)
        }
    }

    private fun roundEtb(amount: Double): Double =
        (amount * 100.0).roundToLong() / 100.0
}
