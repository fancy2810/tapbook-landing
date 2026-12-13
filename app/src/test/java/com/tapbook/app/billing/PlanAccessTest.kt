package com.tapbook.app.billing

import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.DeviceRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PlanAccessTest {

    @Test
    fun trialCoversThirtyCalendarDays() {
        val start = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 16, 10, 37, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day30Evening = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 15, 23, 59, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day31 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 16, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val settings = AppSettingsEntity(trialStartedAt = start)
        assertTrue(PlanAccess.isUnlocked(settings, start))
        assertTrue(PlanAccess.isUnlocked(settings, day30Evening))
        assertFalse(PlanAccess.isUnlocked(settings, day31))
        assertFalse(PlanAccess.canRecord(settings, day31))
    }

    @Test
    fun staffStaysUnlockedWithoutPlan() {
        val settings = AppSettingsEntity(
            deviceRole = DeviceRole.STAFF.name,
            trialStartedAt = 0L
        )
        assertTrue(PlanAccess.isUnlocked(settings))
    }

    @Test
    fun personalPlanEnforcesDailyAndMonthlyLimits() {
        val now = System.currentTimeMillis()
        val settings = AppSettingsEntity(
            activePlanId = Plan.ET_PERSONAL.id,
            planExpiresAt = now + 30L * 24 * 60 * 60 * 1000,
            trialStartedAt = 0L
        )
        assertNull(PlanAccess.recordBlock(settings, todayCount = 6, monthCount = 10, now = now))
        assertEquals(
            PlanAccess.RecordBlock.DAILY_LIMIT,
            PlanAccess.recordBlock(settings, todayCount = 7, monthCount = 10, now = now)
        )
        assertEquals(
            PlanAccess.RecordBlock.MONTHLY_LIMIT,
            PlanAccess.recordBlock(settings, todayCount = 1, monthCount = 180, now = now)
        )
        assertTrue(PlanAccess.canAcceptNewTransaction(settings, 0, 0, now))
        assertTrue(PlanAccess.canExportReports(settings, now))
        assertFalse(PlanAccess.canExportProfessionalReports(settings, now))
        assertTrue(PlanAccess.canAddTrackedChannel(settings, currentCount = 2, now = now))
        assertFalse(PlanAccess.canAddTrackedChannel(settings, currentCount = 3, now = now))
    }

    @Test
    fun corporatePlanIsUnlimitedWithReports() {
        val now = System.currentTimeMillis()
        val settings = AppSettingsEntity(
            activePlanId = Plan.ET_CORPORATE.id,
            planExpiresAt = now + 30L * 24 * 60 * 60 * 1000,
            trialStartedAt = 0L
        )
        assertNull(PlanAccess.recordBlock(settings, todayCount = 500, monthCount = 5000, now = now))
        assertTrue(PlanAccess.canExportReports(settings, now))
        assertTrue(PlanAccess.canExportProfessionalReports(settings, now))
        assertTrue(PlanAccess.canAddTrackedChannel(settings, currentCount = 20, now = now))
    }

    @Test
    fun multiMonthPackUsesBillingMonthsForExpiry() {
        val from = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val expires = PlanAccess.expiresAt(Plan.ET_CORPORATE_3M, from)
        val cal = Calendar.getInstance().apply { timeInMillis = expires }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.APRIL, cal.get(Calendar.MONTH))
        assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
    }
}
