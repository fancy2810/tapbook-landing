package com.tapbook.app.sync

import com.tapbook.app.TapBookApp
import com.tapbook.app.billing.PlanAccess
import org.json.JSONObject

/**
 * Non-blocking developer telemetry. Offline or missing table must never affect the ledger.
 */
object Telemetry {

    suspend fun ping(app: TapBookApp, client: SupabaseClient) {
        if (!client.configured) return
        runCatching {
            val settings = app.repository.getSettings()
            val deviceId = app.repository.ensureDeviceId()
            val now = System.currentTimeMillis()
            val body = JSONObject().apply {
                put("device_id", deviceId)
                put("join_code", settings.joinCode ?: JSONObject.NULL)
                put("workspace_id", settings.workspaceId ?: JSONObject.NULL)
                put("role", settings.role.name)
                put("app_mode", settings.appMode)
                put("plan_state", PlanAccess.planState(settings, now))
                put("trial_days_left", PlanAccess.trialDaysRemaining(settings.trialStartedAt, now))
                put("last_seen_at", now)
                put("country_code", settings.countryCode)
            }.toString()
            client.upsertTelemetry(body)
        }
    }
}
