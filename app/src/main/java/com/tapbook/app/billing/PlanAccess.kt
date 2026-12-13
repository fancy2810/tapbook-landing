package com.tapbook.app.billing

import com.tapbook.app.data.local.entity.AppSettingsEntity
import java.util.Calendar

/**
 * Manual plan windows plus a one-time 30-day free trial.
 * Personal plans enforce daily/monthly transaction quotas and a 3-channel cap.
 * Corporate (and legacy paid plans) are unlimited and may export professional reports.
 * Trial acts like Corporate for privileges. No auto-renewal.
 */
object PlanAccess {

    const val TRIAL_DAYS = 30
    const val PERSONAL_DAILY_LIMIT = 7
    const val PERSONAL_MONTHLY_LIMIT = 180
    const val PERSONAL_MAX_CHANNELS = 3

    enum class RecordBlock {
        LOCKED,
        DAILY_LIMIT,
        MONTHLY_LIMIT
    }

    fun isUnlocked(settings: AppSettingsEntity, now: Long = System.currentTimeMillis()): Boolean {
        if (settings.isStaff) return true
        if (isPaidPlanActive(settings, now)) return true
        return isTrialActive(settings.trialStartedAt, now)
    }

    /** Unlock only — call [recordBlock] with counts before inserting a new row. */
    fun canRecord(settings: AppSettingsEntity, now: Long = System.currentTimeMillis()): Boolean =
        isUnlocked(settings, now)

    fun recordBlock(
        settings: AppSettingsEntity,
        todayCount: Int,
        monthCount: Int,
        now: Long = System.currentTimeMillis()
    ): RecordBlock? {
        if (settings.isStaff) return null
        if (!isUnlocked(settings, now)) return RecordBlock.LOCKED
        // Trial acts like Corporate for first release.
        if (!isPaidPlanActive(settings, now) && isTrialActive(settings.trialStartedAt, now)) {
            return null
        }
        val plan = Plan.fromId(settings.activePlanId) ?: return null
        val daily = plan.dailyLimit
        if (daily != null && todayCount >= daily) return RecordBlock.DAILY_LIMIT
        val monthly = plan.monthlyLimit
        if (monthly != null && monthCount >= monthly) return RecordBlock.MONTHLY_LIMIT
        return null
    }

    fun canAcceptNewTransaction(
        settings: AppSettingsEntity,
        todayCount: Int,
        monthCount: Int,
        now: Long = System.currentTimeMillis()
    ): Boolean = recordBlock(settings, todayCount, monthCount, now) == null

    /** Basic ledger PDF (Daily / Weekly / Monthly) — Personal, Corporate, or trial. */
    fun canExportReports(
        settings: AppSettingsEntity,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (settings.isStaff) return true
        if (!isUnlocked(settings, now)) return false
        if (!isPaidPlanActive(settings, now) && isTrialActive(settings.trialStartedAt, now)) {
            return true
        }
        val plan = Plan.fromId(settings.activePlanId) ?: return false
        return plan.allowsReports
    }

    /** Professional / audit statement PDF — Corporate, trial, or legacy paid. */
    fun canExportProfessionalReports(
        settings: AppSettingsEntity,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (settings.isStaff) return true
        if (!isUnlocked(settings, now)) return false
        if (!isPaidPlanActive(settings, now) && isTrialActive(settings.trialStartedAt, now)) {
            return true
        }
        val plan = Plan.fromId(settings.activePlanId) ?: return false
        return plan.allowsProfessionalReports || plan.isCorporate
    }

    /** Whether another bank/wallet channel may be enabled under the active entitlement. */
    fun canAddTrackedChannel(
        settings: AppSettingsEntity,
        currentCount: Int,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (settings.isStaff) return true
        if (!isUnlocked(settings, now)) return false
        if (!isPaidPlanActive(settings, now) && isTrialActive(settings.trialStartedAt, now)) {
            return true
        }
        val plan = Plan.fromId(settings.activePlanId) ?: return true
        val max = plan.maxChannels ?: return true
        return currentCount < max
    }

    fun activePlan(settings: AppSettingsEntity): Plan? = Plan.fromId(settings.activePlanId)

    fun isPaidPlanActive(settings: AppSettingsEntity, now: Long = System.currentTimeMillis()): Boolean {
        Plan.fromId(settings.activePlanId) ?: return false
        val expires = settings.planExpiresAt ?: return false
        return now < expires
    }

    fun isTrialActive(startedAt: Long, now: Long = System.currentTimeMillis()): Boolean {
        if (startedAt <= 0L) return false
        return now < trialExpiresAt(startedAt)
    }

    fun trialDaysRemaining(startedAt: Long, now: Long = System.currentTimeMillis()): Int {
        if (!isTrialActive(startedAt, now)) return 0
        val ms = trialExpiresAt(startedAt) - now
        return ((ms + 24L * 60 * 60 * 1000 - 1) / (24L * 60 * 60 * 1000)).toInt().coerceAtLeast(1)
    }

    fun planState(settings: AppSettingsEntity, now: Long = System.currentTimeMillis()): String {
        if (isPaidPlanActive(settings, now)) {
            val plan = Plan.fromId(settings.activePlanId)
            return when {
                plan?.isPersonal == true -> "personal"
                plan?.isCorporate == true -> when (settings.activePlanId) {
                    Plan.ET_DAILY.id -> "daily"
                    Plan.ET_WEEKLY.id -> "weekly"
                    Plan.ET_MONTHLY.id, Plan.INTL_MONTHLY.id -> "monthly"
                    else -> "corporate"
                }
                else -> settings.activePlanId.orEmpty().ifBlank { "paid" }
            }
        }
        if (isTrialActive(settings.trialStartedAt, now)) return "free_trial"
        return "expired"
    }

    /** Local midnight at the start of day 31 (after 30 full calendar days). */
    fun trialExpiresAt(startedAt: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startedAt
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, TRIAL_DAYS)
        }
        return cal.timeInMillis
    }

    fun expiresAt(plan: Plan, from: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = from }
        return when (plan.id) {
            Plan.ET_DAILY.id -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            Plan.ET_WEEKLY.id -> from + 7L * 24 * 60 * 60 * 1000
            else -> {
                val months = plan.billingMonths.coerceAtLeast(1)
                cal.add(Calendar.MONTH, months)
                cal.timeInMillis
            }
        }
    }
}
