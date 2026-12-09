package com.tapbook.app.sms

/**
 * Sources that must never enter the ledger, even if a similar bank is ticked.
 * CBE Connect (`-180`) is not CBE account SMS.
 */
object UnauthorizedSenders {

    fun blocked(sender: String, body: String = ""): Boolean {
        val s = sender.trim().lowercase()
        val hay = "$s ${body.lowercase()}"
        if (s == "-180" || s.endsWith("-180") || s.contains("-180")) return true
        if (s.replace(" ", "") in setOf("180", "cbeconnect", "cbe-connect")) return true
        if (hay.contains("cbe connect")) return true
        return false
    }
}
