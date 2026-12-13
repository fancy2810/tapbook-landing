package com.tapbook.app.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tapbook.app.TapBookApp
import com.tapbook.app.billing.CheckoutIntent
import com.tapbook.app.billing.PaymentReceiverConfig
import com.tapbook.app.billing.Plan
import com.tapbook.app.billing.PlanAccess
import com.tapbook.app.billing.ProofRules
import com.tapbook.app.billing.ReceiptVerifier
import com.tapbook.app.data.local.entity.AccountType
import com.tapbook.app.data.local.entity.AppMode
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.NotebookEntryEntity
import com.tapbook.app.data.local.entity.NotebookEntryKind
import com.tapbook.app.notebook.NotebookReport
import com.tapbook.app.data.local.entity.DetectedAccountEntity
import com.tapbook.app.data.local.entity.DeviceRole
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.data.local.entity.TripEntity
import com.tapbook.app.localization.AppCountry
import com.tapbook.app.localization.RegionDetector
import com.tapbook.app.localization.UiCopy
import com.tapbook.app.pdf.FinancialReport
import com.tapbook.app.pdf.FinancialReportLabels
import com.tapbook.app.pdf.FinancialReportPdf
import com.tapbook.app.pdf.FinancialSummary
import com.tapbook.app.pdf.StatementPdfGenerator
import com.tapbook.app.pdf.StatementReport
import com.tapbook.app.sms.PaymentChannel
import com.tapbook.app.sms.TrackedChannels
import com.tapbook.app.sms.UnauthorizedSenders
import com.tapbook.app.sponsor.SponsorConfig
import com.tapbook.app.sponsor.SponsorSlide
import com.tapbook.app.sync.JoinCodes
import com.tapbook.app.sync.WorkspaceMember
import com.tapbook.app.update.AppUpdateChecker
import com.tapbook.app.update.AppUpdateInfo
import com.tapbook.app.ui.billing.BillingCycle
import com.tapbook.app.ui.billing.PlanTier
import com.tapbook.app.ui.billing.SubscriptionStore
import com.tapbook.app.ui.export.ExportLabels
import com.tapbook.app.ui.export.ExportMath
import com.tapbook.app.ui.export.ExportOptions
import com.tapbook.app.ui.export.ExportPeriodPreset
import com.tapbook.app.ui.export.ReportFormat
import com.tapbook.app.ui.navigation.PeriodFilter
import com.tapbook.app.ui.navigation.ReportKind
import com.tapbook.app.ui.navigation.Screen
import com.tapbook.app.ui.onboarding.AccountTypeLabels
import com.tapbook.app.util.Formatters
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TapBookApp
    private val repo = app.repository

    val settings: StateFlow<AppSettingsEntity> = repo.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettingsEntity()
    )

    val transactions: StateFlow<List<TransactionEntity>> = repo.allTransactions.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    val activeTrip: StateFlow<TripEntity?> = repo.activeTrip.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null
    )

    val screen = MutableStateFlow(Screen.ONBOARDING)
    val onboardingStep = MutableStateFlow(0)
    val checkout = MutableStateFlow<CheckoutIntent?>(null)
    val proofRefInput = MutableStateFlow("")
    val paidAmountInput = MutableStateFlow("")
    val receiverOnReceipt = MutableStateFlow("")
    val pendingReceiptHash = MutableStateFlow<String?>(null)
    val pendingReceiptTakenAt = MutableStateFlow<Long?>(null)
    val pendingReceiptScan = MutableStateFlow(com.tapbook.app.billing.ReceiptScan.Fields())
    val receiptPreview = MutableStateFlow<Uri?>(null)
    val joinCodeInput = MutableStateFlow("")
    val selectedRole = MutableStateFlow(DeviceRole.OWNER)
    /** Owner sign-up choice; null until the user picks Personal or Corporate. */
    val selectedAccountType = MutableStateFlow<AccountType?>(null)
    val period = MutableStateFlow(PeriodFilter.DAILY)
    val periodOrigin = MutableStateFlow(System.currentTimeMillis())
    val dateQuery = MutableStateFlow("")
    val showCashIn = MutableStateFlow(true)
    val showCashOut = MutableStateFlow(true)
    val sortAscending = MutableStateFlow(false)
    val showKeywordSearch = MutableStateFlow(false)
    val businessNameInput = MutableStateFlow("")
    val businessAddressInput = MutableStateFlow("")
    val salesMembers = MutableStateFlow<List<WorkspaceMember>>(emptyList())
    val detectedAccounts: StateFlow<List<DetectedAccountEntity>> = repo.detectedAccounts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )
    val notebookEntries: StateFlow<List<NotebookEntryEntity>> = repo.notebookEntries.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )
    val sponsorSlides: StateFlow<List<SponsorSlide>> = app.sponsorStore.slides.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SponsorConfig.defaults
    )

    private val events = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents = events.receiveAsFlow()

    val homeState: StateFlow<HomeState> = combine(
        combine(settings, transactions, activeTrip) { s, txs, trip -> Triple(s, txs, trip) },
        combine(period, periodOrigin, showCashIn, showCashOut) { p, o, i, out -> Quad(p, o, i, out) },
        combine(dateQuery, sortAscending) { q, asc -> q to asc }
    ) { triple, quad, search ->
        val (s, txs, trip) = triple
        val (p, origin, wantIn, wantOut) = quad
        val (query, asc) = search
        val allowed = txs.filter { tx ->
            !UnauthorizedSenders.blocked(tx.senderId, tx.rawSms) &&
                !com.tapbook.app.sms.TransactionGuard.looksLikeFalseHelplineEntry(
                    tx.amount, tx.rawSms, tx.payerName, tx.reference
                ) &&
                if (s.isStaff) {
                    // Sales/Staff Live payments: only remote rows for the joined Owner workspace.
                    tx.source == TransactionEntity.SOURCE_REMOTE
                } else {
                    // Owner: only this device's own captures — never leftover Sales remotes.
                    tx.source == TransactionEntity.SOURCE_LOCAL &&
                        inCurrentBook(tx, s.mode) &&
                        run {
                            val suffix = tx.accountSuffix.ifBlank {
                                com.tapbook.app.sms.AccountDigits.extract(tx.rawSms, tx.payerPhone)
                            }
                            s.tracksAccount(tx.channelId, suffix, tx.rawSms)
                        }
                }
        }
        val searchBounds = com.tapbook.app.util.DateQuery.parse(query)
        val bounds = searchBounds ?: boundsFor(p, origin)
        val inPeriod = if (bounds == null) allowed else allowed.filter { it.timestamp in bounds.first..bounds.second }
        val searched = if (searchBounds != null || query.isBlank()) inPeriod else inPeriod.filter { matchesKeyword(it, query) }
        val unlocked = PlanAccess.isUnlocked(s)
        // Collapse duplicate identities (hash / reference) so Staff Live never double-counts.
        fun dedupeKey(tx: TransactionEntity): String = when {
            tx.smsHash.isNotBlank() -> "h:${tx.smsHash}"
            !tx.reference.isNullOrBlank() ->
                "r:${tx.reference!!.trim().uppercase()}|${"%.2f".format(tx.amount)}"
            else -> "t:${tx.timestamp}|${tx.amount}|${tx.direction}|${tx.channelId}"
        }
        val uniqueSearched = searched.distinctBy(::dedupeKey)
        val copy = UiCopy.forLanguage(s.languageCode)
        val liveTrip = s.mode == AppMode.TAXI && trip != null && !s.isStaff
        // Live taxi: only this trip's payments, chronological so numbering starts at #1.
        val tripPayments = if (s.mode == AppMode.TAXI && trip != null) {
            allowed.filter { it.tripId == trip.id }
                .distinctBy(::dedupeKey)
                .sortedBy { it.timestamp }
        } else {
            emptyList()
        }
        val periodRows = uniqueSearched.filter { (it.isCashIn && wantIn) || (!it.isCashIn && wantOut) }
            .let { list -> if (asc) list.sortedBy { it.timestamp } else list.sortedByDescending { it.timestamp } }
        val visible = if (liveTrip) {
            tripPayments.filter { (it.isCashIn && wantIn) || (!it.isCashIn && wantOut) }
        } else {
            periodRows
        }
        val totalsSource = if (liveTrip) tripPayments else uniqueSearched
        val cashIn = totalsSource.filter { it.isRevenue }.sumOf { it.amount }
        val cashOut = totalsSource.filter { it.isExpense }.sumOf { it.amount }
        val (dayStart, dayEnd) = Formatters.todayBounds()
        val (monthStart, monthEnd) = Formatters.monthBounds()
        val today = allowed.filter { it.timestamp in dayStart..dayEnd }
        val localRows = txs.filter { it.source == TransactionEntity.SOURCE_LOCAL }
        val todayLocalCount = localRows.count { it.timestamp in dayStart..dayEnd }
        val monthLocalCount = localRows.count { it.timestamp in monthStart..monthEnd }
        val recordBlock = PlanAccess.recordBlock(s, todayLocalCount, monthLocalCount)
        val canShiftForward = !Formatters.wouldPassToday(p, origin, 1)
        HomeState(
            settings = s,
            copy = copy,
            today = today,
            todayTotal = today.filter { it.isRevenue }.sumOf { it.amount } -
                today.filter { it.isExpense }.sumOf { it.amount },
            tripPayments = tripPayments,
            activeTrip = if (s.mode != AppMode.TAXI) null else trip,
            rows = visible,
            cashInTotal = cashIn,
            cashOutTotal = cashOut,
            previousBalance = 0.0,
            period = p,
            periodLabel = when {
                searchBounds != null -> query.trim()
                liveTrip -> copy.tripActive
                else -> Formatters.periodLabel(p, origin)
            },
            showIn = wantIn,
            showOut = wantOut,
            planUnlocked = unlocked,
            recordBlock = recordBlock,
            canExportReports = PlanAccess.canExportReports(s),
            canExportProfessionalReports = PlanAccess.canExportProfessionalReports(s),
            dateQuery = query,
            canShiftForward = canShiftForward
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    init {
        viewModelScope.launch {
            val detected = RegionDetector.detect(app)
            repo.ensureSettings(
                AppSettingsEntity(
                    countryCode = detected.country.code,
                    languageCode = detected.language.code,
                    currency = detected.country.defaultCurrency,
                    trackedChannelIds = TrackedChannels.defaults(detected.country.isEthiopia)
                )
            )
            val current = repo.getSettings()
            if (current.onboardingComplete && current.trackedChannelIds.isBlank()) {
                repo.updateSettings {
                    it.copy(trackedChannelIds = TrackedChannels.defaults(AppCountry.fromCode(it.countryCode).isEthiopia))
                }
            }
            repo.ensureTrialStart(app)
            runCatching { repo.ensureDeviceId() }
            runCatching { repo.purgeNonTransactions() }
            runCatching { repo.purgePlaceholderAccounts() }
            runCatching { repo.purgeRemainingBalances() }
            val ready = repo.getSettings()
            businessNameInput.value = ready.businessName
            businessAddressInput.value = ready.businessAddress
            selectedRole.value = current.role
            screen.value = if (current.onboardingComplete) Screen.HOME else Screen.ONBOARDING
            if (period.value == PeriodFilter.DAILY) {
                periodOrigin.value = System.currentTimeMillis()
            }
            runCatching {
                AppUpdateChecker.check(app)?.let { events.send(UiEvent.UpdateAvailable(it)) }
            }
        }
        viewModelScope.launch {
            var ticks = 0
            while (isActive) {
                delay(1_500)
                ticks++
                val s = repo.getSettings()
                if (s.isStaff) {
                    // Live payments: pull public.payments continuously while Staff is in-app.
                    runCatching { app.syncManager.pull() }
                } else if (s.isOwner) {
                    if (ticks % 2 == 0) {
                        runCatching { com.tapbook.app.notify.SmsInbox.scanRecent(app) }
                    }
                    if (ticks % 4 == 0) {
                        runCatching { app.syncManager.ensureOwnerWorkspace() }
                    }
                    app.syncManager.enqueueFlush()
                }
            }
        }
    }

    fun setMode(mode: AppMode) = viewModelScope.launch {
        if (mode != AppMode.TAXI) {
            repo.endTrip()
        }
        repo.updateSettings { it.copy(appMode = mode.name) }
    }

    fun setCountry(country: AppCountry) = viewModelScope.launch {
        repo.updateSettings {
            val regionIds = TrackedChannels.selectable(country.isEthiopia).map { ch -> ch.id }.toSet()
            val kept = it.trackedIds().filter { id -> id in regionIds }
            it.copy(
                countryCode = country.code,
                currency = country.defaultCurrency,
                trackedChannelIds = TrackedChannels.encode(kept.ifEmpty { regionIds })
            )
        }
    }

    fun setLanguage(code: String) = viewModelScope.launch {
        repo.updateSettings { it.copy(languageCode = code) }
    }

    fun setRole(role: DeviceRole) {
        selectedRole.value = role
        viewModelScope.launch {
            if (role == DeviceRole.STAFF) {
                val prev = repo.getSettings()
                repo.updateSettings { it.copy(deviceRole = DeviceRole.STAFF.name) }
                // An Owner's saved joinCode is its own workspace — never auto-join that as Sales.
                val code = JoinCodes.normalize(
                    joinCodeInput.value.ifBlank { if (prev.isStaff) prev.joinCode.orEmpty() else "" }
                )
                if (JoinCodes.isValid(code)) {
                    joinCodeInput.value = code
                    attemptStaffJoin(fromOnboarding = false)
                } else {
                    app.syncManager.syncNow()
                }
            } else {
                // Leaving Sales/Staff (or re-asserting Owner): never keep a joined
                // workspace join_code — that is what caused two "Owners" to share data.
                val prev = repo.getSettings()
                if (prev.isStaff ||
                    prev.workspaceId.orEmpty().startsWith("pending:", ignoreCase = true) ||
                    repo.hasRemoteReplicas()
                ) {
                    repo.becomeIsolatedOwner()
                } else {
                    repo.updateSettings { it.copy(deviceRole = DeviceRole.OWNER.name) }
                    repo.purgeRemoteReplicasIfOwner()
                }
                runCatching { app.syncManager.ensureOwnerWorkspace() }
                app.syncManager.syncNow()
            }
        }
    }

    fun toggleAccountKey(channelId: String, suffix: String, enabled: Boolean) = viewModelScope.launch {
        if (repo.getSettings().isStaff) return@launch
        repo.updateSettings { current ->
            val keys = com.tapbook.app.sms.AccountDigits.decodeKeys(current.trackedAccountKeys).toMutableSet()
            val key = com.tapbook.app.sms.AccountDigits.key(channelId, suffix)
            if (enabled) keys.add(key) else keys.remove(key)
            current.copy(trackedAccountKeys = com.tapbook.app.sms.AccountDigits.encodeKeys(keys))
        }
    }

    fun setBusinessName(value: String) {
        businessNameInput.value = value
    }

    fun setBusinessAddress(value: String) {
        businessAddressInput.value = value
    }

    fun saveBusinessProfile() = viewModelScope.launch {
        repo.updateSettings {
            it.copy(
                businessName = businessNameInput.value.trim(),
                businessAddress = businessAddressInput.value.trim()
            )
        }
    }

    fun setSortAscending(value: Boolean) {
        sortAscending.value = value
    }

    fun revealKeywordSearch() {
        showKeywordSearch.value = true
        period.value = PeriodFilter.ALL
        dateQuery.value = ""
        goTo(Screen.HOME)
    }

    fun hideKeywordSearch() {
        showKeywordSearch.value = false
        dateQuery.value = ""
        period.value = PeriodFilter.DAILY
        periodOrigin.value = System.currentTimeMillis()
    }

    fun addManualAccount(channelId: String, suffix: String, label: String) = viewModelScope.launch {
        if (repo.getSettings().isStaff) return@launch
        repo.addManualAccount(channelId, suffix, label)
    }

    fun toggleTrackedChannel(channelId: String, enabled: Boolean) = viewModelScope.launch {
        if (repo.getSettings().isStaff) return@launch
        if (enabled) {
            val current = repo.getSettings()
            val count = current.trackedIds().size
            if (!PlanAccess.canAddTrackedChannel(current, count) && channelId !in current.trackedIds()) {
                val am = current.languageCode == "am"
                events.send(
                    UiEvent.Message(
                        if (am) {
                            "የግል ዕቅድ እስከ 3 ባንክ/ዋሌት ብቻ ይፈቅዳል። ለብዙ ቻናሎች ወደ ድርጅት ያሻሽሉ።"
                        } else {
                            "Personal plan allows up to 3 banks/wallets. Upgrade to Corporate for unlimited channels."
                        }
                    )
                )
                return@launch
            }
        }
        repo.updateSettings { current ->
            val ids = current.trackedIds().toMutableSet()
            if (enabled) ids.add(channelId) else ids.remove(channelId)
            // Turning a bank off also clears its optional digit filters.
            val keys = if (enabled) {
                current.trackedAccountKeys
            } else {
                com.tapbook.app.sms.AccountDigits.decodeKeys(current.trackedAccountKeys)
                    .filterNot { it.startsWith("${channelId.trim().lowercase()}:") }
                    .let { com.tapbook.app.sms.AccountDigits.encodeKeys(it) }
            }
            current.copy(
                trackedChannelIds = TrackedChannels.encode(ids),
                trackedAccountKeys = keys
            )
        }
    }

    fun setJoinCodeInput(value: String) {
        joinCodeInput.value = JoinCodes.normalize(value)
    }

    fun joinWorkspace() {
        attemptStaffJoin(fromOnboarding = !settings.value.onboardingComplete)
    }

    /**
     * Staff Join: normalize code, look up public.workspaces, pull payments.
     * Only marks Joined / opens Home after Supabase lookup succeeds.
     */
    private fun attemptStaffJoin(fromOnboarding: Boolean) {
        val copy = UiCopy.forLanguage(settings.value.languageCode)
        val code = JoinCodes.normalize(joinCodeInput.value.ifBlank {
            settings.value.joinCode.orEmpty().takeIf { settings.value.isStaff }.orEmpty()
        })
        if (!JoinCodes.isValid(code)) {
            if (fromOnboarding) onboardingStep.value = 2
            viewModelScope.launch { events.send(UiEvent.Message(copy.joinCodeHint)) }
            return
        }
        selectedRole.value = DeviceRole.STAFF
        viewModelScope.launch {
            // Always pending until Supabase lookup returns a real workspace UUID.
            repo.updateSettings {
                it.copy(
                    deviceRole = DeviceRole.STAFF.name,
                    joinCode = code,
                    workspaceId = "pending:$code"
                )
            }
            val result = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    app.syncManager.join(code)
                }
            }.getOrElse { Result.failure(it) }
            if (result.isSuccess) {
                period.value = PeriodFilter.DAILY
                periodOrigin.value = System.currentTimeMillis()
                showCashIn.value = true
                showCashOut.value = true
                screen.value = Screen.HOME
                events.send(UiEvent.Message(copy.joinedOk))
                app.syncManager.syncNow()
                refreshLivePayments()
            } else {
                val err = result.exceptionOrNull()?.message.orEmpty().trim()
                Log.e("TapBookSync", "attemptStaffJoin UI error for $code: $err")
                val message = when {
                    err.contains("not configured", ignoreCase = true) -> copy.syncNotConfigured
                    err.contains("Unknown join code", ignoreCase = true) ||
                        err.contains("not found", ignoreCase = true) -> copy.joinNotFound
                    err.contains("Could not reach Supabase", ignoreCase = true) ||
                        err.contains("No internet", ignoreCase = true) ->
                        if (err.length > 24) err.take(180) else copy.joinOffline
                    err.contains("Permission", ignoreCase = true) ||
                        err.contains("HTTP 401", ignoreCase = true) ||
                        err.contains("HTTP 403", ignoreCase = true) ||
                        err.contains("HTTP 404", ignoreCase = true) ||
                        err.contains("RLS", ignoreCase = true) ->
                        "${copy.joinFailed}: ${err.take(140)}"
                    err.isBlank() ||
                        err.equals(copy.joinFailed, ignoreCase = true) ||
                        err.equals("retry", ignoreCase = true) -> copy.joinFailed
                    err.startsWith(copy.joinFailed, ignoreCase = true) -> err.take(180)
                    else -> "${copy.joinFailed}: ${err.take(140)}"
                }
                events.send(UiEvent.Message(message))
                if (fromOnboarding) {
                    onboardingStep.value = 2
                }
            }
        }
    }

    private fun completeStaffJoinLocally() {
        attemptStaffJoin(fromOnboarding = true)
    }

    fun leaveWorkspace() = viewModelScope.launch {
        val before = repo.getSettings()
        // Sales → Owner: mint a fresh workspace so the prior Owner's join_code is gone.
        repo.becomeIsolatedOwner()
        selectedRole.value = DeviceRole.OWNER
        salesMembers.value = emptyList()
        // Otherwise picking Sales again would silently re-join the workspace just left.
        joinCodeInput.value = ""
        if (before.isStaff) {
            before.workspaceId?.let { app.syncManager.revokeOwnMembership(it) }
        }
        runCatching { app.syncManager.ensureOwnerWorkspace() }
        app.syncManager.syncNow()
    }

    fun selectAccountType(type: AccountType) {
        selectedAccountType.value = type
    }

    /** Personal → Corporate (one-way): mint a join code and bind a cloud workspace. */
    fun switchToCorporate() = viewModelScope.launch {
        val current = repo.getSettings()
        if (!current.isOwner || !current.isPersonalAccount) return@launch
        repo.updateSettings { it.copy(accountType = AccountType.CORPORATE.name) }
        repo.becomeIsolatedOwner()
        runCatching { app.syncManager.ensureOwnerWorkspace() }
        app.syncManager.syncNow()
        refreshSalesMembers()
        events.send(UiEvent.Message(AccountTypeLabels.forLanguage(current.languageCode).switched))
    }

    fun refreshSalesMembers() = viewModelScope.launch {
        if (!repo.getSettings().isOwner) {
            salesMembers.value = emptyList()
            return@launch
        }
        val list = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                app.syncManager.listSalesMembers().getOrElse { emptyList() }
            }
        }.getOrElse { emptyList() }
        salesMembers.value = list
    }

    fun removeSalesMember(deviceId: String) = removeSalesMembers(listOf(deviceId))

    fun removeSalesMembers(deviceIds: List<String>) = viewModelScope.launch {
        if (!repo.getSettings().isOwner) return@launch
        val targets = deviceIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) return@launch
        val copy = UiCopy.forLanguage(settings.value.languageCode)
        var removed = 0
        var lastError: String? = null
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            targets.forEach { id ->
                val result = runCatching { app.syncManager.removeSalesMember(id) }
                    .getOrElse { Result.failure(it) }
                if (result.isSuccess) {
                    removed++
                } else {
                    lastError = result.exceptionOrNull()?.message.orEmpty().take(120)
                }
            }
        }
        if (removed > 0) {
            val gone = targets.toSet()
            salesMembers.value = salesMembers.value.filterNot { it.deviceId in gone }
            events.send(UiEvent.Message(copy.salesMemberRemoved))
            refreshSalesMembers()
        }
        if (lastError != null || removed == 0) {
            val err = lastError.orEmpty()
            events.send(
                UiEvent.Message(
                    if (err.isBlank()) copy.salesMemberRemoveFailed
                    else "${copy.salesMemberRemoveFailed}: $err"
                )
            )
        }
    }

    fun completeOnboarding() {
        val staff = selectedRole.value == DeviceRole.STAFF || settings.value.isStaff
        if (staff) {
            completeStaffJoinLocally()
            return
        }
        viewModelScope.launch {
            // Persist the account type first: becomeIsolatedOwner skips the join code for Personal.
            val accountType = selectedAccountType.value ?: AccountType.PERSONAL
            repo.updateSettings { it.copy(accountType = accountType.name) }
            // Corporate: always mint a new Owner join_code — never reuse a code typed for Sales join.
            repo.becomeIsolatedOwner()
            repo.updateSettings {
                it.copy(
                    onboardingComplete = true,
                    smsPermissionExplained = true
                )
            }
            repo.ensureTrialStart(app)
            period.value = PeriodFilter.DAILY
            periodOrigin.value = System.currentTimeMillis()
            screen.value = Screen.HOME
            runCatching { app.syncManager.ensureOwnerWorkspace() }
            app.watchSmsInbox()
            runCatching { com.tapbook.app.notify.SmsInbox.scanRecent(app) }
            app.syncManager.syncNow()
        }
    }

    fun goTo(target: Screen) {
        screen.value = target
        if (target == Screen.HOME) onHomeOpened()
        if (target == Screen.SETTINGS) refreshSalesMembers()
    }

    private var keepPickedDay = false

    fun onHomeOpened() {
        if (showKeywordSearch.value) return
        if (keepPickedDay) {
            keepPickedDay = false
            return
        }
        if (period.value != PeriodFilter.DAILY) return
        periodOrigin.value = System.currentTimeMillis()
    }

    fun nextOnboarding() {
        val staff = selectedRole.value == DeviceRole.STAFF
        val step = onboardingStep.value
        if (staff && step >= 2) {
            completeOnboarding()
            return
        }
        if (!staff && step >= 5) {
            completeOnboarding()
            return
        }
        if (!staff && step == 1 && selectedAccountType.value == null) {
            viewModelScope.launch {
                events.send(
                    UiEvent.Message(AccountTypeLabels.forLanguage(settings.value.languageCode).required)
                )
            }
            return
        }
        onboardingStep.value = (step + 1).coerceAtMost(if (staff) 2 else 5)
    }

    fun backOnboarding() {
        onboardingStep.value = (onboardingStep.value - 1).coerceAtLeast(0)
    }

    fun startTrip() = viewModelScope.launch {
        if (!requirePlan()) return@launch
        if (!requireRecordQuota()) return@launch
        if (settings.value.mode != AppMode.TAXI) return@launch
        repo.startTrip(settings.value.currency)
        // Live trip view: stay on Daily book; table is scoped to this trip only.
        period.value = PeriodFilter.DAILY
        periodOrigin.value = System.currentTimeMillis()
        sortAscending.value = true
    }

    fun endTrip() = viewModelScope.launch {
        if (settings.value.mode != AppMode.TAXI) return@launch
        val closed = repo.endTrip() ?: return@launch
        // Closed trip rolls into Daily history (Weekly export includes the same day rows).
        period.value = PeriodFilter.DAILY
        periodOrigin.value = System.currentTimeMillis()
        sortAscending.value = false
        events.send(UiEvent.TripClosed(closed))
    }

    fun updateReason(id: Long, reason: String) = viewModelScope.launch {
        val updated = repo.updateReason(id, reason) ?: return@launch
        // Owner + Staff: patch note on public.payments without duplicating the row.
        runCatching { app.syncManager.pushPaymentReason(updated) }
        if (!updated.source.equals(TransactionEntity.SOURCE_REMOTE, ignoreCase = true)) {
            app.syncManager.enqueueFlush()
        }
    }

    /** Owner-only: delete local row and remove matching Supabase payment so Staff drops it. */
    fun deleteTransaction(id: Long) = viewModelScope.launch {
        if (repo.getSettings().isStaff) return@launch
        val removed = repo.deleteTransaction(id) ?: return@launch
        runCatching { app.syncManager.deletePaymentRemote(removed) }
    }

    fun scanSmsInbox() = viewModelScope.launch {
        app.watchSmsInbox()
        com.tapbook.app.notify.SmsInbox.scanRecent(app)
    }

    /** Staff Live payments: pull from public.payments on resume and while viewing Home. */
    fun refreshLivePayments() = viewModelScope.launch {
        val s = repo.getSettings()
        if (!s.isStaff) return@launch
        runCatching { app.syncManager.pull() }
            .onFailure { android.util.Log.w("TapBookSync", "refreshLivePayments: ${it.message}") }
    }

    fun setDateQuery(value: String) {
        dateQuery.value = value
    }

    fun jumpToDay(epochDayMillis: Long) {
        val clamped = Formatters.clampToToday(epochDayMillis)
        keepPickedDay = true
        period.value = PeriodFilter.DAILY
        periodOrigin.value = clamped
        dateQuery.value = ""
        showKeywordSearch.value = false
    }

    fun setPeriod(value: PeriodFilter) {
        dateQuery.value = ""
        period.value = value
        if (value == PeriodFilter.DAILY) {
            periodOrigin.value = System.currentTimeMillis()
        } else {
            periodOrigin.value = Formatters.clampToToday(periodOrigin.value)
        }
    }

    fun shiftPeriod(delta: Int) {
        if (Formatters.wouldPassToday(period.value, periodOrigin.value, delta)) return
        dateQuery.value = ""
        periodOrigin.value = Formatters.shiftOrigin(period.value, periodOrigin.value, delta)
    }

    fun toggleShowIn() {
        showCashIn.value = !showCashIn.value
        if (!showCashIn.value && !showCashOut.value) showCashOut.value = true
    }

    fun toggleShowOut() {
        showCashOut.value = !showCashOut.value
        if (!showCashIn.value && !showCashOut.value) showCashIn.value = true
    }

    fun setProofRef(value: String) {
        proofRefInput.value = value
    }

    fun setPaidAmount(value: String) {
        paidAmountInput.value = value
    }

    fun setReceiverOnReceipt(value: String) {
        receiverOnReceipt.value = value
    }

    /** Billing screen: start or resume the 30-day free trial and remember the chosen pack. */
    fun startTrialWithPreference(plan: Plan, cycle: BillingCycle, tier: PlanTier) =
        viewModelScope.launch {
            if (repo.getSettings().isStaff) return@launch
            SubscriptionStore.savePreference(app, plan.id, cycle, tier)
            repo.ensureTrialStart(app)
            val copy = UiCopy.forLanguage(settings.value.languageCode)
            val days = PlanAccess.trialDaysRemaining(repo.getSettings().trialStartedAt)
            events.send(
                UiEvent.Message(
                    if (settings.value.languageCode == "am") {
                        "የ30 ቀን ነፃ ሙከራ ተጀምሯል · $days ቀናት ይቀራሉ"
                    } else {
                        "30-day free trial started · $days days left"
                    }
                )
            )
            screen.value = Screen.HOME
        }

    fun subscribeWithPreference(plan: Plan, cycle: BillingCycle, tier: PlanTier) {
        SubscriptionStore.savePreference(app, plan.id, cycle, tier)
    }

    fun beginCheckout(plan: Plan, channel: PaymentChannel) {
        if (settings.value.isStaff) return
        if (!ReceiptVerifier.isAllowedPlanChannel(channel)) {
            viewModelScope.launch {
                events.send(UiEvent.Message(UiCopy.forLanguage(settings.value.languageCode).receiverMismatch))
            }
            return
        }
        val credit = settings.value.creditBalance
        if (credit + ReceiptVerifier.EPS >= plan.amount) {
            viewModelScope.launch { activateWithCredit(plan) }
            return
        }
        proofRefInput.value = ""
        paidAmountInput.value = ""
        receiverOnReceipt.value = ""
        pendingReceiptHash.value = null
        pendingReceiptTakenAt.value = null
        pendingReceiptScan.value = com.tapbook.app.billing.ReceiptScan.Fields()
        receiptPreview.value = null
        checkout.value = app.billing.startCheckout(plan, channel)
    }

    fun requestRefund() = viewModelScope.launch {
        if (repo.getSettings().isStaff) return@launch
        repo.updateSettings { it.copy(refundRequested = true) }
        events.send(UiEvent.Message(UiCopy.forLanguage(settings.value.languageCode).refundRequested))
    }

    fun dismissCheckout(afterPaid: Boolean = false) {
        checkout.value = null
        proofRefInput.value = ""
        paidAmountInput.value = ""
        receiverOnReceipt.value = ""
        pendingReceiptHash.value = null
        pendingReceiptTakenAt.value = null
        pendingReceiptScan.value = com.tapbook.app.billing.ReceiptScan.Fields()
        receiptPreview.value = null
        if (!afterPaid && settings.value.isOwner && !PlanAccess.isUnlocked(settings.value)) {
            viewModelScope.launch { events.send(UiEvent.PayFirst) }
        }
    }

    fun attachReceipt(uri: Uri) = viewModelScope.launch {
        val copy = UiCopy.forLanguage(settings.value.languageCode)
        val bytes = runCatching {
            app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes == null || !ProofRules.looksLikeReceipt(bytes)) {
            pendingReceiptHash.value = null
            pendingReceiptTakenAt.value = null
            pendingReceiptScan.value = com.tapbook.app.billing.ReceiptScan.Fields()
            receiptPreview.value = null
            events.send(UiEvent.Message(copy.invalidReceipt))
            return@launch
        }
        val hash = ProofRules.sha256(bytes)
        if (repo.hasProof(proofRefInput.value, hash)) {
            pendingReceiptHash.value = null
            pendingReceiptTakenAt.value = null
            pendingReceiptScan.value = com.tapbook.app.billing.ReceiptScan.Fields()
            receiptPreview.value = null
            repo.rememberRejected(proofRefInput.value, hash)
            events.send(UiEvent.Message(copy.duplicateProof))
            return@launch
        }
        val exif = ProofRules.jpegTakenAt(bytes, app.cacheDir)
        if (exif != null && !ReceiptVerifier.dateIsAcceptable(exif)) {
            pendingReceiptHash.value = null
            pendingReceiptTakenAt.value = null
            pendingReceiptScan.value = com.tapbook.app.billing.ReceiptScan.Fields()
            receiptPreview.value = null
            repo.rememberRejected(proofRefInput.value, hash)
            events.send(UiEvent.Message(copy.receiptDateInvalid))
            return@launch
        }
        val scanned = com.tapbook.app.billing.ReceiptScan.extract(bytes)
        pendingReceiptHash.value = hash
        pendingReceiptTakenAt.value = exif ?: System.currentTimeMillis()
        pendingReceiptScan.value = scanned
        receiptPreview.value = uri
        if (proofRefInput.value.isBlank() && !scanned.ref.isNullOrBlank()) {
            proofRefInput.value = scanned.ref
        }
        if (paidAmountInput.value.isBlank() && scanned.amount != null) {
            paidAmountInput.value = scanned.amount.toString()
        }
        if (receiverOnReceipt.value.isBlank() && scanned.text.isNotBlank()) {
            val dest = checkout.value?.let { PaymentReceiverConfig.destination(it.channel) }
            if (dest != null && ReceiptVerifier.matchesReceiver(scanned.text, dest)) {
                receiverOnReceipt.value = PaymentReceiverConfig.RECEIVER_NAME
            }
        }
        events.send(UiEvent.Message(copy.receiptAttached))
    }

    fun submitPlanProof() = viewModelScope.launch {
        val copy = UiCopy.forLanguage(settings.value.languageCode)
        val intent = checkout.value ?: return@launch
        if (settings.value.isStaff) return@launch
        val scanned = pendingReceiptScan.value
        val refRaw = proofRefInput.value.ifBlank { scanned.ref.orEmpty() }
        val hash = pendingReceiptHash.value
        val hasRef = ProofRules.isAcceptableRef(refRaw)
        suspend fun reject(message: String, blacklist: Boolean) {
            if (blacklist) repo.rememberRejected(refRaw.takeIf { hasRef }, hash)
            events.send(UiEvent.Message(message))
        }
        if (hash.isNullOrBlank()) {
            reject(copy.proofRequired, false)
            return@launch
        }
        if (repo.hasProof(refRaw.takeIf { hasRef }, hash)) {
            reject(copy.duplicateProof, true)
            return@launch
        }
        if (!ReceiptVerifier.isAllowedPlanChannel(intent.channel)) {
            reject(copy.receiverMismatch, true)
            return@launch
        }
        if (!ReceiptVerifier.dateIsAcceptable(pendingReceiptTakenAt.value)) {
            reject(copy.receiptDateInvalid, true)
            return@launch
        }
        val dest = PaymentReceiverConfig.destination(intent.channel)
        if (!ReceiptVerifier.destinationConfigured(dest)) {
            reject(copy.receiverMismatch, true)
            return@launch
        }
        val receiverHay = listOf(receiverOnReceipt.value, refRaw, scanned.text).joinToString(" ")
        if (!ReceiptVerifier.matchesReceiver(receiverHay, dest)) {
            reject(copy.receiverMismatch, true)
            return@launch
        }
        val typedPaid = ReceiptVerifier.parseAmount(paidAmountInput.value)
        val receiptPaid = scanned.amount
        if (typedPaid != null && receiptPaid != null && kotlin.math.abs(typedPaid - receiptPaid) > ReceiptVerifier.EPS) {
            reject(copy.underpaid, false)
            return@launch
        }
        val paid = receiptPaid ?: typedPaid
        if (paid == null) {
            reject(copy.paidAmountHint, false)
            return@launch
        }
        when (ReceiptVerifier.classify(paid, intent.plan.amount)) {
            ReceiptVerifier.AmountKind.UNDER -> {
                reject(copy.underpaid, false)
                return@launch
            }
            ReceiptVerifier.AmountKind.EXACT,
            ReceiptVerifier.AmountKind.OVER -> Unit
        }
        val ok = repo.rememberProof(
            planId = intent.plan.id,
            channelId = intent.channel.id,
            ref = if (hasRef) refRaw else null,
            imageSha = hash
        )
        if (!ok) {
            events.send(UiEvent.Message(copy.duplicateProof))
            return@launch
        }
        val extra = ReceiptVerifier.excess(paid, intent.plan.amount)
        val expires = PlanAccess.expiresAt(intent.plan)
        repo.updateSettings {
            it.copy(
                activePlanId = intent.plan.id,
                planExpiresAt = expires,
                creditBalance = it.creditBalance + extra,
                lastOverpayment = extra,
                refundRequested = if (extra > ReceiptVerifier.EPS) it.refundRequested else false
            )
        }
        dismissCheckout(afterPaid = true)
        events.send(
            UiEvent.Message(
                if (extra > ReceiptVerifier.EPS) copy.overpaymentNoted else copy.planActivated
            )
        )
        screen.value = Screen.HOME
    }

    private suspend fun activateWithCredit(plan: Plan) {
        val copy = UiCopy.forLanguage(settings.value.languageCode)
        val current = repo.getSettings()
        if (current.creditBalance + ReceiptVerifier.EPS < plan.amount) return
        val expires = PlanAccess.expiresAt(plan)
        repo.updateSettings {
            it.copy(
                activePlanId = plan.id,
                planExpiresAt = expires,
                creditBalance = (it.creditBalance - plan.amount).coerceAtLeast(0.0),
                lastOverpayment = 0.0
            )
        }
        events.send(UiEvent.Message(copy.usedCredit))
        screen.value = Screen.HOME
    }

    private suspend fun requirePlan(): Boolean {
        val s = repo.getSettings()
        if (PlanAccess.isUnlocked(s)) return true
        events.send(UiEvent.PayFirst)
        return false
    }

    private suspend fun requireRecordQuota(): Boolean {
        val block = repo.currentRecordBlock() ?: return true
        return when (block) {
            PlanAccess.RecordBlock.LOCKED -> {
                events.send(UiEvent.PayFirst)
                false
            }
            PlanAccess.RecordBlock.DAILY_LIMIT,
            PlanAccess.RecordBlock.MONTHLY_LIMIT -> {
                events.send(UiEvent.PlanLimitReached(block))
                false
            }
        }
    }

    /** Surface Personal quota status for the home banner. */
    suspend fun currentPlanLimitOrNull(): PlanAccess.RecordBlock? {
        val block = repo.currentRecordBlock() ?: return null
        return when (block) {
            PlanAccess.RecordBlock.DAILY_LIMIT, PlanAccess.RecordBlock.MONTHLY_LIMIT -> block
            else -> null
        }
    }

    private fun matchesKeyword(tx: TransactionEntity, query: String): Boolean {
        val hay = listOf(
            tx.counterpartyName,
            tx.reason.orEmpty(),
            tx.reference.orEmpty(),
            tx.amount.toString(),
            Formatters.dateTime(tx.timestamp),
            tx.accountSuffix,
            tx.channelId
        ).joinToString(" ")
        return hay.contains(query.trim(), ignoreCase = true)
    }

    private fun inCurrentBook(tx: TransactionEntity, mode: AppMode): Boolean {
        val stored = tx.mode.ifBlank { AppMode.TAXI.name }
        return stored.equals(mode.name, ignoreCase = true)
    }

    private fun boundsFor(filter: PeriodFilter, origin: Long): Pair<Long, Long>? {
        return when (filter) {
            PeriodFilter.ALL -> null
            PeriodFilter.DAILY -> Formatters.todayBounds(origin)
            PeriodFilter.WEEKLY -> Formatters.weekBounds(origin)
            PeriodFilter.MONTHLY -> Formatters.monthBounds(origin)
            PeriodFilter.YEARLY -> Formatters.yearBounds(origin)
        }
    }

    fun notifyCopied() = viewModelScope.launch {
        events.send(UiEvent.Message(UiCopy.forLanguage(settings.value.languageCode).codeCopied))
    }

    fun addNotebookEntry(
        kind: NotebookEntryKind,
        partyName: String,
        productType: String,
        quantity: Double,
        amount: Double,
        note: String
    ) = viewModelScope.launch {
        if (repo.getSettings().isStaff) return@launch
        val id = repo.addNotebookEntry(kind, partyName, productType, quantity, amount, note)
        if (id > 0) {
            events.send(
                UiEvent.Message(UiCopy.forLanguage(settings.value.languageCode).notebookSaved)
            )
        }
    }

    fun deleteNotebookEntry(id: Long) = viewModelScope.launch {
        repo.deleteNotebookEntry(id)
    }

    private fun notebookReportText(): String {
        val copy = UiCopy.forLanguage(settings.value.languageCode)
        return NotebookReport.format(
            entries = notebookEntries.value,
            title = copy.notebook,
            kindCredit = copy.notebookCredit,
            kindDebt = copy.notebookDebt,
            kindCash = copy.notebookCash,
            colProduct = copy.notebookProduct,
            colQty = copy.notebookQuantity,
            colAmount = copy.notebookAmount,
            colParty = copy.notebookParty,
            colNote = copy.notebookNote,
            emptyLabel = copy.notebookEmpty
        )
    }

    fun copyNotebookReport() = viewModelScope.launch {
        events.send(UiEvent.CopyText(notebookReportText(), settings.value.languageCode.let {
            UiCopy.forLanguage(it).notebookCopied
        }))
    }

    fun copyPaymentDetail(value: String) = viewModelScope.launch {
        val text = value.trim()
        if (text.isEmpty()) return@launch
        val copy = UiCopy.forLanguage(settings.value.languageCode)
        events.send(UiEvent.CopyText(text, copy.accountCopied))
    }

    fun shareNotebookReport() = viewModelScope.launch {
        events.send(UiEvent.ShareText(notebookReportText(), UiCopy.forLanguage(settings.value.languageCode).notebookShare))
    }

    fun export(kind: ReportKind) {
        exportWithOptions(
            ExportOptions(
                format = com.tapbook.app.ui.export.ReportFormat.BASIC_LEDGER,
                period = when (kind) {
                    ReportKind.DAILY -> ExportPeriodPreset.TODAY
                    ReportKind.WEEKLY -> ExportPeriodPreset.WEEK
                    ReportKind.MONTHLY -> ExportPeriodPreset.MONTH
                    ReportKind.TRIP -> ExportPeriodPreset.TODAY
                },
                thisTrip = kind == ReportKind.TRIP
            )
        )
    }

    /** Export sheet: format, privacy, period, bank filter → PDF share. */
    fun exportWithOptions(options: ExportOptions) = viewModelScope.launch {
        if (!requirePlan()) return@launch
        val s = settings.value
        val copy = UiCopy.forLanguage(s.languageCode)
        val exportLabels = ExportLabels.forLanguage(s.languageCode)
        if (!PlanAccess.canExportReports(s)) {
            events.send(UiEvent.UpgradeForReports)
            return@launch
        }
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val now = System.currentTimeMillis()
        val window = resolveExportWindow(options, now, dateFmt, copy, exportLabels) ?: return@launch
        val channelFilter = options.channelId?.trim()?.takeIf { it.isNotEmpty() }
        val bankLabel = channelFilter
            ?.let { PaymentChannel.fromId(it).ledgerLabel }
            ?: exportLabels.allBanks
        if (options.format == ReportFormat.PROFESSIONAL_STATEMENT &&
            !PlanAccess.canExportProfessionalReports(s)
        ) {
            events.send(UiEvent.UpgradeForReports)
            return@launch
        }
        val result = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val periodRows = if (options.thisTrip) {
                    activeTrip.value?.let { trip ->
                        repo.transactionsForTrip(trip.id).sortedBy { it.timestamp }
                    }.orEmpty()
                } else {
                    repo.transactionsBetween(window.from, window.to)
                }.filter { tx ->
                    inReport(tx, s) && (channelFilter == null || tx.channelId.equals(channelFilter, true))
                }.sortedBy { it.timestamp }
                if (periodRows.isEmpty()) return@withContext null
                val before = if (options.thisTrip || options.hideNetBalance) {
                    emptyList()
                } else {
                    repo.transactionsBetween(0L, window.from - 1).filter { tx ->
                        inReport(tx, s) && (channelFilter == null || tx.channelId.equals(channelFilter, true))
                    }
                }
                val kpis = ExportMath.kpis(before, periodRows)
                val currency = if (s.countryCode.equals("ET", true)) {
                    "ETB"
                } else {
                    periodRows.firstOrNull()?.currency ?: s.currency
                }
                val documentId = "TB-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))}-" +
                    UUID.randomUUID().toString().take(8).uppercase(Locale.US)
                StatementPdfGenerator().generate(
                    app,
                    StatementReport(
                        format = options.format,
                        documentId = documentId,
                        generatedAt = now,
                        periodLabel = window.period,
                        currency = currency,
                        transactions = periodRows,
                        kpis = kpis,
                        hideNetBalance = options.hideNetBalance,
                        bankFilterLabel = bankLabel,
                        businessName = s.businessName,
                        businessAddress = s.businessAddress,
                        labels = exportLabels,
                        colNumber = copy.colNumber,
                        colNote = copy.colNote,
                        colBank = copy.colBank,
                        colDateTime = copy.colDateTime,
                        colCashIn = copy.cashIn,
                        colCashOut = copy.cashOut
                    )
                )
            }
        }
        result.onSuccess { file ->
            if (file == null) {
                events.send(UiEvent.Message(copy.nothingToExport))
            } else {
                events.send(UiEvent.ShareFile(file))
            }
        }.onFailure {
            Log.e("TapBookReport", "Export failed: ${it.message}", it)
            events.send(UiEvent.Message(exportLabels.failed))
        }
    }

    private suspend fun resolveExportWindow(
        options: ExportOptions,
        now: Long,
        dateFmt: SimpleDateFormat,
        copy: UiCopy,
        labels: ExportLabels
    ): Bounds? {
        if (options.thisTrip) {
            val current = activeTrip.value
            if (current == null) {
                events.send(UiEvent.Message(copy.nothingToExport))
                return null
            }
            return Bounds(
                current.startedAt,
                now,
                labels.thisTrip,
                dateFmt.format(Date(current.startedAt))
            )
        }
        return when (options.period) {
            ExportPeriodPreset.TODAY -> {
                val (a, b) = Formatters.todayBounds(now)
                Bounds(a, b, labels.today, dateFmt.format(Date(now)))
            }
            ExportPeriodPreset.WEEK -> {
                val (a, b) = Formatters.weekBounds(now)
                Bounds(a, b, labels.thisWeek, "${dateFmt.format(Date(a))} – ${dateFmt.format(Date(b))}")
            }
            ExportPeriodPreset.MONTH -> {
                val (a, b) = Formatters.monthBounds(now)
                Bounds(a, b, labels.thisMonth, "${dateFmt.format(Date(a))} – ${dateFmt.format(Date(b))}")
            }
            ExportPeriodPreset.CUSTOM -> {
                val start = options.customFrom
                val endStart = options.customTo
                if (start == null || endStart == null) {
                    events.send(UiEvent.Message(labels.invalidRange))
                    return null
                }
                val from = minOf(start, endStart)
                val to = ExportMath.endOfLocalDay(maxOf(start, endStart))
                Bounds(
                    from,
                    to,
                    labels.customRange,
                    "${dateFmt.format(Date(from))} – ${dateFmt.format(Date(to))}"
                )
            }
        }
    }

    /** Same visibility rules as the ledger: Staff = remote rows; Owner = own tracked accounts in this book. */
    private fun inReport(tx: TransactionEntity, s: AppSettingsEntity): Boolean =
        !UnauthorizedSenders.blocked(tx.senderId, tx.rawSms) &&
            if (s.isStaff) {
                tx.source == TransactionEntity.SOURCE_REMOTE
            } else {
                tx.source == TransactionEntity.SOURCE_LOCAL &&
                    inCurrentBook(tx, s.mode) &&
                    run {
                        val suffix = tx.accountSuffix.ifBlank {
                            com.tapbook.app.sms.AccountDigits.extract(tx.rawSms, tx.payerPhone)
                        }
                        s.tracksAccount(tx.channelId, suffix, tx.rawSms)
                    }
            }

    /** Settings / Report: one PDF with Daily, Weekly, Monthly and Yearly income vs expenses. */
    fun exportFinancialReport() = viewModelScope.launch {
        if (!requirePlan()) return@launch
        val s = settings.value
        if (!PlanAccess.canExportProfessionalReports(s)) {
            events.send(UiEvent.UpgradeForReports)
            return@launch
        }
        val copy = UiCopy.forLanguage(s.languageCode)
        val labels = FinancialReportLabels.forLanguage(s.languageCode)
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val now = System.currentTimeMillis()
        val day = Formatters.todayBounds(now)
        val week = Formatters.weekBounds(now)
        val month = Formatters.monthBounds(now)
        val year = Formatters.yearBounds(now)
        val windows = listOf(
            Bounds(day.first, day.second, labels.daily, dateFmt.format(Date(now))),
            Bounds(week.first, week.second, labels.weekly, "${dateFmt.format(Date(week.first))} – ${dateFmt.format(Date(week.second))}"),
            Bounds(month.first, month.second, labels.monthly, "${dateFmt.format(Date(month.first))} – ${dateFmt.format(Date(month.second))}"),
            Bounds(year.first, year.second, labels.yearly, "${dateFmt.format(Date(year.first))} – ${dateFmt.format(Date(year.second))}")
        )
        val earliest = windows.minOf { it.from }
        val latest = windows.maxOf { it.to }
        val result = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val rows = repo.transactionsBetween(earliest, latest).filter { tx -> inReport(tx, s) }
                val periods = windows.map { w ->
                    FinancialSummary.period(
                        label = w.title,
                        range = w.period,
                        transactions = FinancialSummary.within(rows, w.from, w.to)
                    ) { channelId -> PaymentChannel.fromId(channelId).ledgerLabel }
                }
                val currency = if (s.countryCode.equals("ET", true)) "ETB" else rows.firstOrNull()?.currency ?: s.currency
                val report = FinancialReport(
                    businessName = s.businessName,
                    businessAddress = s.businessAddress,
                    accountLabel = if (s.isStaff) copy.staffRole
                    else AccountTypeLabels.forLanguage(s.languageCode).name(s.account),
                    currency = currency,
                    generatedAt = now,
                    periods = periods,
                    labels = labels
                )
                if (report.isEmpty) null else FinancialReportPdf().generate(app, report)
            }
        }
        result.onSuccess { file ->
            if (file == null) {
                events.send(UiEvent.Message(copy.nothingToExport))
            } else {
                events.send(UiEvent.ShareFile(file))
            }
        }.onFailure {
            Log.e("TapBookReport", "Financial report failed: ${it.message}", it)
            events.send(UiEvent.Message(labels.failed))
        }
    }

    private data class Bounds(
        val from: Long,
        val to: Long,
        val title: String,
        val period: String
    )

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}

data class HomeState(
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val copy: UiCopy = UiCopy.forLanguage("en"),
    val today: List<TransactionEntity> = emptyList(),
    val todayTotal: Double = 0.0,
    val tripPayments: List<TransactionEntity> = emptyList(),
    val activeTrip: TripEntity? = null,
    val rows: List<TransactionEntity> = emptyList(),
    val cashInTotal: Double = 0.0,
    val cashOutTotal: Double = 0.0,
    val previousBalance: Double = 0.0,
    val period: PeriodFilter = PeriodFilter.DAILY,
    val periodLabel: String = "",
    val showIn: Boolean = true,
    val showOut: Boolean = true,
    val planUnlocked: Boolean = false,
    val recordBlock: PlanAccess.RecordBlock? = null,
    val canExportReports: Boolean = false,
    val canExportProfessionalReports: Boolean = false,
    val dateQuery: String = "",
    val canShiftForward: Boolean = true
)

sealed interface UiEvent {
    data class ShareFile(val file: File) : UiEvent
    data class ShareText(val text: String, val chooserTitle: String) : UiEvent
    data class CopyText(val text: String, val confirmation: String) : UiEvent
    data class Message(val text: String) : UiEvent
    data class TripClosed(val trip: TripEntity) : UiEvent
    data object PayFirst : UiEvent
    data class PlanLimitReached(val kind: PlanAccess.RecordBlock) : UiEvent
    data object UpgradeForReports : UiEvent
    data class UpdateAvailable(val info: AppUpdateInfo) : UiEvent
}
