package com.tapbook.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsMessage
import com.tapbook.app.TapBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Captures payment SMS that never produce a status-bar notification.
 * Complements [PaymentNotificationListener] for APK builds.
 */
class PaymentSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parsed = extract(intent) ?: return
        val app = context.applicationContext as? TapBookApp ?: return
        val pending = goAsync()
        scope.launch {
            try {
                PaymentCapture.ingest(app, parsed.first, parsed.second, parsed.third)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun extract(intent: Intent): Triple<String, String, Long>? {
            val messages = runCatching { Telephony.Sms.Intents.getMessagesFromIntent(intent) }
                .getOrNull()
                ?.filterNotNull()
                .orEmpty()
            if (messages.isNotEmpty()) {
                val sender = messages.first().displayOriginatingAddress.orEmpty()
                val body = messages.joinToString(separator = "") { it.displayMessageBody.orEmpty() }
                if (body.isBlank()) return null
                val timestamp = messages.maxOf { msg -> msg.timestampMillis.takeIf { it > 0L } ?: 0L }
                    .takeIf { it > 0L } ?: System.currentTimeMillis()
                return Triple(sender, body, timestamp)
            }
            val extras = intent.extras ?: return null
            val pdus = extras.get("pdus") as? Array<*> ?: return null
            val format = extras.getString("format")
            val fromPdus = pdus.mapNotNull { pdu ->
                val bytes = pdu as? ByteArray ?: return@mapNotNull null
                runCatching {
                    if (Build.VERSION.SDK_INT >= 23 && !format.isNullOrBlank()) {
                        SmsMessage.createFromPdu(bytes, format)
                    } else {
                        @Suppress("DEPRECATION")
                        SmsMessage.createFromPdu(bytes)
                    }
                }.getOrNull()
            }
            if (fromPdus.isEmpty()) return null
            val sender = fromPdus.first().displayOriginatingAddress.orEmpty()
            val body = fromPdus.joinToString(separator = "") { it.displayMessageBody.orEmpty() }
            if (body.isBlank()) return null
            val timestamp = fromPdus.maxOf { msg -> msg.timestampMillis.takeIf { it > 0L } ?: 0L }
                .takeIf { it > 0L } ?: System.currentTimeMillis()
            return Triple(sender, body, timestamp)
        }
    }
}
