package com.tapbook.app.sync

import android.util.Log
import com.tapbook.app.data.local.entity.CachedSponsorEntity
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.sms.NoteText
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * REST client for public.workspaces + public.payments.
 *
 * Auth headers (from SupabaseConfig / BuildConfig / local.properties):
 * - Always: apikey = SUPABASE_ANON_KEY
 * - Legacy eyJ JWT only: also Authorization: Bearer <jwt>
 * - sb_publishable_ / sb_secret_: apikey ONLY (Bearer would fail JWT parse)
 */
class SupabaseClient(
    private val url: String = SupabaseConfig.url,
    private val anonKey: String = SupabaseConfig.anonKey
) {
    val configured: Boolean get() = SupabaseConfig.configured

    private val jsonMedia = "application/json".toMediaType()
    private val loggedConfig = AtomicBoolean(false)

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** Insert or merge workspace so Owner join_code always exists in Table Editor. */
    fun upsertWorkspace(joinCode: String): Result<RemoteWorkspace> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        val code = JoinCodes.normalize(joinCode)
        if (code.isBlank()) return Result.failure(IllegalArgumentException("Blank join_code"))
        val json = """{"join_code":"$code"}"""
        Log.d(TAG, "upsertWorkspace payload=$json")
        val upserted = request(
            path = "/rest/v1/workspaces?on_conflict=join_code",
            method = "POST",
            json = json,
            extraHeaders = mapOf(
                "Prefer" to "return=representation,resolution=merge-duplicates"
            )
        ).mapCatching { text ->
            val obj = RemoteJson.firstObject(text)
                ?: error("Workspace upsert returned empty body for $code")
            RemoteJson.workspace(obj).also {
                Log.i(TAG, "upsertWorkspace OK id=${it.id} join_code=${it.joinCode}")
            }
        }
        if (upserted.isSuccess) return upserted
        Log.w(TAG, "upsertWorkspace failed for $code: ${upserted.exceptionOrNull()?.message}")
        val created = createWorkspace(code)
        if (created.isSuccess) return created
        return findWorkspace(code)
    }

    fun createWorkspace(joinCode: String): Result<RemoteWorkspace> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        val code = JoinCodes.normalize(joinCode)
        val json = """{"join_code":"$code"}"""
        return request(
            path = "/rest/v1/workspaces",
            method = "POST",
            json = json,
            extraHeaders = mapOf("Prefer" to "return=representation")
        ).mapCatching { text ->
            val obj = RemoteJson.firstObject(text) ?: error("empty workspace create")
            RemoteJson.workspace(obj)
        }.also { result ->
            result.exceptionOrNull()?.let { Log.e(TAG, "createWorkspace($code) failed: ${it.message}") }
        }
    }

    fun findWorkspace(joinCode: String): Result<RemoteWorkspace> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        val code = JoinCodes.normalize(joinCode)
        if (!JoinCodes.isValid(code)) {
            return Result.failure(IllegalArgumentException("Use a code like TB-A3K9"))
        }
        // Exact match first; ilike fallback only when the code is missing (not on HTTP errors).
        val attempts = listOf(
            "/rest/v1/workspaces?join_code=eq.${enc(code)}&select=id,join_code&limit=1",
            "/rest/v1/workspaces?join_code=ilike.${enc(code)}&select=id,join_code&limit=1"
        )
        var lastError: Throwable? = null
        for (path in attempts) {
            val result = request(path = path, method = "GET").mapCatching { text ->
                val obj = RemoteJson.firstObject(text)
                    ?: error("Unknown join code: $code")
                RemoteJson.workspace(obj)
            }
            if (result.isSuccess) {
                Log.i(TAG, "findWorkspace OK code=$code id=${result.getOrNull()?.id}")
                return result
            }
            lastError = result.exceptionOrNull()
            val msg = lastError?.message.orEmpty()
            if (msg.contains("Unknown join code", ignoreCase = true)) continue
            // Auth / transport errors: do not mask with a second attempt.
            break
        }
        Log.w(TAG, "findWorkspace($code) failed: ${lastError?.message}")
        return Result.failure(lastError ?: IllegalStateException("Unknown join code: $code"))
    }

    private fun enc(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    fun upsertPayment(workspaceId: String, tx: TransactionEntity): Result<String?> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId)) {
            return Result.failure(IllegalArgumentException("Invalid workspace_id"))
        }
        val payload = RemoteJson.paymentPayload(workspaceId, tx)
        Log.d(TAG, "upsertPayment ws=$workspaceId hash=${tx.smsHash} amount=${tx.amount} dir=${tx.direction}")
        return request(
            path = "/rest/v1/payments?on_conflict=workspace_id,sms_hash",
            method = "POST",
            json = payload.toString(),
            extraHeaders = mapOf(
                "Prefer" to "return=representation,resolution=merge-duplicates"
            )
        ).mapCatching { text ->
            val id = RemoteJson.firstObject(text)?.optString("id")?.ifBlank { null } ?: tx.smsHash
            Log.i(TAG, "upsertPayment OK id=$id ws=$workspaceId")
            id
        }.also { result ->
            result.exceptionOrNull()?.let {
                Log.e(TAG, "upsertPayment hash=${tx.smsHash} ws=$workspaceId failed: ${it.message}")
            }
        }
    }

    fun listActiveSponsors(): Result<List<CachedSponsorEntity>> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        // Prefer server-side active + not-ended rows; client still filters by starts/ends.
        val path =
            "/rest/v1/sponsors?is_active=eq.true&or=(ends_at.is.null,ends_at.gt.now())&order=sort_order.asc&select=*"
        return request(
            path = path,
            method = "GET"
        ).mapCatching { text ->
            val now = System.currentTimeMillis()
            RemoteJson.objects(text).map { RemoteJson.toSponsor(it) }
                .filter { it.isLive(now) }
        }.recoverCatching {
            // Older schemas without ends_at: fall back to is_active only.
            request(
                path = "/rest/v1/sponsors?is_active=eq.true&order=sort_order.asc&select=*",
                method = "GET"
            ).mapCatching { text ->
                val now = System.currentTimeMillis()
                RemoteJson.objects(text).map { RemoteJson.toSponsor(it) }
                    .filter { it.isLive(now) }
            }.getOrThrow()
        }
    }

    fun upsertTelemetry(json: String): Result<String> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        return request(
            path = "/rest/v1/device_telemetry?on_conflict=device_id",
            method = "POST",
            json = json,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates")
        )
    }

    /** Patch only the note/reason so Owner and Staff edits stay in sync without duplicating rows. */
    fun patchPaymentReason(workspaceId: String, smsHash: String, reason: String?): Result<Unit> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId) || smsHash.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid workspace/hash"))
        }
        val encodedWs = URLEncoder.encode(workspaceId, Charsets.UTF_8.name())
        val encodedHash = URLEncoder.encode(smsHash, Charsets.UTF_8.name())
        val note = NoteText.userNote(reason)
        val json = JSONObject().apply {
            put("reason", note ?: JSONObject.NULL)
        }.toString()
        return request(
            path = "/rest/v1/payments?workspace_id=eq.$encodedWs&sms_hash=eq.$encodedHash",
            method = "PATCH",
            json = json,
            extraHeaders = mapOf("Prefer" to "return=minimal")
        ).map { }
    }

    fun deletePayment(workspaceId: String, smsHash: String, remoteId: String? = null): Result<Unit> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId)) {
            return Result.failure(IllegalArgumentException("Invalid workspace_id"))
        }
        val encodedWs = enc(workspaceId)
        // Prefer stable sms_hash; fall back to row id when hash is blank.
        if (smsHash.isNotBlank()) {
            val byHash = request(
                path = "/rest/v1/payments?workspace_id=eq.$encodedWs&sms_hash=eq.${enc(smsHash)}",
                method = "DELETE"
            ).map { }
            if (byHash.isSuccess) return byHash
            Log.w(TAG, "deletePayment by hash failed: ${byHash.exceptionOrNull()?.message}")
        }
        val id = remoteId?.trim().orEmpty()
        if (id.isNotBlank()) {
            return request(
                path = "/rest/v1/payments?workspace_id=eq.$encodedWs&id=eq.${enc(id)}",
                method = "DELETE"
            ).map { }
        }
        return if (smsHash.isBlank()) {
            Result.failure(IllegalArgumentException("Missing sms_hash for delete"))
        } else {
            Result.failure(IllegalStateException("Delete payment failed for hash=$smsHash"))
        }
    }

    fun listPayments(workspaceId: String): Result<List<TransactionEntity>> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId)) {
            return Result.failure(IllegalArgumentException("Invalid workspace_id"))
        }
        val encodedId = URLEncoder.encode(workspaceId, Charsets.UTF_8.name())
        val all = mutableListOf<TransactionEntity>()
        var offset = 0
        val page = 500
        while (true) {
            val chunk = request(
                path = "/rest/v1/payments?workspace_id=eq.$encodedId&order=timestamp.desc&limit=$page&offset=$offset&select=*",
                method = "GET"
            ).mapCatching { text ->
                RemoteJson.objects(text).map { RemoteJson.toReplica(it) }
            }.getOrElse {
                Log.e(TAG, "listPayments($workspaceId) failed: ${it.message}")
                return Result.failure(it)
            }
            all.addAll(chunk)
            if (chunk.size < page) break
            offset += page
            if (offset >= 5_000) break
        }
        return Result.success(all)
    }

    /** One-shot probe used by SyncManager to surface auth failures early. */
    fun probeAuth(): Result<Unit> {
        if (!configured) {
            return Result.failure(IllegalStateException("Supabase is not configured"))
        }
        return request(
            path = "/rest/v1/workspaces?select=id&limit=1",
            method = "GET"
        ).map { }
    }

    fun upsertWorkspaceMember(
        workspaceId: String,
        deviceId: String,
        displayName: String,
        joinCode: String?,
        lastSeenAt: Long = System.currentTimeMillis()
    ): Result<WorkspaceMember> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId) || deviceId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid workspace/device"))
        }
        val json = JSONObject().apply {
            put("workspace_id", workspaceId)
            put("device_id", deviceId)
            put("display_name", displayName.ifBlank { "Sales · ${deviceId.takeLast(6)}" })
            put("join_code", joinCode?.let { JoinCodes.normalize(it) } ?: JSONObject.NULL)
            put("role", "STAFF")
            put("status", "active")
            put("last_seen_at", lastSeenAt)
            put("revoked_at", JSONObject.NULL)
        }.toString()
        return request(
            path = "/rest/v1/workspace_members?on_conflict=workspace_id,device_id",
            method = "POST",
            json = json,
            extraHeaders = mapOf(
                "Prefer" to "return=representation,resolution=merge-duplicates"
            )
        ).mapCatching { text ->
            val obj = RemoteJson.firstObject(text) ?: error("empty workspace_members upsert")
            RemoteJson.workspaceMember(obj)
        }
    }

    fun listActiveWorkspaceMembers(workspaceId: String): Result<List<WorkspaceMember>> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId)) {
            return Result.failure(IllegalArgumentException("Invalid workspace_id"))
        }
        val encoded = enc(workspaceId)
        return request(
            path = "/rest/v1/workspace_members?workspace_id=eq.$encoded&status=eq.active&order=joined_at.asc&select=*",
            method = "GET"
        ).mapCatching { text ->
            RemoteJson.objects(text).map { RemoteJson.workspaceMember(it) }
        }
    }

    fun getWorkspaceMember(workspaceId: String, deviceId: String): Result<WorkspaceMember?> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId) || deviceId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid workspace/device"))
        }
        return request(
            path = "/rest/v1/workspace_members?workspace_id=eq.${enc(workspaceId)}&device_id=eq.${enc(deviceId)}&select=*&limit=1",
            method = "GET"
        ).mapCatching { text ->
            RemoteJson.firstObject(text)?.let { RemoteJson.workspaceMember(it) }
        }
    }

    fun revokeWorkspaceMember(workspaceId: String, deviceId: String): Result<Unit> {
        if (!configured) return Result.failure(IllegalStateException("Supabase is not configured"))
        if (!JoinCodes.isRemoteId(workspaceId) || deviceId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid workspace/device"))
        }
        val iso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val json = JSONObject().apply {
            put("status", "revoked")
            put("revoked_at", iso)
        }.toString()
        return request(
            path = "/rest/v1/workspace_members?workspace_id=eq.${enc(workspaceId)}&device_id=eq.${enc(deviceId)}",
            method = "PATCH",
            json = json,
            extraHeaders = mapOf("Prefer" to "return=minimal")
        ).map { }
    }

    private fun applyAuthHeaders(builder: Request.Builder) {
        // Always send apikey. Legacy eyJ anon JWTs also need Authorization: Bearer.
        // Publishable sb_* keys: apikey is enough; Bearer is included when accepted by the project.
        builder.header("apikey", anonKey)
        if (SupabaseConfig.isLegacyJwt || SupabaseConfig.isPublishableOrSecret) {
            builder.header("Authorization", "Bearer $anonKey")
        }
    }

    private fun logConfigOnce() {
        if (!loggedConfig.compareAndSet(false, true)) return
        Log.i(
            TAG,
            "Supabase config url=$url key=${SupabaseConfig.keyFingerprint()} " +
                "jwt=${SupabaseConfig.isLegacyJwt} publishable=${SupabaseConfig.isPublishableOrSecret}"
        )
    }

    private fun request(
        path: String,
        method: String,
        json: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): Result<String> = runCatching {
        logConfigOnce()
        val builder = Request.Builder()
            .url("$url$path")
            .header("Accept", "application/json")
        applyAuthHeaders(builder)
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        if (json != null) {
            builder.header("Content-Type", "application/json")
            builder.method(method, json.toRequestBody(jsonMedia))
        } else {
            builder.method(method, null)
        }
        http.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val hint = when {
                    response.code == 401 && body.contains("Invalid API key", ignoreCase = true) ->
                        " — SUPABASE_ANON_KEY in local.properties is rejected by this project. " +
                            "Copy a fresh Publishable key or legacy anon JWT from Dashboard → Settings → API Keys, then rebuild."
                    response.code == 401 && body.contains("JWT", ignoreCase = true) ->
                        " — do not put sb_publishable_ keys in Authorization; use apikey only (or use legacy eyJ anon JWT)."
                    else -> ""
                }
                Log.e(TAG, "HTTP ${response.code} $method $path → $body$hint")
                error("HTTP ${response.code}: $body$hint")
            }
            if (body.isNotBlank()) {
                Log.d(TAG, "HTTP ${response.code} $method $path ok bytes=${body.length}")
            }
            body
        }
    }

    companion object {
        private const val TAG = "TapBookSync"
    }
}
