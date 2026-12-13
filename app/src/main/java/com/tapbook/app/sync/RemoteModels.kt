package com.tapbook.app.sync

import com.tapbook.app.data.local.entity.CachedSponsorEntity
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.sms.CounterpartyNames
import com.tapbook.app.sms.NoteText
import org.json.JSONArray
import org.json.JSONObject

data class RemoteWorkspace(
    val id: String,
    val joinCode: String
)

/** Sales/Staff row in public.workspace_members. */
data class WorkspaceMember(
    val id: String,
    val workspaceId: String,
    val deviceId: String,
    val displayName: String,
    val joinCode: String?,
    val role: String,
    val status: String,
    val joinedAt: String?,
    val lastSeenAt: Long?
) {
    val isActive: Boolean get() = status.equals("active", ignoreCase = true)
}

object RemoteJson {

    fun workspace(obj: JSONObject) = RemoteWorkspace(
        id = obj.getString("id"),
        joinCode = obj.getString("join_code")
    )

    fun workspaceMember(obj: JSONObject) = WorkspaceMember(
        id = obj.optString("id").orEmpty(),
        workspaceId = obj.optString("workspace_id").orEmpty(),
        deviceId = obj.optString("device_id").orEmpty(),
        displayName = jsonString(obj, "display_name")
            ?: obj.optString("device_id").takeLast(8).ifBlank { "Sales" },
        joinCode = jsonString(obj, "join_code"),
        role = obj.optString("role").ifBlank { "STAFF" },
        status = obj.optString("status").ifBlank { "active" },
        joinedAt = jsonString(obj, "joined_at"),
        lastSeenAt = obj.optLong("last_seen_at").takeIf { obj.has("last_seen_at") && !obj.isNull("last_seen_at") }
    )

    /**
     * Payload for public.payments — columns must match the Supabase schema
     * used by Owner upsert and Staff pull (currency normalized to ETB for ET).
     */
    fun paymentPayload(workspaceId: String, tx: TransactionEntity): JSONObject {
        val name = CounterpartyNames.sanitize(tx.payerName)
        val note = NoteText.userNote(tx.reason)
            ?: NoteText.clean(tx.reason, name)
            ?: CounterpartyNames.sanitize(tx.reference)
        val ref = CounterpartyNames.sanitize(tx.reference)
        val suffix = tx.accountSuffix.trim().takeIf { it.isNotBlank() }
        return JSONObject().apply {
            put("workspace_id", workspaceId)
            put("sms_hash", tx.smsHash)
            put("timestamp", tx.timestamp)
            put("amount", tx.amount)
            put("currency", syncCurrency(tx.currency))
            put("payer_name", name ?: JSONObject.NULL)
            put("payer_phone", CounterpartyNames.sanitize(tx.payerPhone) ?: JSONObject.NULL)
            put("sender_id", tx.senderId.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
            put("channel_id", tx.channelId.ifBlank { "bank" })
            put("reason", note ?: JSONObject.NULL)
            put("reference", ref ?: JSONObject.NULL)
            put("mode", tx.mode.ifBlank { "SHOP" })
            put(
                "direction",
                when {
                    tx.direction.equals("out", ignoreCase = true) -> "out"
                    else -> "in"
                }
            )
            put("account_suffix", suffix ?: JSONObject.NULL)
        }
    }

    fun toReplica(obj: JSONObject): TransactionEntity {
        val name = jsonString(obj, "payer_name")
        val ref = jsonString(obj, "reference")
        val rawReason = jsonString(obj, "reason")
        val reason = NoteText.userNote(rawReason)
            ?: NoteText.clean(rawReason, name)
            ?: ref
        return TransactionEntity(
            timestamp = obj.optLong("timestamp"),
            amount = obj.optDouble("amount"),
            currency = syncCurrency(jsonString(obj, "currency")),
            payerName = name,
            payerPhone = jsonString(obj, "payer_phone"),
            senderId = jsonString(obj, "sender_id").orEmpty(),
            channelId = jsonString(obj, "channel_id") ?: "bank",
            reason = reason,
            reference = ref,
            tripId = null,
            mode = jsonString(obj, "mode") ?: "SHOP",
            rawSms = "",
            smsHash = jsonString(obj, "sms_hash").orEmpty(),
            remoteId = jsonString(obj, "id"),
            source = TransactionEntity.SOURCE_REMOTE,
            direction = com.tapbook.app.sms.TxDirection.fromId(
                jsonString(obj, "direction")
                    ?: jsonString(obj, "tx_direction")
                    ?: jsonString(obj, "type")
                    ?: "in"
            ).id,
            accountSuffix = jsonString(obj, "account_suffix").orEmpty(),
            txKind = if (
                com.tapbook.app.sms.TransferDetector.looksLikeStored(null, name, reason)
            ) {
                com.tapbook.app.sms.TransactionKind.TRANSFER.id
            } else {
                com.tapbook.app.sms.TransactionKind.NORMAL.id
            }
        )
    }

    fun toSponsor(obj: JSONObject): CachedSponsorEntity {
        val now = System.currentTimeMillis()
        val months = obj.optInt("months", 0).coerceAtLeast(0)
        val startsAt = com.tapbook.app.sponsor.SponsorSchedule.parseInstant(
            when {
                obj.has("starts_at") && !obj.isNull("starts_at") -> obj.get("starts_at")
                obj.has("starts_at_ms") && !obj.isNull("starts_at_ms") -> obj.get("starts_at_ms")
                else -> null
            }
        )
        var endsAt = com.tapbook.app.sponsor.SponsorSchedule.parseInstant(
            when {
                obj.has("ends_at") && !obj.isNull("ends_at") -> obj.get("ends_at")
                obj.has("ends_at_ms") && !obj.isNull("ends_at_ms") -> obj.get("ends_at_ms")
                else -> null
            }
        )
        if (endsAt <= 0L && startsAt > 0L && months > 0) {
            endsAt = com.tapbook.app.sponsor.SponsorPricing.campaignEndMs(startsAt, months)
        }
        val tier = com.tapbook.app.sponsor.SponsorPricing.SponsorTier.fromId(
            jsonString(obj, "sponsor_tier") ?: jsonString(obj, "tier")
        )
        val audience = obj.optInt("audience_users", obj.optInt("user_count", 0)).coerceAtLeast(0)
        val price = when {
            obj.has("price_etb") && !obj.isNull("price_etb") -> obj.optDouble("price_etb", 0.0)
            months > 0 -> com.tapbook.app.sponsor.SponsorPricing.quote(months, audience, tier).totalEtb
            else -> 0.0
        }
        val flaggedActive = obj.optBoolean("is_active", true)
        val live = com.tapbook.app.sponsor.SponsorSchedule.isLive(flaggedActive, startsAt, endsAt, now)
        return CachedSponsorEntity(
            id = jsonString(obj, "id") ?: "remote-$now",
            titleAm = jsonString(obj, "title_am").orEmpty(),
            titleEn = jsonString(obj, "title_en").orEmpty(),
            subtitleAm = jsonString(obj, "subtitle_am").orEmpty(),
            subtitleEn = jsonString(obj, "subtitle_en").orEmpty(),
            ctaLabel = jsonString(obj, "cta_label") ?: "Open",
            actionUrl = jsonString(obj, "action_url").orEmpty(),
            imageUrl1 = jsonString(obj, "image_url_1").orEmpty(),
            imageUrl2 = jsonString(obj, "image_url_2"),
            bgColorHex = jsonString(obj, "bg_color_hex") ?: "#0B6E4F",
            sortOrder = obj.optInt("sort_order", 0),
            isActive = live,
            builtIn = false,
            updatedAt = now,
            startsAtMs = startsAt,
            endsAtMs = endsAt,
            months = months,
            sponsorTier = tier.id,
            audienceUsers = audience,
            priceEtb = price
        )
    }

    /**
     * JSONObject.optString returns the literal "null" for JSON null — never treat that as data.
     */
    fun jsonString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return CounterpartyNames.sanitize(obj.optString(key))
    }

    fun objects(body: String): List<JSONObject> {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed == "null") return emptyList()
        return if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            (0 until arr.length()).map { arr.getJSONObject(it) }
        } else {
            listOf(JSONObject(trimmed))
        }
    }

    fun firstObject(body: String): JSONObject? = objects(body).firstOrNull()

    fun syncCurrency(raw: String?): String {
        val code = raw.orEmpty().trim().uppercase()
        return when (code) {
            "", "BR", "BIRR", "ብር", "NULL" -> "ETB"
            else -> code
        }
    }
}
