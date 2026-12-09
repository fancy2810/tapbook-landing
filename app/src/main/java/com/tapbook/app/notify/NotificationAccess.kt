package com.tapbook.app.notify

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

object NotificationAccess {

    fun enabled(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun postNotificationsNeeded(): Boolean = Build.VERSION.SDK_INT >= 33

    fun ensureBound(context: Context) {
        if (!enabled(context)) return
        PaymentNotificationListener.scanIfBound()
    }
}
