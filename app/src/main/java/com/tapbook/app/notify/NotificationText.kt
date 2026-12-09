package com.tapbook.app.notify

import android.app.Notification
import android.service.notification.StatusBarNotification

object NotificationText {

    fun title(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras
        return extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            .ifBlank { extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString().orEmpty() }
            .ifBlank { sbn.packageName }
    }

    fun body(sbn: StatusBarNotification): String {
        val extras = sbn.notification.extras
        val parts = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
        ).map { it.trim() }.filter { it.isNotEmpty() }
        return parts.distinct().joinToString("\n")
    }
}
