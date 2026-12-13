package com.tapbook.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tapbook.app.data.local.entity.AppMode
import com.tapbook.app.data.local.entity.DeviceRole
import com.tapbook.app.data.local.entity.TripEntity
import com.tapbook.app.notify.NotificationAccess
import com.tapbook.app.notify.PaymentNotificationListener
import com.tapbook.app.notify.SmsInbox
import com.tapbook.app.billing.PlanAccess
import com.tapbook.app.ui.accounts.AccountsScreen
import com.tapbook.app.ui.ads.AdMobBannerSlot
import com.tapbook.app.ui.billing.PlansScreen
import com.tapbook.app.ui.components.DirectionToggleBar
import com.tapbook.app.ui.components.NotifyAccessBanner
import com.tapbook.app.ui.components.TotalsBar
import com.tapbook.app.ui.home.HomeLedgerScreen
import com.tapbook.app.ui.menu.TapBookDrawer
import com.tapbook.app.ui.navigation.PeriodFilter
import com.tapbook.app.ui.sponsor.SponsorCarousel
import com.tapbook.app.ui.export.ExportSheet
import com.tapbook.app.ui.navigation.Screen
import com.tapbook.app.ui.onboarding.OnboardingScreen
import com.tapbook.app.ui.settings.SettingsScreen
import com.tapbook.app.ui.theme.HeaderBlue
import com.tapbook.app.ui.tools.AccountSummaryScreen
import com.tapbook.app.ui.tools.BusinessProfileDialog
import com.tapbook.app.ui.tools.CalculatorScreen
import com.tapbook.app.ui.tools.CalendarToolScreen
import com.tapbook.app.ui.tools.HowToScreen
import com.tapbook.app.ui.tools.NamesScreen
import com.tapbook.app.ui.tools.NotebookScreen
import com.tapbook.app.ui.tools.TransferScreen
import com.tapbook.app.update.AppUpdateChecker
import com.tapbook.app.update.AppUpdateInfo
import com.tapbook.app.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TapBookRoot(viewModel: AppViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycle = LocalLifecycleOwner.current
    val home by viewModel.homeState.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val onboardingStep by viewModel.onboardingStep.collectAsStateWithLifecycle()
    val checkout by viewModel.checkout.collectAsStateWithLifecycle()
    val joinCodeInput by viewModel.joinCodeInput.collectAsStateWithLifecycle()
    val selectedRole by viewModel.selectedRole.collectAsStateWithLifecycle()
    val selectedAccountType by viewModel.selectedAccountType.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showExport by remember { mutableStateOf(false) }
    var showPayFirst by remember { mutableStateOf(false) }
    var showPlanLimit by remember { mutableStateOf(false) }
    var planLimitKind by remember { mutableStateOf<PlanAccess.RecordBlock?>(null) }
    var showUpgradeReports by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showBusiness by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var closedTrip by remember { mutableStateOf<TripEntity?>(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val showKeyword by viewModel.showKeywordSearch.collectAsStateWithLifecycle()
    val detected by viewModel.detectedAccounts.collectAsStateWithLifecycle()
    val bizName by viewModel.businessNameInput.collectAsStateWithLifecycle()
    val bizAddress by viewModel.businessAddressInput.collectAsStateWithLifecycle()
    var notifyGranted by remember { mutableStateOf(NotificationAccess.enabled(context)) }
    var smsGranted by remember { mutableStateOf(SmsInbox.canRead(context)) }
    val sponsorSlides by viewModel.sponsorSlides.collectAsStateWithLifecycle()
    val proofRef by viewModel.proofRefInput.collectAsStateWithLifecycle()
    val paidAmount by viewModel.paidAmountInput.collectAsStateWithLifecycle()
    val receiverOnReceipt by viewModel.receiverOnReceipt.collectAsStateWithLifecycle()
    val receiptPreview by viewModel.receiptPreview.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()
    val showIn by viewModel.showCashIn.collectAsStateWithLifecycle()
    val showOut by viewModel.showCashOut.collectAsStateWithLifecycle()

    val notifyPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val smsPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        smsGranted = granted[Manifest.permission.READ_SMS] == true ||
            granted[Manifest.permission.RECEIVE_SMS] == true
        if (smsGranted) {
            (context.applicationContext as? com.tapbook.app.TapBookApp)?.watchSmsInbox()
            viewModel.scanSmsInbox()
        }
    }
    val receiptPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { viewModel.attachReceipt(it) } }
    val requestSms: () -> Unit = {
        smsPermissions.launch(
            arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
        )
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val smsOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
        if (!smsOk) {
            requestSms()
        } else {
            viewModel.scanSmsInbox()
        }
    }

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            notifyGranted = NotificationAccess.enabled(context)
            smsGranted = SmsInbox.canRead(context)
            PaymentNotificationListener.scanIfBound()
            if (smsGranted) {
                viewModel.scanSmsInbox()
            }
            // Staff Live payments: refresh on every resume/start.
            viewModel.refreshLivePayments()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.Message -> snackbar.showSnackbar(event.text)
                is UiEvent.PayFirst -> showPayFirst = true
                is UiEvent.PlanLimitReached -> {
                    planLimitKind = event.kind
                    showPlanLimit = true
                }
                is UiEvent.UpgradeForReports -> showUpgradeReports = true
                is UiEvent.UpdateAvailable -> updateInfo = event.info
                is UiEvent.TripClosed -> closedTrip = event.trip
                is UiEvent.ShareFile -> {
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            event.file
                        )
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, home.copy.shareReport))
                    }.onFailure { snackbar.showSnackbar(it.message ?: home.copy.shareReport) }
                }
                is UiEvent.ShareText -> {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    context.startActivity(Intent.createChooser(share, event.chooserTitle))
                }
                is UiEvent.CopyText -> {
                    clipboard.setText(AnnotatedString(event.text))
                    // Toast stays visible over plan checkout dialogs; snackbar covers the main Plans list.
                    android.widget.Toast
                        .makeText(context, event.confirmation, android.widget.Toast.LENGTH_SHORT)
                        .show()
                    snackbar.showSnackbar(event.confirmation)
                }
            }
        }
    }

    val copy = home.copy
    val settings = home.settings
    val staff = settings.isStaff || selectedRole == DeviceRole.STAFF

    val showOnboarding = screen == Screen.ONBOARDING && !settings.onboardingComplete
    val route = if (settings.onboardingComplete && screen == Screen.ONBOARDING) Screen.HOME else screen
    BackHandler(enabled = showKeyword && route == Screen.HOME) {
        viewModel.hideKeywordSearch()
    }
    BackHandler(enabled = settings.onboardingComplete && screen == Screen.ONBOARDING) {
        viewModel.goTo(Screen.HOME)
    }
    LaunchedEffect(settings.onboardingComplete, screen) {
        if (settings.onboardingComplete && screen == Screen.ONBOARDING) {
            viewModel.goTo(Screen.HOME)
        }
    }
    LaunchedEffect(route) {
        if (route == Screen.HOME) viewModel.onHomeOpened()
    }
    if (showOnboarding) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background
        ) { padding ->
            OnboardingScreen(
                copy = copy,
                step = onboardingStep,
                settings = settings,
                role = selectedRole,
                notifyGranted = notifyGranted,
                joinCodeInput = joinCodeInput,
                onNext = viewModel::nextOnboarding,
                onBack = viewModel::backOnboarding,
                onFinish = viewModel::completeOnboarding,
                onMode = viewModel::setMode,
                onCountry = viewModel::setCountry,
                onLanguage = viewModel::setLanguage,
                onToggleChannel = viewModel::toggleTrackedChannel,
                onRole = viewModel::setRole,
                onJoinCodeChange = viewModel::setJoinCodeInput,
                onJoin = viewModel::joinWorkspace,
                onOpenNotificationAccess = {
                    NotificationAccess.openSettings(context)
                },
                onRequestSms = requestSms,
                accountType = selectedAccountType,
                onAccountType = viewModel::selectAccountType,
                modifier = Modifier.padding(padding)
            )
        }
        return
    }

    val trialLabel = when {
        PlanAccess.isPaidPlanActive(settings) -> copy.planAndTrial
        PlanAccess.isTrialActive(settings.trialStartedAt) ->
            copy.trialDaysLeft.replace("{n}", PlanAccess.trialDaysRemaining(settings.trialStartedAt).toString())
        else -> copy.pleasePayFirst
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                TapBookDrawer(
                    copy = copy,
                    current = route,
                    trialLabel = trialLabel,
                    onSelect = { dest, extra ->
                        scope.launch { drawerState.close() }
                        when (extra) {
                            "all" -> {
                                viewModel.setPeriod(PeriodFilter.ALL)
                                viewModel.goTo(Screen.HOME)
                            }
                            "report" -> {
                                showExport = true
                                viewModel.goTo(Screen.HOME)
                            }
                            else -> {
                                if (dest == Screen.ACCOUNT_SUMMARY || dest == Screen.NAMES || dest == Screen.NOTEBOOK) {
                                    viewModel.setPeriod(PeriodFilter.ALL)
                                }
                                viewModel.goTo(dest)
                            }
                        }
                    }
                )
            }
        }
    ) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (route) {
                            Screen.HOME -> if (staff) copy.livePayments else copy.appName
                            Screen.SETTINGS -> copy.settings
                            Screen.PLANS -> copy.plans
                            Screen.ACCOUNTS -> copy.accounts
                            Screen.ACCOUNT_SUMMARY -> copy.accountSummary
                            Screen.NAMES -> copy.transactionNames
                            Screen.NOTEBOOK -> copy.notebook
                            Screen.CALENDAR -> copy.calendar
                            Screen.CALCULATOR -> copy.cashCalculator
                            Screen.TRANSFER -> copy.transfer
                            Screen.HOW_TO -> copy.howToUse
                            else -> copy.appName
                        },
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (route == Screen.HOME) {
                            scope.launch { drawerState.open() }
                        } else {
                            viewModel.goTo(Screen.HOME)
                        }
                    }) {
                        Icon(
                            if (route == Screen.HOME) Icons.Filled.Menu else Icons.Filled.Menu,
                            contentDescription = "☰",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (!staff && !home.planUnlocked) {
                            showPayFirst = true
                        } else {
                            showExport = true
                        }
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = copy.exportPdf, tint = Color.White)
                    }
                    IconButton(onClick = { showOverflow = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "⋮", tint = Color.White)
                    }
                    DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                        DropdownMenuItem(text = { Text(copy.keywordSearch) }, onClick = {
                            showOverflow = false
                            viewModel.revealKeywordSearch()
                        })
                        DropdownMenuItem(text = { Text(copy.notes) }, onClick = {
                            showOverflow = false
                            viewModel.goTo(Screen.NOTEBOOK)
                        })
                        DropdownMenuItem(text = { Text(copy.date) }, onClick = {
                            showOverflow = false
                            viewModel.setPeriod(PeriodFilter.DAILY)
                            viewModel.goTo(Screen.HOME)
                        })
                        DropdownMenuItem(text = { Text(copy.selectDateRange) }, onClick = {
                            showOverflow = false
                            viewModel.goTo(Screen.CALENDAR)
                        })
                        DropdownMenuItem(text = { Text(copy.dateAscending) }, onClick = {
                            showOverflow = false
                            viewModel.setSortAscending(true)
                        })
                        DropdownMenuItem(text = { Text(copy.dateDescending) }, onClick = {
                            showOverflow = false
                            viewModel.setSortAscending(false)
                        })
                        DropdownMenuItem(text = { Text(copy.cashIn) }, onClick = {
                            showOverflow = false
                            if (!showIn) viewModel.toggleShowIn()
                            if (showOut) viewModel.toggleShowOut()
                        })
                        DropdownMenuItem(text = { Text(copy.cashOut) }, onClick = {
                            showOverflow = false
                            if (!showOut) viewModel.toggleShowOut()
                            if (showIn) viewModel.toggleShowIn()
                        })
                        DropdownMenuItem(text = { Text(copy.print) }, onClick = {
                            showOverflow = false
                            showExport = true
                        })
                        DropdownMenuItem(text = { Text(copy.yourNameAddress) }, onClick = {
                            showOverflow = false
                            showBusiness = true
                        })
                        DropdownMenuItem(text = { Text(copy.howToUse) }, onClick = {
                            showOverflow = false
                            viewModel.goTo(Screen.HOW_TO)
                        })
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = HeaderBlue,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                if (route == Screen.HOME) {
                    DirectionToggleBar(
                        copy = copy,
                        showIn = showIn,
                        showOut = showOut,
                        onToggleIn = viewModel::toggleShowIn,
                        onToggleOut = viewModel::toggleShowOut
                    )
                    TotalsBar(
                        copy = copy,
                        cashIn = home.cashInTotal,
                        cashOut = home.cashOutTotal,
                        currency = settings.currency
                    )
                }
                SponsorCarousel(
                    slides = sponsorSlides,
                    amharic = settings.languageCode == "am"
                )
                AdMobBannerSlot()
            }
        }
    ) { padding ->
        when (route) {
            Screen.HOME -> {
                Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                    if (!staff && !notifyGranted) {
                        NotifyAccessBanner(
                            copy = copy,
                            onOpen = { NotificationAccess.openSettings(context) }
                        )
                    }
                    if (!staff && !smsGranted) {
                        NotifyAccessBanner(
                            copy = copy.copy(
                                smsOff = copy.grantSms,
                                grantPermission = copy.grantSms
                            ),
                            onOpen = requestSms
                        )
                    }
                    HomeLedgerScreen(
                        copy = copy,
                        settings = settings,
                        mode = settings.mode,
                        period = period,
                        periodLabel = home.periodLabel,
                        previousBalance = home.previousBalance,
                        currency = settings.currency,
                        showIn = showIn,
                        showOut = showOut,
                        rows = home.rows,
                        trip = if (settings.mode == AppMode.TAXI) home.activeTrip else null,
                        viewOnly = staff,
                        planUnlocked = home.planUnlocked,
                        recordBlock = home.recordBlock,
                        onPayFirst = {
                            showPayFirst = true
                            viewModel.goTo(Screen.PLANS)
                        },
                        onUpgradePlan = { viewModel.goTo(Screen.PLANS) },
                        onMode = viewModel::setMode,
                        onPeriod = viewModel::setPeriod,
                        onShift = viewModel::shiftPeriod,
                        onToggleIn = viewModel::toggleShowIn,
                        onToggleOut = viewModel::toggleShowOut,
                        onStartTrip = viewModel::startTrip,
                        onEndTrip = viewModel::endTrip,
                        onSaveReason = viewModel::updateReason,
                        onDeleteTransaction = viewModel::deleteTransaction,
                        dateQuery = home.dateQuery,
                        onDateQuery = viewModel::setDateQuery,
                        onPickDay = viewModel::jumpToDay,
                        canShiftForward = home.canShiftForward,
                        showKeywordSearch = showKeyword,
                        onCloseSearch = viewModel::hideKeywordSearch,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Screen.SETTINGS -> {
                val members by viewModel.salesMembers.collectAsStateWithLifecycle()
                SettingsScreen(
                    copy = copy,
                    settings = settings,
                    notifyGranted = notifyGranted,
                    onMode = viewModel::setMode,
                    onCountry = viewModel::setCountry,
                    onLanguage = viewModel::setLanguage,
                    onToggleChannel = viewModel::toggleTrackedChannel,
                    onOpenNotificationAccess = { NotificationAccess.openSettings(context) },
                    onRequestSms = requestSms,
                    onPlans = { viewModel.goTo(Screen.PLANS) },
                    onLeaveWorkspace = viewModel::leaveWorkspace,
                    onCopied = viewModel::notifyCopied,
                    onRole = viewModel::setRole,
                    salesMembers = members,
                    onRefreshSalesMembers = viewModel::refreshSalesMembers,
                    onRemoveSalesMembers = viewModel::removeSalesMembers,
                    onFinancialReport = viewModel::exportFinancialReport,
                    onSwitchToCorporate = viewModel::switchToCorporate,
                    modifier = Modifier.padding(padding)
                )
            }
            Screen.PLANS -> PlansScreen(
                copy = copy,
                countryCode = settings.countryCode,
                languageCode = settings.languageCode,
                settings = settings,
                subscriptionStatus = com.tapbook.app.ui.billing.SubscriptionStore.status(
                    context,
                    settings
                ),
                checkout = checkout,
                proofRef = proofRef,
                paidAmount = paidAmount,
                receiverOnReceipt = receiverOnReceipt,
                receiptUri = receiptPreview,
                creditBalance = settings.creditBalance,
                lastOverpayment = settings.lastOverpayment,
                refundRequested = settings.refundRequested,
                onStartTrial = viewModel::startTrialWithPreference,
                onSubscribe = viewModel::subscribeWithPreference,
                onPay = viewModel::beginCheckout,
                onProofRef = viewModel::setProofRef,
                onPaidAmount = viewModel::setPaidAmount,
                onReceiverOnReceipt = viewModel::setReceiverOnReceipt,
                onAttachReceipt = { receiptPicker.launch("image/*") },
                onSubmitProof = viewModel::submitPlanProof,
                onDismissCheckout = { viewModel.dismissCheckout() },
                onRequestRefund = viewModel::requestRefund,
                onCopyPaymentDetail = viewModel::copyPaymentDetail,
                modifier = Modifier.padding(padding)
            )
            Screen.ONBOARDING -> Unit
            Screen.ACCOUNTS -> AccountsScreen(
                copy = copy,
                settings = settings,
                detected = detected,
                joinCodeInput = joinCodeInput,
                onToggleChannel = viewModel::toggleTrackedChannel,
                onToggleAccount = viewModel::toggleAccountKey,
                onAddAccount = viewModel::addManualAccount,
                onRole = viewModel::setRole,
                onJoinCodeChange = viewModel::setJoinCodeInput,
                onJoin = viewModel::joinWorkspace,
                onCopied = viewModel::notifyCopied,
                modifier = Modifier.padding(padding)
            )
            Screen.ACCOUNT_SUMMARY -> AccountSummaryScreen(
                copy = copy,
                currency = settings.currency,
                rows = home.rows,
                modifier = Modifier.padding(padding)
            )
            Screen.NAMES -> NamesScreen(copy, home.rows, Modifier.padding(padding))
            Screen.NOTEBOOK -> {
                val notebook by viewModel.notebookEntries.collectAsStateWithLifecycle()
                NotebookScreen(
                    copy = copy,
                    currency = settings.currency,
                    entries = notebook,
                    viewOnly = staff,
                    onAdd = viewModel::addNotebookEntry,
                    onDelete = viewModel::deleteNotebookEntry,
                    onCopyReport = viewModel::copyNotebookReport,
                    onShareReport = viewModel::shareNotebookReport,
                    modifier = Modifier.padding(padding)
                )
            }
            Screen.CALENDAR -> CalendarToolScreen(
                copy = copy,
                onPickDay = {
                    viewModel.jumpToDay(it)
                    viewModel.goTo(Screen.HOME)
                },
                modifier = Modifier.padding(padding)
            )
            Screen.CALCULATOR -> CalculatorScreen(copy, Modifier.padding(padding))
            Screen.TRANSFER -> TransferScreen(
                copy = copy,
                settings = settings,
                onCopied = viewModel::notifyCopied,
                modifier = Modifier.padding(padding)
            )
            Screen.HOW_TO -> HowToScreen(copy, Modifier.padding(padding))
        }
    }
    }

    if (showBusiness) {
        BusinessProfileDialog(
            copy = copy,
            name = bizName,
            address = bizAddress,
            onName = viewModel::setBusinessName,
            onAddress = viewModel::setBusinessAddress,
            onSave = {
                viewModel.saveBusinessProfile()
                showBusiness = false
            },
            onDismiss = { showBusiness = false }
        )
    }

    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = {
                AppUpdateChecker.skip(context, info.versionCode)
                updateInfo = null
            },
            title = { Text(copy.updateAvailable) },
            text = {
                val version = info.versionName.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                val extra = info.message.takeIf { it.isNotBlank() }?.let { "\n\n$it" }.orEmpty()
                Text(copy.updateAvailableBody + version + extra)
            },
            confirmButton = {
                TextButton(onClick = {
                    AppUpdateChecker.openDownload(context, info)
                    updateInfo = null
                }) { Text(copy.updateNow) }
            },
            dismissButton = {
                TextButton(onClick = {
                    AppUpdateChecker.skip(context, info.versionCode)
                    updateInfo = null
                }) { Text(copy.later) }
            }
        )
    }

    if (showPayFirst) {
        AlertDialog(
            onDismissRequest = { showPayFirst = false },
            title = { Text(copy.pleasePayFirst) },
            text = { Text(copy.pleasePayFirstBody) },
            confirmButton = {
                TextButton(onClick = {
                    showPayFirst = false
                    viewModel.goTo(Screen.PLANS)
                }) { Text(copy.payToContinue) }
            },
            dismissButton = {
                TextButton(onClick = { showPayFirst = false }) { Text(copy.cancel) }
            }
        )
    }

    if (showPlanLimit) {
        AlertDialog(
            onDismissRequest = { showPlanLimit = false },
            title = { Text(copy.planLimitTitle) },
            text = {
                Text(
                    when (planLimitKind) {
                        PlanAccess.RecordBlock.MONTHLY_LIMIT -> copy.monthlyLimitReached
                        else -> copy.dailyLimitReached
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPlanLimit = false
                    viewModel.goTo(Screen.PLANS)
                }) { Text(copy.upgradeToCorporate) }
            },
            dismissButton = {
                TextButton(onClick = { showPlanLimit = false }) { Text(copy.cancel) }
            }
        )
    }

    if (showUpgradeReports) {
        AlertDialog(
            onDismissRequest = { showUpgradeReports = false },
            title = { Text(copy.exportPdf) },
            text = { Text(copy.reportsCorporateOnly) },
            confirmButton = {
                TextButton(onClick = {
                    showUpgradeReports = false
                    viewModel.goTo(Screen.PLANS)
                }) { Text(copy.upgradeToCorporate) }
            },
            dismissButton = {
                TextButton(onClick = { showUpgradeReports = false }) { Text(copy.cancel) }
            }
        )
    }

    if (showExport) {
        ExportSheet(
            copy = copy,
            languageCode = settings.languageCode,
            countryCode = settings.countryCode,
            taxiMode = !staff && settings.mode == AppMode.TAXI,
            reportsEnabled = staff || home.canExportReports,
            professionalReportsEnabled = staff || home.canExportProfessionalReports,
            onExport = { options ->
                showExport = false
                viewModel.exportWithOptions(options)
            },
            onFinancialReport = if (staff || home.canExportProfessionalReports) {
                {
                    showExport = false
                    viewModel.exportFinancialReport()
                }
            } else {
                null
            },
            onUpgrade = {
                showExport = false
                viewModel.goTo(Screen.PLANS)
            },
            onDismiss = { showExport = false }
        )
    }

    closedTrip?.let { trip ->
        AlertDialog(
            onDismissRequest = { closedTrip = null },
            title = { Text(copy.tripEnded) },
            text = {
                Text(
                    "${copy.passengers}: ${trip.passengerCount}\n" +
                        "${copy.tripTotal}: ${Formatters.money(trip.totalAmount, trip.currency)}"
                )
            },
            confirmButton = {
                TextButton(onClick = { closedTrip = null }) { Text(copy.done) }
            }
        )
    }
}
