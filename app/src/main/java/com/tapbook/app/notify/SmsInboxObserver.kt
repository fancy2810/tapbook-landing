package com.tapbook.app.notify

import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import com.tapbook.app.TapBookApp

/**
 * Picks up inbox inserts even when the carrier/OEM never shows a banner
 * and never delivers [android.provider.Telephony.Sms.Intents.SMS_RECEIVED_ACTION].
 */
class SmsInboxObserver(
    private val app: TapBookApp,
    handler: Handler
) : ContentObserver(handler) {

    override fun onChange(selfChange: Boolean) {
        onChange(selfChange, null)
    }

    override fun onChange(selfChange: Boolean, uri: Uri?) {
        app.scanOwnerInbox()
    }
}
