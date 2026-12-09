package com.tapbook.app.billing

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

/**
 * Durable trial start. Survives process death and app restarts; the earliest
 * recorded timestamp always wins so the clock cannot be reset from the UI.
 */
object TrialClock {

    private const val PREFS = "tapbook_trial"
    private const val FALLBACK = "tapbook_trial_fallback"
    private const val KEY = "trial_started_at"

    fun read(context: Context): Long {
        val encrypted = securePrefs(context)?.getLong(KEY, 0L) ?: 0L
        val plain = plainPrefs(context).getLong(KEY, 0L)
        return listOf(encrypted, plain).filter { it > 0L }.minOrNull() ?: 0L
    }

    fun persistEarliest(context: Context, candidate: Long) {
        if (candidate <= 0L) return
        val current = read(context)
        val start = if (current > 0L) minOf(current, candidate) else candidate
        runCatching { securePrefs(context)?.edit()?.putLong(KEY, start)?.apply() }
        plainPrefs(context).edit().putLong(KEY, start).apply()
    }

    private fun securePrefs(context: Context): SharedPreferences? = runCatching {
        val key = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            PREFS,
            key,
            context.applicationContext,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrNull()

    private fun plainPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FALLBACK, Context.MODE_PRIVATE)
}
