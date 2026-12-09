package com.tapbook.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tapbook.app.TapBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) return
        val app = context.applicationContext as? TapBookApp ?: return
        NotificationAccess.ensureBound(context)
        app.syncManager.onBoot()
        PaymentNotificationListener.scanIfBound()
        app.watchSmsInbox()
        val pending = goAsync()
        scope.launch {
            try {
                SmsInbox.scanRecent(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
