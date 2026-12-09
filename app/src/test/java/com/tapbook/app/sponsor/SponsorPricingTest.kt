package com.tapbook.app.sponsor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SponsorPricingTest {

    @Test
    fun baseMonthIsTenThousand() {
        val quote = SponsorPricing.quote(months = 1, audienceUsers = 100)
        assertEquals(10_000.0, quote.totalEtb, 0.001)
        assertEquals(10_000.0, quote.perMonthEtb, 0.001)
    }

    @Test
    fun extraMonthsScaleTotalWithDiscount() {
        val two = SponsorPricing.quote(months = 2, audienceUsers = 100)
        // 10_000 * 2 * 0.95 = 19_000
        assertEquals(19_000.0, two.totalEtb, 0.001)

        val twelve = SponsorPricing.quote(months = 12, audienceUsers = 100)
        // 10_000 * 12 * 0.75 = 90_000
        assertEquals(90_000.0, twelve.totalEtb, 0.001)
    }

    @Test
    fun tierAndAudienceScalePrice() {
        val premium = SponsorPricing.quote(
            months = 1,
            audienceUsers = 30_000,
            tier = SponsorPricing.SponsorTier.PREMIUM
        )
        // 10_000 * 1.75 * 1.5 = 26_250
        assertEquals(26_250.0, premium.totalEtb, 0.001)
    }

    @Test
    fun expiredBannerIsNotLive() {
        val now = 1_700_000_000_000L
        assertTrue(SponsorSchedule.isLive(true, startsAtMs = 0L, endsAtMs = 0L, now = now))
        assertFalse(SponsorSchedule.isLive(true, startsAtMs = 0L, endsAtMs = now, now = now))
        assertFalse(SponsorSchedule.isLive(true, startsAtMs = now + 1, endsAtMs = now + 10_000, now = now))
        assertTrue(SponsorSchedule.isLive(true, startsAtMs = now - 1, endsAtMs = now + 10_000, now = now))
        assertTrue(SponsorSchedule.isExpired(now, now))
        assertFalse(SponsorSchedule.isExpired(0L, now))
    }

    @Test
    fun campaignEndAddsMonths() {
        val start = 1_704_067_200_000L // fixed epoch
        val end = SponsorPricing.campaignEndMs(start, 1)
        assertTrue(end > start)
    }
}
