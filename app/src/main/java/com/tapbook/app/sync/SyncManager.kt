package com.tapbook.app.sync

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.tapbook.app.TapBookApp
import com.tapbook.app.data.local.entity.DeviceRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Owner → public.workspaces / public.payments; Staff ← same rows by join_code.
 * Local Room stays offline-first; cloud sync never blocks inserts.
 */
class SyncManager(
    private val app: TapBookApp,
    private val client: SupabaseClient = SupabaseClient()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val flushMutex = Mutex()
    private val pullMutex = Mutex()
    val configured: Boolean get() = client.configured

    fun registerNetworkCallback() {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    syncNow()
                    refreshSponsors()
                }
            })
        }
    }

    fun onBoot() {
        syncNow()
        refreshSponsors()
    }

    fun onForeground() {
        scope.launch { runCatching { probeAndLogAuth() } }
        syncNow()
        refreshSponsors()
    }

    /** Surfaces Invalid API key / auth failures in logcat early. */
    private suspend fun probeAndLogAuth() {
        if (!configured) {
            Log.e(TAG, "Supabase not configured (empty SUPABASE_URL / SUPABASE_ANON_KEY)")
            return
        }
        if (!online()) return
        client.probeAuth()
            .onSuccess { Log.i(TAG, "Supabase auth probe OK (${SupabaseConfig.keyFingerprint()})") }
            .onFailure { Log.e(TAG, "Supabase auth probe FAILED: ${it.message}") }
    }

    fun refreshSponsors() {
        scope.launch {
            runCatching { app.sponsorStore.seedBuiltIns() }
            runCatching { app.sponsorStore.deactivateExpired() }
            if (!configured || !online()) return@launch
            val rows = client.listActiveSponsors().getOrNull() ?: return@launch
            runCatching { app.sponsorStore.cacheRemote(rows) }
        }
    }

    fun enqueueFlush() {
        if (!configured) return
        scope.launch { runCatching { publishOwnerPayments() } }
    }

    /** After Owner records a payment: ensure workspace row, then upsert payments. */
    suspend fun syncAfterOwnerCapture() = withContext(Dispatchers.IO) {
        if (!configured) return@withContext
        runCatching { publishOwnerPayments() }
            .onFailure { Log.e(TAG, "syncAfterOwnerCapture failed: ${it.message}", it) }
    }

    fun syncNow() {
        refreshSponsors()
        if (!configured) return
        scope.launch {
            runCatching {
                val settings = app.repository.getSettings()
                if (settings.isStaff) {
                    pullStaffPayments()
                } else if (settings.isOwner) {
                    // Owner isolation: never keep Sales remotes; never pull other devices.
                    app.repository.purgeRemoteReplicasIfOwner()
                    if (!settings.canShareWorkspace || !settings.onboardingComplete) return@runCatching
                    // Always publish/refresh THIS owner workspace so join_code is unique.
                    ensureOwnerWorkspace()
                    publishOwnerPayments()
                    // Retry cloud deletes for Owner tombstones so Staff never sees resurrected rows.
                    replayDeletedPaymentsRemote()
                }
            }.onFailure { Log.e(TAG, "syncNow failed: ${it.message}", it) }
        }
        scope.launch { runCatching { Telemetry.ping(app, client) } }
    }

    /**
     * Ensures public.workspaces has a row for this Owner join_code (normalized uppercase)
     * and stores the returned UUID as workspace_id.
     */
    suspend fun ensureOwnerWorkspace(forceRefresh: Boolean = false): Result<RemoteWorkspace> =
        withContext(Dispatchers.IO) {
        if (!configured) {
            return@withContext Result.failure(
                IllegalStateException("Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties")
            )
        }
        val settings = app.repository.getSettings()
        if (settings.isStaff) {
            return@withContext Result.failure(IllegalStateException("Sales/Staff cannot own a workspace"))
        }
        if (settings.isPersonalAccount) {
            return@withContext Result.failure(PersonalAccountException())
        }
        if (!settings.onboardingComplete) {
            // Account type is not chosen yet — never mint a join code before sign-up finishes.
            return@withContext Result.failure(IllegalStateException("Onboarding not complete"))
        }
        if (!online()) {
            Log.w(TAG, "ensureOwnerWorkspace: ConnectivityManager offline — still attempting")
        }
        var code = JoinCodes.normalize(settings.joinCode ?: "")
        // pending:CODE is a Sales join marker — never upsert that into an Owner workspace.
        if (code.isBlank() ||
            settings.workspaceId.orEmpty().startsWith("pending:", ignoreCase = true)
        ) {
            code = JoinCodes.next()
            app.repository.updateSettings {
                it.copy(joinCode = code, workspaceId = null, deviceRole = DeviceRole.OWNER.name)
            }
        } else if (code != settings.joinCode) {
            app.repository.updateSettings { it.copy(joinCode = code) }
        }
        val existingId = settings.workspaceId?.takeIf { JoinCodes.isRemoteId(it) }
        if (!forceRefresh && existingId != null) {
            // Idempotent upsert for THIS owner join_code only (must not adopt another device's row
            // unless the join_code already belongs to this owner binding).
            val refreshed = client.upsertWorkspace(code)
            if (refreshed.isSuccess) {
                val ws = refreshed.getOrThrow()
                persistOwnerWorkspace(ws)
                return@withContext refreshed
            }
            Log.w(TAG, "Owner workspace UUID kept locally; cloud upsert failed for $code")
            return@withContext Result.success(RemoteWorkspace(existingId, code))
        }
        val upserted = retry(5) { client.upsertWorkspace(code) }
        upserted.onSuccess {
            persistOwnerWorkspace(it)
            // First cloud bind: push every local payment so Sales joining later sees the full ledger.
            app.repository.markAllLocalNeedsSync()
        }.onFailure { Log.e(TAG, "ensureOwnerWorkspace($code) failed: ${it.message}") }
        return@withContext upserted
        }

    private suspend fun persistOwnerWorkspace(ws: RemoteWorkspace) {
        val previous = app.repository.getSettings().workspaceId
        app.repository.updateSettings {
            // Never flip a Sales device to Owner via workspace persist.
            if (it.isStaff) it else it.copy(
                deviceRole = DeviceRole.OWNER.name,
                workspaceId = ws.id,
                joinCode = JoinCodes.normalize(ws.joinCode)
            )
        }
        val after = app.repository.getSettings()
        if (after.isOwner && (!JoinCodes.isRemoteId(previous) || previous != ws.id)) {
            app.repository.markAllLocalNeedsSync()
        }
    }

    /**
     * Staff join: normalize code, look up public.workspaces, pull public.payments.
     * Always runs on Dispatchers.IO — OkHttp execute() must not run on Main
     * (that threw NetworkOnMainThreadException and was mislabeled "No internet").
     */
    suspend fun join(rawCode: String): Result<RemoteWorkspace> = withContext(Dispatchers.IO) {
        if (!configured) {
            return@withContext Result.failure(
                IllegalStateException("Cloud sync is not configured on this build")
            )
        }
        val code = JoinCodes.normalize(rawCode)
        if (!JoinCodes.isValid(code)) {
            return@withContext Result.failure(IllegalArgumentException("Use a code like TB-A3K9"))
        }
        if (!online()) {
            Log.w(TAG, "Staff join: ConnectivityManager reports offline; still attempting lookup for $code")
        }
        val found = retry(6) { client.findWorkspace(code) }
        if (found.isFailure) {
            val err = found.exceptionOrNull()
            Log.e(TAG, "Staff join failed for $code: ${err?.javaClass?.simpleName}: ${err?.message}", err)
            return@withContext Result.failure(classifyJoinError(code, err))
        }
        val ws = found.getOrThrow()
        app.repository.clearRemoteReplicas()
        val deviceId = app.repository.ensureDeviceId()
        val prior = app.repository.getSettings()
        val displayName = prior.staffName?.trim()?.takeIf { it.isNotEmpty() }
            ?: prior.businessName.trim().takeIf { it.isNotEmpty() }
            ?: "Sales · ${deviceId.takeLast(6)}"
        app.repository.updateSettings {
            it.copy(
                deviceRole = DeviceRole.STAFF.name,
                workspaceId = ws.id,
                joinCode = JoinCodes.normalize(ws.joinCode),
                // Match Owner's default Shop book label on Staff Live payments.
                appMode = com.tapbook.app.data.local.entity.AppMode.SHOP.name,
                onboardingComplete = true,
                smsPermissionExplained = true,
                staffName = displayName
            )
        }
        // Register this Sales device on the Owner workspace member list.
        client.upsertWorkspaceMember(
            workspaceId = ws.id,
            deviceId = deviceId,
            displayName = displayName,
            joinCode = ws.joinCode
        ).onFailure {
            Log.w(TAG, "workspace_members register failed (apply schema.sql?): ${it.message}")
        }
        // Pull immediately so Live payments fills without waiting for the poller.
        var lastPullError: Throwable? = null
        var pulled = false
        for (attempt in 0 until 5) {
            val ok = runCatching { pullStaffPayments() }
                .onFailure {
                    lastPullError = it
                    Log.w(TAG, "Staff pull attempt ${attempt + 1} failed: ${it.message}")
                }
                .isSuccess
            if (ok) {
                pulled = true
                break
            }
            if (attempt < 4) delay(350L * (attempt + 1))
        }
        if (!pulled && lastPullError != null) {
            Log.w(TAG, "Joined $code but payment pull had errors: ${lastPullError?.message}")
        } else {
            Log.i(TAG, "Staff joined $code workspace=${ws.id}; live payments pulled")
        }
        Result.success(ws)
    }

    private fun classifyJoinError(code: String, err: Throwable?): Throwable {
        val kind = err?.javaClass?.simpleName.orEmpty()
        val msg = err?.message.orEmpty().trim().ifBlank {
            // NetworkOnMainThreadException and some IO failures have a null message.
            kind.ifBlank { "unknown error" }
        }
        return when {
            msg.contains("Unknown join code", ignoreCase = true) ||
                msg.contains("not found", ignoreCase = true) ->
                IllegalStateException("Unknown join code: $code")
            msg.contains("HTTP 401") || msg.contains("Invalid API key", ignoreCase = true) ||
                msg.contains("JWT", ignoreCase = true) ->
                IllegalStateException("Permission/auth error talking to Supabase (HTTP 401)")
            msg.contains("HTTP 403") ->
                IllegalStateException("Permission denied by Supabase RLS/grants (HTTP 403)")
            msg.contains("HTTP 404") ->
                IllegalStateException("Supabase table missing (HTTP 404). Apply supabase/schema.sql")
            kind.contains("NetworkOnMainThread", ignoreCase = true) ||
                msg.contains("NetworkOnMainThread", ignoreCase = true) ->
                IllegalStateException("Sync ran on the UI thread; try Join workspace again")
            msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("failed to connect", ignoreCase = true) ||
                msg.contains("SocketTimeout", ignoreCase = true) ||
                msg.contains("timeout", ignoreCase = true) ||
                kind.contains("UnknownHost", ignoreCase = true) ||
                kind.contains("ConnectException", ignoreCase = true) ->
                IllegalStateException(
                    "Could not reach Supabase ($kind). Check Wi‑Fi/mobile data and try again."
                )
            msg.equals("retry", ignoreCase = true) ->
                IllegalStateException("Could not reach Supabase after several attempts. Try again.")
            msg.contains("No internet", ignoreCase = true) ->
                IllegalStateException("Could not reach Supabase. Check Wi‑Fi/mobile data and try again.")
            else -> IllegalStateException(msg.take(160))
        }
    }

    suspend fun flush() = withContext(Dispatchers.IO) { publishOwnerPayments() }

    suspend fun pull() = withContext(Dispatchers.IO) { pullStaffPayments() }

    /** Owner: active Sales members for this workspace. */
    suspend fun listSalesMembers(): Result<List<WorkspaceMember>> = withContext(Dispatchers.IO) {
        if (!configured) {
            return@withContext Result.failure(IllegalStateException("Cloud sync is not configured"))
        }
        val settings = app.repository.getSettings()
        if (!settings.isOwner) {
            return@withContext Result.failure(IllegalStateException("Only Owner can list Sales members"))
        }
        if (settings.isPersonalAccount) return@withContext Result.success(emptyList())
        var workspaceId = settings.workspaceId
        if (!JoinCodes.isRemoteId(workspaceId)) {
            workspaceId = ensureOwnerWorkspace().getOrNull()?.id
        }
        if (!JoinCodes.isRemoteId(workspaceId)) {
            return@withContext Result.success(emptyList())
        }
        client.listActiveWorkspaceMembers(workspaceId!!)
    }

    /** Owner: revoke one Sales device; other members and Owner data stay intact. */
    suspend fun removeSalesMember(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!configured) {
            return@withContext Result.failure(IllegalStateException("Cloud sync is not configured"))
        }
        val settings = app.repository.getSettings()
        if (!settings.isOwner) {
            return@withContext Result.failure(IllegalStateException("Only Owner can remove Sales members"))
        }
        var workspaceId = settings.workspaceId
        if (!JoinCodes.isRemoteId(workspaceId)) {
            workspaceId = ensureOwnerWorkspace().getOrNull()?.id
        }
        if (!JoinCodes.isRemoteId(workspaceId) || deviceId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing workspace or device"))
        }
        client.revokeWorkspaceMember(workspaceId!!, deviceId)
            .onSuccess { Log.i(TAG, "Removed Sales member device=$deviceId from ws=$workspaceId") }
    }

    /** Sales leaving: mark this device's member row revoked so the Owner list drops it (best effort). */
    suspend fun revokeOwnMembership(workspaceId: String) = withContext(Dispatchers.IO) {
        if (!configured || !JoinCodes.isRemoteId(workspaceId)) return@withContext
        runCatching {
            val deviceId = app.repository.ensureDeviceId()
            client.revokeWorkspaceMember(workspaceId, deviceId)
                .onFailure { Log.w(TAG, "revokeOwnMembership failed: ${it.message}") }
        }
    }

    /** Push a note edit from Owner or Staff without creating a duplicate payment row. */
    suspend fun pushPaymentReason(tx: com.tapbook.app.data.local.entity.TransactionEntity) =
        withContext(Dispatchers.IO) {
            if (!configured) return@withContext
            val settings = app.repository.getSettings()
            val workspaceId = settings.workspaceId
            if (!JoinCodes.isRemoteId(workspaceId) || tx.smsHash.isBlank()) return@withContext
            client.patchPaymentReason(workspaceId!!, tx.smsHash, tx.reason)
                .onFailure { Log.e(TAG, "pushPaymentReason failed: ${it.message}") }
        }

    /** Owner delete: remove from Supabase so Staff reconcile drops it and never re-adds it. */
    suspend fun deletePaymentRemote(tx: com.tapbook.app.data.local.entity.TransactionEntity) =
        withContext(Dispatchers.IO) {
            if (!configured) return@withContext
            val settings = app.repository.getSettings()
            if (settings.isStaff || settings.isPersonalAccount) return@withContext
            var workspaceId = settings.workspaceId
            if (!JoinCodes.isRemoteId(workspaceId)) {
                ensureOwnerWorkspace().getOrNull()?.id?.let { workspaceId = it }
            }
            if (!JoinCodes.isRemoteId(workspaceId)) {
                Log.w(TAG, "deletePaymentRemote skipped — no workspace UUID")
                return@withContext
            }
            if (tx.smsHash.isBlank() && tx.remoteId.isNullOrBlank()) {
                Log.w(TAG, "deletePaymentRemote skipped — missing sms_hash/remoteId")
                return@withContext
            }
            retry(4) {
                client.deletePayment(workspaceId!!, tx.smsHash, tx.remoteId)
            }.onFailure { Log.e(TAG, "deletePaymentRemote failed: ${it.message}") }
                .onSuccess { Log.i(TAG, "deletePaymentRemote OK hash=${tx.smsHash}") }
        }

    /** Re-apply Owner delete tombstones to Supabase (covers offline / failed first delete). */
    private suspend fun replayDeletedPaymentsRemote() {
        if (!configured) return
        val settings = app.repository.getSettings()
        if (settings.isStaff || settings.isPersonalAccount) return
        var workspaceId = settings.workspaceId
        if (!JoinCodes.isRemoteId(workspaceId)) {
            workspaceId = ensureOwnerWorkspace().getOrNull()?.id
        }
        if (!JoinCodes.isRemoteId(workspaceId)) return
        val hashes = app.repository.deletedPaymentHashes()
        if (hashes.isEmpty()) return
        hashes.forEach { hash ->
            runCatching { client.deletePayment(workspaceId!!, hash, null) }
                .onFailure { Log.w(TAG, "replay delete hash=$hash: ${it.message}") }
        }
    }

    private suspend fun publishOwnerPayments() {
        if (!configured) return
        flushMutex.withLock {
            if (!online()) {
                Log.w(TAG, "publishOwnerPayments skipped: offline")
                return
            }
            val settings = app.repository.getSettings()
            if (settings.role == DeviceRole.STAFF) return
            if (settings.isPersonalAccount || !settings.onboardingComplete) return
            val ws = ensureOwnerWorkspace().getOrElse {
                Log.e(TAG, "Cannot publish payments — workspace missing: ${it.message}")
                return
            }
            var workspaceId = ws.id
            if (!JoinCodes.isRemoteId(workspaceId)) {
                Log.e(TAG, "Invalid workspace id after ensure: $workspaceId")
                return
            }
            val pending = app.repository.unsyncedLocal()
            Log.d(TAG, "Publishing ${pending.size} payment(s) to workspace $workspaceId (${ws.joinCode})")
            val forceEtb = settings.countryCode.equals("ET", ignoreCase = true)
            pending.forEach { tx ->
                val currency = if (forceEtb) "ETB" else RemoteJson.syncCurrency(tx.currency)
                val name = com.tapbook.app.sms.CounterpartyNames.sanitize(tx.payerName)
                    ?: com.tapbook.app.sms.CounterpartyNames.sanitize(tx.reference)
                val ref = com.tapbook.app.sms.CounterpartyNames.sanitize(tx.reference)
                val note = com.tapbook.app.sms.NoteText.userNote(tx.reason)
                    ?: com.tapbook.app.sms.NoteText.clean(tx.reason, name)
                    ?: ref
                val payload = tx.copy(
                    currency = currency,
                    payerName = name,
                    payerPhone = com.tapbook.app.sms.CounterpartyNames.sanitize(tx.payerPhone),
                    reason = note,
                    reference = ref,
                    direction = if (tx.direction.equals("out", true)) "out" else "in"
                )
                var result = client.upsertPayment(workspaceId, payload)
                if (result.isFailure) {
                    val recovered = ensureOwnerWorkspace(forceRefresh = true).getOrNull()?.id
                    if (JoinCodes.isRemoteId(recovered)) {
                        workspaceId = recovered!!
                        result = client.upsertPayment(workspaceId, payload)
                    }
                }
                if (result.isSuccess) {
                    app.repository.markSynced(tx.id, result.getOrNull() ?: tx.smsHash)
                } else {
                    Log.e(TAG, "Payment not synced id=${tx.id}: ${result.exceptionOrNull()?.message}")
                }
            }
        }
    }

    private suspend fun resolveStaffWorkspace() {
        val settings = app.repository.getSettings()
        if (!settings.isStaff) return
        if (JoinCodes.isRemoteId(settings.workspaceId)) return
        val code = JoinCodes.codeFromPending(settings.workspaceId, settings.joinCode)
        if (code.isBlank()) return
        val ws = retry(6) { client.findWorkspace(code) }.getOrNull() ?: return
        app.repository.updateSettings {
            it.copy(
                workspaceId = ws.id,
                joinCode = JoinCodes.normalize(ws.joinCode),
                deviceRole = DeviceRole.STAFF.name
            )
        }
    }

    private suspend fun pullStaffPayments() {
        if (!configured) return
        pullMutex.withLock {
            if (!online()) {
                Log.w(TAG, "pullStaffPayments: ConnectivityManager offline — still attempting request")
            }
            resolveStaffWorkspace()
            var settings = app.repository.getSettings()
            if (!settings.isStaff) return
            var workspaceId = settings.workspaceId
            if (!JoinCodes.isRemoteId(workspaceId)) {
                resolveStaffWorkspace()
                settings = app.repository.getSettings()
                workspaceId = settings.workspaceId
            }
            if (!JoinCodes.isRemoteId(workspaceId)) {
                // Last chance: resolve from join code even if settings still say pending.
                val code = JoinCodes.codeFromPending(workspaceId, settings.joinCode)
                if (JoinCodes.isValid(code)) {
                    val ws = retry(4) { client.findWorkspace(code) }.getOrNull()
                    if (ws != null) {
                        app.repository.updateSettings {
                            it.copy(
                                workspaceId = ws.id,
                                joinCode = JoinCodes.normalize(ws.joinCode),
                                deviceRole = DeviceRole.STAFF.name
                            )
                        }
                        workspaceId = ws.id
                    }
                }
            }
            if (!JoinCodes.isRemoteId(workspaceId)) {
                Log.w(TAG, "Staff pull: workspace not resolved for ${settings.joinCode}")
                return
            }
            // Owner may have removed this Sales member — stop syncing Live payments.
            val deviceId = app.repository.ensureDeviceId()
            val membership = client.getWorkspaceMember(workspaceId!!, deviceId).getOrNull()
            if (membership != null && !membership.isActive) {
                Log.i(TAG, "Sales membership revoked for device=$deviceId ws=$workspaceId — leaving")
                app.repository.clearRemoteReplicas()
                app.repository.becomeIsolatedOwner()
                return
            }
            if (membership == null || membership.isActive) {
                // Keep member row fresh (also re-activates display for Owner list on re-join).
                val name = settings.staffName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "Sales · ${deviceId.takeLast(6)}"
                client.upsertWorkspaceMember(
                    workspaceId = workspaceId!!,
                    deviceId = deviceId,
                    displayName = name,
                    joinCode = settings.joinCode
                ).onFailure {
                    Log.w(TAG, "workspace_members heartbeat failed: ${it.message}")
                }
            }
            val rows = retry(4) { client.listPayments(workspaceId!!) }.getOrElse {
                Log.e(TAG, "Staff listPayments failed: ${it.message}")
                return
            }
            Log.i(TAG, "Staff pulled ${rows.size} payment(s) for $workspaceId")
            // Dedupe remote payload by sms_hash before merge (newest timestamp wins).
            val unique = LinkedHashMap<String, com.tapbook.app.data.local.entity.TransactionEntity>()
            rows.sortedByDescending { it.timestamp }.forEach { replica ->
                val key = replica.smsHash.ifBlank {
                    "ref:${replica.reference}|${replica.amount}|${replica.direction}|${replica.timestamp}"
                }
                unique.putIfAbsent(key, replica)
            }
            app.repository.replaceRemoteReplicas(
                unique.values.map { it.copy(currency = RemoteJson.syncCurrency(it.currency)) }
            )
        }
    }

    private suspend fun <T> retry(times: Int, block: suspend () -> Result<T>): Result<T> {
        var last: Result<T> = Result.failure(IllegalStateException("retry"))
        repeat(times) { attempt ->
            last = runCatching { block().getOrThrow() }
            if (last.isSuccess) return last
            val err = last.exceptionOrNull()
            Log.w(
                TAG,
                "retry ${attempt + 1}/$times failed: ${err?.javaClass?.simpleName}: ${err?.message}"
            )
            if (attempt < times - 1) delay(400L * (attempt + 1))
        }
        return last
    }

    private fun online(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val TAG = "TapBookSync"
    }
}

/** Returned by [SyncManager.ensureOwnerWorkspace] for Personal accounts (no join code by design). */
class PersonalAccountException : IllegalStateException("Personal account: join codes are disabled")
