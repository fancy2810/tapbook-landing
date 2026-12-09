package com.tapbook.app.notify

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.tapbook.app.TapBookApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SmsInbox {

    fun canRead(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun canReceive(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun scanRecent(
        app: TapBookApp,
        sinceMs: Long = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
    ) {
        if (!canRead(app)) return
        val settings = app.repository.getSettings()
        if (!settings.isOwner) return
        withContext(Dispatchers.IO) {
            val uris = listOf(Telephony.Sms.Inbox.CONTENT_URI, Telephony.Sms.CONTENT_URI)
            val projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE
            )
            val seen = HashSet<String>()
            uris.forEach { uri ->
                runCatching {
                    app.contentResolver.query(
                        uri,
                        projection,
                        "${Telephony.Sms.DATE} >= ?",
                        arrayOf(sinceMs.toString()),
                        "${Telephony.Sms.DATE} DESC"
                    )?.use { cursor ->
                        val iAddr = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                        val iBody = cursor.getColumnIndex(Telephony.Sms.BODY)
                        val iDate = cursor.getColumnIndex(Telephony.Sms.DATE)
                        var n = 0
                        while (cursor.moveToNext() && n < 300) {
                            val sender = cursor.getString(iAddr).orEmpty()
                            val body = cursor.getString(iBody).orEmpty()
                            val date = cursor.getLong(iDate)
                            val key = "$sender|$date|${body.hashCode()}"
                            if (body.isNotBlank() && seen.add(key)) {
                                PaymentCapture.ingest(app, sender, body, date)
                            }
                            n++
                        }
                    }
                }
            }
        }
    }
}
