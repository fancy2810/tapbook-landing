package com.tapbook.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import com.tapbook.app.billing.BillingManager
import com.tapbook.app.data.local.TapBookDatabase
import com.tapbook.app.data.repository.TapBookRepository
import com.tapbook.app.notify.SmsInbox
import com.tapbook.app.notify.SmsInboxObserver
import com.tapbook.app.pdf.PdfReportGenerator
import com.tapbook.app.sms.PaymentNotifier
import com.tapbook.app.sponsor.SponsorStore
import com.tapbook.app.sync.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TapBookApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private var smsObserver: SmsInboxObserver? = null

    val database: TapBookDatabase by lazy { TapBookDatabase.create(this) }
    val repository: TapBookRepository by lazy { TapBookRepository(database) }
    val sponsorStore: SponsorStore by lazy { SponsorStore(database.sponsorDao()) }
    val billing: BillingManager by lazy { BillingManager() }
    val pdf: PdfReportGenerator by lazy { PdfReportGenerator() }
    val syncManager: SyncManager by lazy { SyncManager(this) }

    override fun onCreate() {
        super.onCreate()
        PaymentNotifier.ensureChannel(this)
        appScope.launch { runCatching { sponsorStore.seedBuiltIns() } }
        syncManager.registerNetworkCallback()
        syncManager.refreshSponsors()
        appScope.launch {
            val settings = runCatching { repository.getSettings() }.getOrNull() ?: return@launch
            if (settings.isOwner && settings.onboardingComplete) {
                runCatching { repository.purgeRemoteReplicasIfOwner() }
                runCatching { syncManager.ensureOwnerWorkspace() }
                runCatching { syncManager.flush() }
            } else if (settings.isStaff) {
                runCatching { syncManager.pull() }
            }
        }
        watchSmsInbox()
    }

    fun watchSmsInbox() {
        if (!SmsInbox.canRead(this)) return
        if (smsObserver == null) {
            val observer = SmsInboxObserver(this, mainHandler)
            smsObserver = observer
            contentResolver.registerContentObserver(Telephony.Sms.Inbox.CONTENT_URI, true, observer)
            contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
        }
        scanOwnerInbox()
    }

    fun scanOwnerInbox() {
        appScope.launch { runCatching { SmsInbox.scanRecent(this@TapBookApp) } }
    }
}
