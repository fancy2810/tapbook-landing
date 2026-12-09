package com.tapbook.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tapbook.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val message: String
)

object AppUpdateConfig {
    fun manifestUrl(): String {
        val override = BuildConfig.UPDATE_MANIFEST_URL.trim()
        if (override.startsWith("http")) return override
        val base = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        if (base.startsWith("http")) {
            return "$base/storage/v1/object/public/tapbook/version.json"
        }
        return ""
    }
}

/**
 * Self-contained startup check. Failures (offline, missing file, bad JSON)
 * are swallowed so ledger and sync never wait on this.
 */
object AppUpdateChecker {

    private const val PREFS = "tapbook_update"
    private const val SKIPPED = "skipped_version_code"

    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    fun check(context: Context): AppUpdateInfo? {
        val url = AppUpdateConfig.manifestUrl()
        if (!url.startsWith("http")) return null
        val remote = fetch(url) ?: return null
        if (remote.versionCode <= BuildConfig.VERSION_CODE) return null
        if (remote.apkUrl.isBlank()) return null
        val skipped = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(SKIPPED, 0)
        if (skipped >= remote.versionCode) return null
        return remote
    }

    fun skip(context: Context, versionCode: Int) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(SKIPPED, versionCode)
            .apply()
    }

    fun openDownload(context: Context, info: AppUpdateInfo): Boolean {
        val uri = runCatching { Uri.parse(info.apkUrl) }.getOrNull() ?: return false
        if (uri.scheme != "https" && uri.scheme != "http" && uri.scheme != "market") return false
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun fetch(url: String): AppUpdateInfo? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            parse(response.body?.string().orEmpty())
        }
    }.getOrNull()

    internal fun parse(body: String): AppUpdateInfo? {
        val obj = JSONObject(body.trim().ifBlank { return null })
        val code = jsonInt(obj, "versionCode", "version_code")
        if (code <= 0) return null
        val apk = listOf("apkUrl", "apk_url", "downloadUrl", "download_url", "url")
            .map { obj.optString(it) }
            .firstOrNull { it.startsWith("http") }
            .orEmpty()
        if (apk.isBlank()) return null
        return AppUpdateInfo(
            versionCode = code,
            versionName = obj.optString("versionName").ifBlank { obj.optString("version_name") },
            apkUrl = apk,
            message = obj.optString("message").ifBlank { obj.optString("notes") }
        )
    }

    private fun jsonInt(obj: JSONObject, vararg keys: String): Int {
        keys.forEach { key ->
            if (!obj.has(key)) return@forEach
            when (val value = obj.opt(key)) {
                is Number -> return value.toInt()
                is String -> value.toIntOrNull()?.let { return it }
            }
        }
        return 0
    }
}
