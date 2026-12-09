package com.tapbook.app.sync

import com.tapbook.app.BuildConfig

/**
 * Values from local.properties → app/build.gradle.kts buildConfigField → BuildConfig.
 * SUPABASE_URL and SUPABASE_ANON_KEY (publishable sb_… or legacy eyJ… anon JWT).
 */
object SupabaseConfig {
    val url: String = BuildConfig.SUPABASE_URL
        .trim()
        .trimEnd('/')
        .removeSurrounding("\"")
        .removeSurrounding("'")

    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY
        .trim()
        .removeSurrounding("\"")
        .removeSurrounding("'")
        // Strip zero-width / BOM that paste sometimes inserts.
        .filterNot { it in "\uFEFF\u200B\u200C\u200D" }

    val configured: Boolean get() = url.startsWith("http") && anonKey.isNotBlank()

    /** Legacy anon/service_role JWTs (eyJ….….…). */
    val isLegacyJwt: Boolean
        get() {
            if (!anonKey.startsWith("eyJ")) return false
            return anonKey.count { it == '.' } >= 2
        }

    /** New platform keys — must go on apikey only, never Authorization: Bearer. */
    val isPublishableOrSecret: Boolean
        get() = anonKey.startsWith("sb_publishable_") || anonKey.startsWith("sb_secret_")

    /** Safe fingerprint for logs (never the full key). */
    fun keyFingerprint(): String {
        if (anonKey.isBlank()) return "(empty)"
        val prefix = when {
            isLegacyJwt -> "eyJ…JWT"
            isPublishableOrSecret -> anonKey.take(18) + "…"
            else -> "len=${anonKey.length}"
        }
        return prefix
    }
}
