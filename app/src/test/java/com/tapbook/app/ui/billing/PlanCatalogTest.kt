package com.tapbook.app.ui.billing

import com.tapbook.app.billing.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanCatalogTest {

    @Test
    fun personalMonthlyIsThirtyEtb() {
        val plan = PlanCatalog.personal.toPlan(BillingCycle.MONTHLY, ethiopia = true)
        assertEquals("et_personal", plan.id)
        assertEquals(30.0, plan.amount, 0.001)
        assertEquals(1, plan.billingMonths)
        assertEquals(3, plan.maxChannels)
        assertFalse(plan.allowsProfessionalReports)
        assertTrue(plan.allowsReports)
    }

    @Test
    fun corporateYearlyMatchesCatalog() {
        val plan = PlanCatalog.corporate.toPlan(BillingCycle.YEARLY, ethiopia = true)
        assertEquals("et_corporate_1y", plan.id)
        assertEquals(1_800.0, plan.amount, 0.001)
        assertEquals(12, plan.billingMonths)
        assertTrue(plan.allowsProfessionalReports)
        assertEquals(Plan.ET_CORPORATE_1Y.amount, plan.amount, 0.001)
    }

    @Test
    fun threeMonthPersonalDiscountPack() {
        val plan = PlanCatalog.personal.toPlan(BillingCycle.THREE_MONTHS, ethiopia = true)
        assertEquals(80.0, plan.amount, 0.001)
        assertEquals(3, plan.billingMonths)
        assertEquals(Plan.Tier.PERSONAL, plan.tier)
    }
}
