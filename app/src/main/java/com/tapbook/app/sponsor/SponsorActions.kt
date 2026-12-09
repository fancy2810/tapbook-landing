package com.tapbook.app.sponsor

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object SponsorActions {

    fun open(context: Context, url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        val uri = Uri.parse(trimmed)
        val intent = when {
            trimmed.startsWith("tel:", ignoreCase = true) ->
                Intent(Intent.ACTION_DIAL, uri)
            else -> Intent(Intent.ACTION_VIEW, uri)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val browserUri = when {
                trimmed.startsWith("tg:", ignoreCase = true) ->
                    Uri.parse("https://t.me/${trimmed.substringAfter("tg:").trim().trimStart('/')}")
                trimmed.contains("t.me", ignoreCase = true) -> uri
                else -> null
            } ?: return
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, browserUri)
                        .addCategory(Intent.CATEGORY_BROWSABLE)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
