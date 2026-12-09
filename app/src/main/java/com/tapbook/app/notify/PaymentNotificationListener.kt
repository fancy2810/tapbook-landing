package com.tapbook.app.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.tapbook.app.TapBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Play-safe replacement for READ_SMS. Captures payment alerts from Messages
 * and bank/wallet apps. Bound by the system after the user grants notification access,
 * including after reboot.
 */
class PaymentNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        scanActive()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null) ingest(sbn)
    }

    fun scanActive() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        active.forEach { ingest(it) }
    }

    private fun ingest(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (NotificationPrivacy.shouldSkip(sbn.packageName)) return
        val flags = sbn.notification.flags
        if (flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) return
        val body = NotificationText.body(sbn)
        if (body.isBlank()) return
        val sender = NotificationText.title(sbn)
        if (com.tapbook.app.sms.UnauthorizedSenders.blocked(sender, body)) return
        val timestamp = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis()
        val app = applicationContext as? TapBookApp ?: return
        scope.launch {
            PaymentCapture.ingest(app, sender, body, timestamp)
        }
    }

    companion object {
        @Volatile
        var instance: PaymentNotificationListener? = null
            private set

        fun scanIfBound() {
            instance?.scanActive()
        }
    }
}
