package com.tapbook.app.data.repository

import com.tapbook.app.billing.ProofRules
import com.tapbook.app.data.local.TapBookDatabase
import com.tapbook.app.data.local.entity.AppMode
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.DeviceRole
import com.tapbook.app.data.local.entity.NotebookEntryEntity
import com.tapbook.app.data.local.entity.NotebookEntryKind
import com.tapbook.app.data.local.entity.PaymentDeleteTombstoneEntity
import com.tapbook.app.data.local.entity.PaymentProofEntity
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.data.local.entity.TripEntity
import com.tapbook.app.sms.ParsedPayment
import com.tapbook.app.sms.PaymentFingerprint
import com.tapbook.app.sms.UnauthorizedSenders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TapBookRepository(db: TapBookDatabase) {

    private val transactions = db.transactionDao()
    private val trips = db.tripDao()
    private val settingsDao = db.settingsDao()
    private val proofs = db.paymentProofDao()
    private val accounts = db.detectedAccountDao()
    private val notebook = db.notebookDao()
    private val deleteTombstones = db.paymentDeleteTombstoneDao()
    val detectedAccounts = accounts.observeAll()

    val settings: Flow<AppSettingsEntity> = settingsDao.observe().map { it ?: AppSettingsEntity() }
    val allTransactions: Flow<List<TransactionEntity>> = transactions.observeAll()
    val activeTrip: Flow<TripEntity?> = trips.observeActive()
    val allTrips: Flow<List<TripEntity>> = trips.observeAll()
    val notebookEntries: Flow<List<NotebookEntryEntity>> = notebook.observeAll()

    suspend fun ensureSettings(seed: AppSettingsEntity) {
        if (settingsDao.get() == null) {
            settingsDao.upsert(seed)
        }
    }

    suspend fun getSettings(): AppSettingsEntity = settingsDao.get() ?: AppSettingsEntity()

    suspend fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        val current = getSettings()
        settingsDao.upsert(transform(current).copy(id = AppSettingsEntity.ROW_ID))
    }

    /**
     * Owner-only capture. Staff devices never ingest local notifications.
     * Dedupes by hash, bank reference, and amount+channel within 2 minutes.
     */
    suspend fun ensureTrialStart(context: android.content.Context, now: Long = System.currentTimeMillis()) {
        val fromPrefs = com.tapbook.app.billing.TrialClock.read(context)
        val current = getSettings()
        val earliest = listOf(current.trialStartedAt, fromPrefs).filter { it > 0L }.minOrNull() ?: now
        com.tapbook.app.billing.TrialClock.persistEarliest(context, earliest)
        if (current.trialStartedAt <= 0L || current.trialStartedAt > earliest) {
            updateSettings { it.copy(trialStartedAt = earliest) }
        }
    }

    suspend fun recordPayment(parsed: ParsedPayment, rawSms: String, receivedAt: Long): Long {
        val settings = getSettings()
        if (settings.role != DeviceRole.OWNER) return 0
        val cleaned = com.tapbook.app.sms.BalanceRedactor.strip(rawSms).ifBlank { rawSms }
        if (com.tapbook.app.sms.TransactionGuard.isNonTransaction(cleaned)) return 0
        val resolved = resolveTracked(parsed, settings, cleaned)
        if (com.tapbook.app.sms.TransactionGuard.looksLikeFalseHelplineEntry(
                resolved.amount, cleaned, resolved.payerName, resolved.reference
            )
        ) return 0
        if (UnauthorizedSenders.blocked(resolved.senderId, cleaned)) return 0
        rememberDetected(resolved)
        if (!com.tapbook.app.billing.PlanAccess.canRecord(settings)) return 0
        val (dayStart, dayEnd) = com.tapbook.app.util.Formatters.todayBounds(receivedAt)
        val (monthStart, monthEnd) = com.tapbook.app.util.Formatters.monthBounds(receivedAt)
        val todayCount = transactions.countLocalBetween(dayStart, dayEnd)
        val monthCount = transactions.countLocalBetween(monthStart, monthEnd)
        if (!com.tapbook.app.billing.PlanAccess.canAcceptNewTransaction(
                settings, todayCount, monthCount, receivedAt
            )
        ) {
            return 0
        }
        if (!settings.tracks(resolved.channel.id)) return 0
        if (!settings.tracksAccount(resolved.channel.id, resolved.accountSuffix, cleaned)) return 0
        val hash = PaymentFingerprint.of(resolved, cleaned, receivedAt)
        if (transactions.countByHash(hash) > 0) return 0
        val name = com.tapbook.app.sms.CounterpartyNames.sanitize(resolved.payerName)
            ?: com.tapbook.app.sms.CounterpartyNames.sanitize(resolved.reference)
        val ref = com.tapbook.app.sms.CounterpartyNames.sanitize(resolved.reference)
        // Owner deleted this payment — never resurrect via SMS/notification re-scan.
        if (isOwnerDeleted(
                smsHash = hash,
                reference = ref,
                amount = resolved.amount,
                timestamp = receivedAt,
                channelId = resolved.channel.id,
                direction = resolved.direction.id
            )
        ) {
            return 0
        }
        if (!ref.isNullOrEmpty() && transactions.countByReference(ref, resolved.amount) > 0) return 0
        // Same amount+channel+direction in the time window → SMS and notification of one payment.
        val window = PaymentFingerprint.WINDOW_MS
        if (transactions.countNear(
                resolved.amount,
                resolved.channel.id,
                resolved.direction.id,
                receivedAt - window,
                receivedAt + window
            ) > 0
        ) {
            return 0
        }
        val active = if (settings.mode == AppMode.TAXI) trips.getActive() else null
        val note = com.tapbook.app.sms.NoteText.clean(resolved.reason, name) ?: ref
        val transferPeer = resolved.transferPeer.orEmpty()
        val isTransfer = resolved.isTransfer
        val displayName = if (isTransfer) {
            com.tapbook.app.sms.TransferDetector.displayLabel(resolved.transferPeer)
        } else {
            name
        }
        val entity = TransactionEntity(
            timestamp = receivedAt,
            amount = resolved.amount,
            currency = ledgerCurrency(resolved.currency, settings),
            payerName = displayName,
            payerPhone = com.tapbook.app.sms.CounterpartyNames.sanitize(resolved.payerPhone),
            senderId = resolved.senderId,
            channelId = resolved.channel.id,
            reason = note,
            reference = ref,
            tripId = if (isTransfer) null else active?.id,
            mode = settings.appMode,
            rawSms = cleaned,
            smsHash = hash,
            source = TransactionEntity.SOURCE_LOCAL,
            direction = resolved.direction.id,
            accountSuffix = resolved.accountSuffix.orEmpty(),
            txKind = if (isTransfer) {
                com.tapbook.app.sms.TransactionKind.TRANSFER.id
            } else {
                com.tapbook.app.sms.TransactionKind.NORMAL.id
            },
            transferPeer = transferPeer
        )
        val inserted = transactions.insert(entity)
        if (inserted > 0) {
            if (isTransfer) {
                val saved = transactions.getByHash(hash) ?: entity.copy(id = inserted)
                linkTransferPair(saved, receivedAt)
            } else if (active != null && resolved.direction.isIn) {
                trips.update(
                    active.copy(
                        passengerCount = active.passengerCount + 1,
                        totalAmount = active.totalAmount + resolved.amount,
                        currency = entity.currency
                    )
                )
            }
        }
        return inserted
    }

    /**
     * Pair opposite-direction transfer legs (same amount, different channel, ±10 min)
     * under one [transferGroupId] so statements treat them as one movement.
     */
    private suspend fun linkTransferPair(fresh: TransactionEntity, at: Long) {
        val window = 10L * 60 * 1000
        val candidates = transactions.listNearAmount(
            amount = fresh.amount,
            fromInclusive = at - window,
            toInclusive = at + window,
            center = at,
            source = TransactionEntity.SOURCE_LOCAL
        )
        val peer = candidates.firstOrNull { other ->
            other.id != fresh.id &&
                other.channelId != fresh.channelId &&
                other.isCashIn != fresh.isCashIn &&
                (other.isTransfer || other.direction != fresh.direction)
        } ?: return
        val groupId = peer.transferGroupId
            ?: fresh.transferGroupId
            ?: java.util.UUID.randomUUID().toString()
        val peerLabelForFresh = fresh.transferPeer.ifBlank {
            com.tapbook.app.sms.PaymentChannel.fromId(peer.channelId).ledgerLabel
        }
        val peerLabelForOther = peer.transferPeer.ifBlank {
            com.tapbook.app.sms.PaymentChannel.fromId(fresh.channelId).ledgerLabel
        }
        transactions.updateTransferLink(
            fresh.id,
            groupId,
            com.tapbook.app.sms.TransactionKind.TRANSFER.id,
            peerLabelForFresh
        )
        transactions.updateTransferLink(
            peer.id,
            groupId,
            com.tapbook.app.sms.TransactionKind.TRANSFER.id,
            peerLabelForOther
        )
    }

    /**
     * Staff Live payments merge: upsert by sms_hash / reference, collapse duplicates,
     * then drop remote rows that Owner deleted from Supabase.
     */
    suspend fun replaceRemoteReplicas(rows: List<TransactionEntity>) {
        val keepHashes = mutableSetOf<String>()
        rows.forEach { row ->
            val id = upsertRemoteReplica(row)
            val hash = row.smsHash.trim()
            if (hash.isNotBlank()) keepHashes.add(hash)
            if (id > 0L) {
                transactions.getById(id)?.smsHash?.trim()?.takeIf { it.isNotBlank() }?.let { keepHashes.add(it) }
            }
        }
        // Also keep hashes of rows we merged via reference match.
        transactions.listRemote().forEach { local ->
            val hash = local.smsHash.trim()
            if (hash.isNotBlank() && rows.any { samePaymentIdentity(it, local) }) {
                keepHashes.add(hash)
            }
        }
        if (keepHashes.isEmpty()) {
            transactions.deleteRemote()
        } else {
            transactions.deleteRemoteNotIn(keepHashes.toList())
        }
        purgeDuplicateRemotes()
    }

    suspend fun upsertRemoteReplica(entity: TransactionEntity): Long {
        if (com.tapbook.app.sms.TransactionGuard.looksLikeFalseHelplineEntry(
                entity.amount, entity.rawSms, entity.payerName, entity.reference
            )
        ) return 0
        if (UnauthorizedSenders.blocked(entity.senderId, entity.rawSms)) return 0
        val name = com.tapbook.app.sms.CounterpartyNames.sanitize(entity.payerName)
            ?: com.tapbook.app.sms.CounterpartyNames.sanitize(entity.reference)
        val ref = com.tapbook.app.sms.CounterpartyNames.sanitize(entity.reference)
        // If this device previously deleted the payment as Owner, never re-add a replica.
        if (isOwnerDeleted(
                smsHash = entity.smsHash,
                reference = ref,
                amount = entity.amount,
                timestamp = entity.timestamp,
                channelId = entity.channelId,
                direction = entity.direction
            )
        ) {
            return 0
        }
        val incomingNote = com.tapbook.app.sms.NoteText.userNote(entity.reason)
            ?: com.tapbook.app.sms.NoteText.clean(entity.reason, name)
            ?: ref
        val currency = ledgerCurrency(entity.currency, getSettings())
        val suffix = com.tapbook.app.sms.AccountDigits.normalize(entity.accountSuffix)
        val direction = when {
            entity.direction.equals("out", ignoreCase = true) -> "out"
            else -> "in"
        }
        val hash = entity.smsHash.trim()
        var existing = if (hash.isNotBlank()) transactions.getByHash(hash) else null
        if (existing == null && !ref.isNullOrEmpty()) {
            existing = transactions.listByReference(ref, entity.amount)
                .firstOrNull { it.source == TransactionEntity.SOURCE_REMOTE }
        }
        // Staff devices must never keep a local row that blocks the Owner replica.
        if (existing != null && existing.source != TransactionEntity.SOURCE_REMOTE) {
            transactions.deleteById(existing.id)
            existing = null
        }
        if (existing != null) {
            val mergedNote = preferNote(existing.reason, incomingNote, ref)
            transactions.updateRemoteByHash(
                smsHash = existing.smsHash,
                timestamp = entity.timestamp.takeIf { it > 0L } ?: existing.timestamp,
                amount = entity.amount,
                currency = currency,
                payerName = name ?: existing.payerName,
                payerPhone = com.tapbook.app.sms.CounterpartyNames.sanitize(entity.payerPhone)
                    ?: existing.payerPhone,
                senderId = entity.senderId.ifBlank { existing.senderId },
                channelId = entity.channelId.ifBlank { existing.channelId }.ifBlank { "bank" },
                reason = mergedNote,
                reference = ref ?: existing.reference,
                remoteId = entity.remoteId ?: existing.remoteId,
                direction = direction,
                accountSuffix = suffix.ifBlank { existing.accountSuffix },
                mode = entity.mode.ifBlank { existing.mode }.ifBlank { "SHOP" }
            )
            // Collapse any other remotes with the same reference/hash.
            if (!ref.isNullOrEmpty()) {
                transactions.listByReference(ref, entity.amount)
                    .filter { it.source == TransactionEntity.SOURCE_REMOTE && it.id != existing.id }
                    .forEach { transactions.deleteById(it.id) }
            }
            val mergedHash = hash.ifBlank { existing.smsHash }
            if (mergedHash.isNotBlank() && mergedHash != existing.smsHash) {
                // Keep single row under the canonical cloud hash when possible.
                transactions.getByHash(mergedHash)?.let { other ->
                    if (other.id != existing.id && other.source == TransactionEntity.SOURCE_REMOTE) {
                        transactions.deleteById(other.id)
                    }
                }
            }
            return existing.id
        }
        if (hash.isBlank() && !ref.isNullOrEmpty() &&
            transactions.countByReference(ref, entity.amount) > 0
        ) {
            return 0
        }
        return transactions.insert(
            entity.copy(
                id = 0,
                source = TransactionEntity.SOURCE_REMOTE,
                tripId = null,
                rawSms = "",
                currency = currency,
                payerName = name,
                payerPhone = com.tapbook.app.sms.CounterpartyNames.sanitize(entity.payerPhone),
                reason = incomingNote,
                reference = ref,
                direction = direction,
                accountSuffix = suffix,
                smsHash = hash.ifBlank {
                    "remote-${ref ?: "row"}-${entity.amount}-${entity.timestamp}"
                }
            )
        )
    }

    private fun samePaymentIdentity(a: TransactionEntity, b: TransactionEntity): Boolean {
        if (a.smsHash.isNotBlank() && a.smsHash == b.smsHash) return true
        val refA = a.reference?.trim().orEmpty()
        val refB = b.reference?.trim().orEmpty()
        if (refA.length >= 5 && refA.equals(refB, ignoreCase = true) &&
            kotlin.math.abs(a.amount - b.amount) < 0.001
        ) {
            return true
        }
        return false
    }

    private fun preferNote(local: String?, incoming: String?, ref: String?): String? {
        val localNote = com.tapbook.app.sms.NoteText.userNote(local)
        val remoteNote = com.tapbook.app.sms.NoteText.userNote(incoming)
        if (!remoteNote.isNullOrBlank() && remoteNote != ref) return remoteNote
        if (!localNote.isNullOrBlank() && localNote != ref) return localNote
        return remoteNote ?: localNote ?: ref
    }

    private suspend fun purgeDuplicateRemotes() {
        val seen = HashSet<String>()
        transactions.listRemote().sortedBy { it.id }.forEach { tx ->
            val key = when {
                tx.smsHash.isNotBlank() -> "h:${tx.smsHash}"
                !tx.reference.isNullOrBlank() ->
                    "r:${tx.reference!!.trim().uppercase()}|${"%.2f".format(tx.amount)}"
                else -> "t:${tx.timestamp}|${tx.amount}|${tx.direction}|${tx.channelId}"
            }
            if (!seen.add(key)) {
                transactions.deleteById(tx.id)
            }
        }
    }

    suspend fun clearRemoteReplicas() {
        transactions.deleteRemote()
    }

    suspend fun hasRemoteReplicas(): Boolean = transactions.listRemote().isNotEmpty()

    /**
     * Owner isolation: drop any Sales/Staff remote replicas and mint a brand-new
     * join_code / workspace binding so this device cannot keep publishing into
     * (or displaying) another Owner's workspace after a role switch.
     * Personal accounts get no join code at all (null).
     */
    suspend fun becomeIsolatedOwner(): String? {
        clearRemoteReplicas()
        val code = if (getSettings().isPersonalAccount) null else com.tapbook.app.sync.JoinCodes.next()
        updateSettings {
            it.copy(
                deviceRole = DeviceRole.OWNER.name,
                workspaceId = null,
                joinCode = code,
                staffName = null
            )
        }
        return code
    }

    /** Defense-in-depth: Owners must never keep pulled Live-payment replicas locally. */
    suspend fun purgeRemoteReplicasIfOwner() {
        if (!getSettings().isOwner) return
        clearRemoteReplicas()
    }

    suspend fun hasProof(ref: String?, imageSha: String?): Boolean {
        if (ProofRules.isAcceptableRef(ref) &&
            proofs.countByKey(PaymentProofEntity.refKey(ProofRules.normalizeRef(ref))) > 0
        ) {
            return true
        }
        if (!imageSha.isNullOrBlank() &&
            proofs.countByKey(PaymentProofEntity.hashKey(imageSha)) > 0
        ) {
            return true
        }
        return false
    }

    suspend fun startTrip(currency: String): Long {
        if (getSettings().isStaff) return -1
        // Close any leftover active trip into Daily history before opening a fresh one.
        trips.getActive()?.let { finalizeTrip(it) }
        return trips.insert(
            TripEntity(
                startedAt = System.currentTimeMillis(),
                currency = currency,
                passengerCount = 0,
                totalAmount = 0.0,
                isActive = true
            )
        )
    }

    suspend fun endTrip(): TripEntity? {
        if (getSettings().isStaff) return null
        val active = trips.getActive() ?: return null
        return finalizeTrip(active)
    }

    /**
     * Finalize an active trip from its payment rows so passenger count / totals
     * land cleanly in Daily (and then Weekly) history.
     */
    private suspend fun finalizeTrip(active: TripEntity): TripEntity {
        val payments = transactions.listForTrip(active.id)
            .filter { it.source == TransactionEntity.SOURCE_LOCAL }
        val cashIn = payments.filter { it.isCashIn }
        val closed = active.copy(
            isActive = false,
            endedAt = System.currentTimeMillis(),
            passengerCount = cashIn.size,
            totalAmount = cashIn.sumOf { it.amount },
            currency = cashIn.firstOrNull()?.currency
                ?: payments.firstOrNull()?.currency
                ?: active.currency
        )
        trips.update(closed)
        return closed
    }

    suspend fun getTransaction(id: Long): TransactionEntity? = transactions.getById(id)

    /** Owner and Staff may edit notes; literal "null" is never stored. */
    suspend fun updateReason(id: Long, reason: String?): TransactionEntity? {
        val note = com.tapbook.app.sms.NoteText.userNote(reason)
        transactions.updateReason(id, note)
        transactions.markNeedsSyncAny(id)
        return transactions.getById(id)
    }

    /** Owner-only local delete. Caller must also remove the Supabase payments row. */
    suspend fun deleteTransaction(id: Long): TransactionEntity? {
        if (getSettings().isStaff) return null
        val tx = transactions.getById(id) ?: return null
        // Tombstone first so inbox scans / sync cannot resurrect during/after delete.
        deleteTombstones.upsert(PaymentDeleteTombstoneEntity.fromTransaction(tx))
        transactions.deleteById(id)
        // Keep the live trip counters aligned with remaining rows.
        val tripId = tx.tripId
        if (tripId != null) {
            trips.getActive()?.takeIf { it.id == tripId }?.let { active ->
                val payments = transactions.listForTrip(tripId)
                    .filter { it.source == TransactionEntity.SOURCE_LOCAL && it.isCashIn }
                trips.update(
                    active.copy(
                        passengerCount = payments.size,
                        totalAmount = payments.sumOf { it.amount }
                    )
                )
            }
        }
        return tx
    }

    private suspend fun isOwnerDeleted(
        smsHash: String?,
        reference: String?,
        amount: Double,
        timestamp: Long,
        channelId: String,
        direction: String
    ): Boolean {
        val hash = smsHash?.trim().orEmpty()
        if (hash.isNotBlank() && deleteTombstones.countByHash(hash) > 0) return true
        val key = PaymentDeleteTombstoneEntity.keyFor(
            smsHash = hash,
            reference = reference,
            amount = amount,
            timestamp = timestamp,
            channelId = channelId,
            direction = direction
        )
        if (deleteTombstones.countByKey(key) > 0) return true
        val refKey = PaymentDeleteTombstoneEntity.referenceKey(reference, amount)
        return refKey.isNotBlank() && deleteTombstones.countByReferenceKey(refKey) > 0
    }

    /** Hashes Owner deleted locally — used to retry cloud deletes on sync. */
    suspend fun deletedPaymentHashes(limit: Int = 200): List<String> =
        deleteTombstones.listWithHash(limit).map { it.smsHash }.filter { it.isNotBlank() }.distinct()

    suspend fun unsyncedLocal(): List<TransactionEntity> = transactions.unsyncedLocal()

    suspend fun localCountBetween(from: Long, to: Long): Int =
        transactions.countLocalBetween(from, to)

    /** Why a new Owner capture would be blocked right now, if any. */
    suspend fun currentRecordBlock(
        now: Long = System.currentTimeMillis()
    ): com.tapbook.app.billing.PlanAccess.RecordBlock? {
        val settings = getSettings()
        val (dayStart, dayEnd) = com.tapbook.app.util.Formatters.todayBounds(now)
        val (monthStart, monthEnd) = com.tapbook.app.util.Formatters.monthBounds(now)
        return com.tapbook.app.billing.PlanAccess.recordBlock(
            settings,
            transactions.countLocalBetween(dayStart, dayEnd),
            transactions.countLocalBetween(monthStart, monthEnd),
            now
        )
    }

    suspend fun markAllLocalNeedsSync() {
        transactions.markAllLocalNeedsSync()
    }

    /** Drops guessed helpline/PIN/OTP rows that should never have been stored. */
    suspend fun purgeNonTransactions() {
        transactions.listAll().forEach { tx ->
            val reject = com.tapbook.app.sms.TransactionGuard.isNonTransaction(tx.rawSms) ||
                com.tapbook.app.sms.TransactionGuard.looksLikeFalseHelplineEntry(
                    tx.amount, tx.rawSms, tx.payerName, tx.reference
                )
            if (reject) transactions.deleteById(tx.id)
        }
    }

    suspend fun markSynced(id: Long, remoteId: String?) {
        transactions.markSynced(id, remoteId, System.currentTimeMillis())
    }

    suspend fun transactionsBetween(from: Long, to: Long): List<TransactionEntity> =
        transactions.listBetween(from, to)

    suspend fun transactionsForTrip(tripId: Long): List<TransactionEntity> =
        transactions.listForTrip(tripId)

    suspend fun getTrip(id: Long): TripEntity? = trips.getById(id)

    /**
     * Stores a unique receipt ref or SHA-256 image hash. Returns false for empty,
     * short, fake, or already-used proofs so a plan cannot be unlocked twice.
     */
    suspend fun rememberProof(planId: String, channelId: String, ref: String?, imageSha: String?): Boolean {
        val keys = buildList {
            if (ProofRules.isAcceptableRef(ref)) {
                add(PaymentProofEntity.refKey(ProofRules.normalizeRef(ref)))
            }
            if (!imageSha.isNullOrBlank()) {
                add(PaymentProofEntity.hashKey(imageSha))
            }
        }
        if (keys.isEmpty()) return false
        keys.forEach { key ->
            if (proofs.countByKey(key) > 0) return false
        }
        val now = System.currentTimeMillis()
        keys.forEach { key ->
            val inserted = proofs.insert(
                PaymentProofEntity(
                    kind = if (key.startsWith("hash:")) "image" else "ref",
                    proofKey = key,
                    planId = planId,
                    channelId = channelId,
                    createdAt = now
                )
            )
            if (inserted <= 0) return false
        }
        return true
    }

    suspend fun rememberRejected(ref: String?, imageSha: String?) {
        val now = System.currentTimeMillis()
        val keys = buildList {
            if (ProofRules.isAcceptableRef(ref)) {
                add(PaymentProofEntity.refKey(ProofRules.normalizeRef(ref)))
            }
            if (!imageSha.isNullOrBlank()) {
                add(PaymentProofEntity.hashKey(imageSha))
            }
        }
        keys.forEach { key ->
            if (proofs.countByKey(key) == 0) {
                proofs.insert(
                    PaymentProofEntity(
                        kind = "rejected",
                        proofKey = key,
                        planId = "rejected",
                        channelId = "rejected",
                        createdAt = now
                    )
                )
            }
        }
    }

    suspend fun rememberDetected(parsed: ParsedPayment) {
        val digits = com.tapbook.app.sms.AccountDigits
        val suffix = digits.normalize(parsed.accountSuffix.orEmpty())
        if (!digits.isRealSuffix(suffix)) return
        val label = parsed.channel.displayName
        val now = System.currentTimeMillis()
        val inserted = accounts.insert(
            com.tapbook.app.data.local.entity.DetectedAccountEntity(
                channelId = parsed.channel.id,
                suffix = suffix,
                label = label,
                lastSeenAt = now,
                manual = false
            )
        )
        if (inserted <= 0) {
            accounts.touch(parsed.channel.id, suffix, label, now)
        }
    }

    suspend fun addManualAccount(channelId: String, suffix: String, label: String): Boolean {
        val digits = com.tapbook.app.sms.AccountDigits
        val tail = digits.normalize(suffix)
        if (!digits.isRealSuffix(tail)) return false
        val now = System.currentTimeMillis()
        val name = label.trim().ifBlank { com.tapbook.app.sms.PaymentChannel.fromId(channelId).displayName }
        val inserted = accounts.insert(
            com.tapbook.app.data.local.entity.DetectedAccountEntity(
                channelId = channelId,
                suffix = tail,
                label = name,
                lastSeenAt = now,
                manual = true
            )
        )
        if (inserted <= 0) {
            accounts.markManual(channelId, tail, name, now)
        }
        val key = digits.key(channelId, tail)
        updateSettings { current ->
            val keys = digits.decodeKeys(current.trackedAccountKeys).toMutableSet()
            keys.add(key)
            current.copy(trackedAccountKeys = digits.encodeKeys(keys))
        }
        return true
    }

    suspend fun purgePlaceholderAccounts() {
        accounts.listAll().forEach { row ->
            if (!row.manual && com.tapbook.app.sms.AccountDigits.isPlaceholder(row.suffix, row.label)) {
                accounts.deleteById(row.id)
            }
        }
    }

    suspend fun purgeRemainingBalances() {
        transactions.listAll().forEach { tx ->
            if (tx.source == TransactionEntity.SOURCE_LOCAL &&
                tx.rawSms.isNotBlank() &&
                com.tapbook.app.sms.BalanceRedactor.looksLikeAccountBalance(tx.rawSms)
            ) {
                val parsed = com.tapbook.app.sms.SmsParser.parse(tx.senderId, tx.rawSms)
                if (parsed != null && kotlin.math.abs(parsed.amount - tx.amount) > 0.009) {
                    transactions.deleteById(tx.id)
                    return@forEach
                }
            }
            val cleanedSms = com.tapbook.app.sms.BalanceRedactor.strip(tx.rawSms)
            val cleanedReason = com.tapbook.app.sms.NoteText.clean(tx.reason, tx.payerName)
            if (cleanedSms != tx.rawSms || cleanedReason != tx.reason) {
                transactions.updateRawAndReason(
                    tx.id,
                    if (tx.source == TransactionEntity.SOURCE_REMOTE) "" else cleanedSms,
                    cleanedReason
                )
            }
        }
    }

    private fun resolveTracked(
        parsed: ParsedPayment,
        settings: AppSettingsEntity,
        body: String
    ): ParsedPayment {
        val digits = com.tapbook.app.sms.AccountDigits
        // Owner-account digits only (skip counterparty mobile tails).
        val candidates = buildList {
            parsed.accountSuffix?.let { add(it) }
            addAll(digits.extractAll(body, phone = null, ownerOnly = true))
        }.map { digits.normalize(it) }.filter { digits.isRealSuffix(it) }.distinct()
        val suffix = candidates.maxByOrNull { it.length }
        var channel = parsed.channel
        // Keep the parser's monitored rail when it is already ticked — never remap a
        // tracked Telebirr credit to Amhara/BOA just because that bank is named in the SMS.
        val alreadyTracked = settings.tracks(channel.id) &&
            channel != com.tapbook.app.sms.PaymentChannel.GENERIC_BANK &&
            channel != com.tapbook.app.sms.PaymentChannel.OTHER_ET
        if (!alreadyTracked) {
            val detected = com.tapbook.app.sms.PaymentChannel.detect(parsed.senderId, body)
            if (detected != com.tapbook.app.sms.PaymentChannel.GENERIC_BANK &&
                settings.tracks(detected.id)
            ) {
                channel = detected
            }
            val tracked = settings.tracks(channel.id)
            val generic = channel == com.tapbook.app.sms.PaymentChannel.GENERIC_BANK ||
                channel == com.tapbook.app.sms.PaymentChannel.OTHER_ET
            if (!tracked || generic) {
                val keys = digits.decodeKeys(settings.trackedAccountKeys)
                val bySuffix = keys.firstOrNull { key ->
                    settings.tracks(key.substringBefore(':')) &&
                        (
                            candidates.any { digits.sameTail(key.substringAfter(':'), it) } ||
                                digits.bodyMatches(body, key.substringAfter(':'))
                            )
                }
                if (bySuffix != null) {
                    channel = com.tapbook.app.sms.PaymentChannel.fromId(bySuffix.substringBefore(':'))
                } else {
                    val hay = "${parsed.senderId} $body".lowercase()
                    com.tapbook.app.sms.PaymentChannel.ethiopianDropdown()
                        .filter { settings.tracks(it.id) }
                        .mapNotNull { ch ->
                            val hit = (ch.senderHints + ch.bodyHints)
                                .filter { hint -> hay.contains(hint) }
                                .maxOfOrNull { it.length } ?: 0
                            if (hit > 0) ch to hit else null
                        }
                        .maxByOrNull { it.second }
                        ?.let { channel = it.first }
                }
            }
        }
        // Only remap suffix when an explicit digit filter is enabled for this bank.
        val matchedTail = if (!digits.hasDigitFilter(settings.trackedAccountKeys, channel.id)) {
            suffix
        } else {
            val forChannel = digits.decodeKeys(settings.trackedAccountKeys)
                .filter { it.substringBefore(':') == channel.id }
                .map { it.substringAfter(':') }
            forChannel.firstOrNull { want ->
                candidates.any { digits.sameTail(want, it) } || digits.bodyMatches(body, want)
            } ?: suffix
        }
        return parsed.copy(channel = channel, accountSuffix = matchedTail)
    }

    private fun ledgerCurrency(raw: String, settings: AppSettingsEntity): String {
        val code = raw.trim().uppercase()
        if (settings.countryCode.equals("ET", ignoreCase = true)) return "ETB"
        return when (code) {
            "", "BR", "BIRR", "ብር" -> "ETB"
            else -> code
        }
    }

    suspend fun ensureDeviceId(): String {
        val current = getSettings().deviceId
        if (current.isNotBlank()) return current
        val id = java.util.UUID.randomUUID().toString()
        updateSettings { it.copy(deviceId = id) }
        return id
    }

    suspend fun addNotebookEntry(
        kind: NotebookEntryKind,
        partyName: String,
        productType: String,
        quantity: Double,
        amount: Double,
        note: String
    ): Long {
        if (getSettings().isStaff) return -1
        if (amount <= 0.0 && quantity <= 0.0 && partyName.isBlank() && productType.isBlank() && note.isBlank()) {
            return -1
        }
        val settings = getSettings()
        return notebook.insert(
            NotebookEntryEntity(
                kind = kind.name,
                partyName = partyName.trim(),
                productType = productType.trim(),
                quantity = quantity.coerceAtLeast(0.0),
                amount = amount.coerceAtLeast(0.0),
                currency = settings.currency.ifBlank { "ETB" },
                note = note.trim()
            )
        )
    }

    suspend fun deleteNotebookEntry(id: Long) {
        if (getSettings().isStaff) return
        notebook.deleteById(id)
    }
}
