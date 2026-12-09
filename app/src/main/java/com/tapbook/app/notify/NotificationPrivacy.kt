package com.tapbook.app.notify

/** Skip chat/social packages so personal messages never become ledger rows. */
object NotificationPrivacy {
    private val skip = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thoughtcrime.securesms",
        "com.facebook.orca",
        "com.facebook.mlite",
        "com.instagram.android",
        "com.twitter.android",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.aweme",
        "com.viber.voip",
        "com.imo.android.imoim",
        "com.discord",
        "com.snapchat.android",
        "com.tencent.mm"
    )

    fun shouldSkip(packageName: String): Boolean = packageName.lowercase() in skip
}
