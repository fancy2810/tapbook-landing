package com.tapbook.app.billing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Plan-receipt anti-fake / anti-duplicate rules.
 * Empty, previously used refs/hashes, and non-receipt images never unlock a plan.
 */
object ProofRules {

    fun isAcceptableRef(raw: String?): Boolean {
        return normalizeRef(raw).length >= 5
    }

    fun normalizeRef(raw: String?): String =
        raw.orEmpty().trim().uppercase().replace(Regex("[^A-Z0-9]"), "")

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun looksLikeImage(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val jpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        val png = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val webp = bytes.size > 11 &&
            bytes[0] == 0x52.toByte() && bytes[8] == 0x57.toByte() && bytes[9] == 0x45.toByte()
        return jpeg || png || webp
    }

    /**
     * Rejects tiny, solid-color, or unrelated photos. Receipt screenshots are
     * typically mid-size images with enough contrast from text and UI chrome.
     */
    fun looksLikeReceipt(bytes: ByteArray): Boolean {
        if (!looksLikeImage(bytes)) return false
        if (bytes.size < 12_000 || bytes.size > 12_000_000) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w < 240 || h < 240) return false
        val aspect = w.toFloat() / h.toFloat()
        if (aspect < 0.28f || aspect > 3.6f) return false
        val sample = BitmapFactory.Options().apply {
            inSampleSize = max(1, min(w, h) / 64)
        }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, sample) ?: return false
        return try {
            hasReceiptContrast(bmp)
        } finally {
            bmp.recycle()
        }
    }

    private fun hasReceiptContrast(bmp: Bitmap): Boolean {
        val stepX = max(1, bmp.width / 32)
        val stepY = max(1, bmp.height / 32)
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val c = bmp.getPixel(x, y)
                val lum = 0.299 * ((c shr 16) and 0xFF) +
                    0.587 * ((c shr 8) and 0xFF) +
                    0.114 * (c and 0xFF)
                sum += lum
                sumSq += lum * lum
                n++
                x += stepX
            }
            y += stepY
        }
        if (n < 16) return false
        val mean = sum / n
        val variance = (sumSq / n) - mean * mean
        return variance >= 180.0
    }

    /** JPEG EXIF capture time, or null when missing. */
    fun jpegTakenAt(bytes: ByteArray, cacheDir: File): Long? {
        val jpeg = bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        if (!jpeg) return null
        val tmp = File(cacheDir, "receipt-exif-${System.currentTimeMillis()}.jpg")
        return try {
            tmp.writeBytes(bytes)
            val exif = ExifInterface(tmp.absolutePath)
            val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                ?: return null
            SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(raw)?.time
        } catch (_: Exception) {
            null
        } finally {
            tmp.delete()
        }
    }
}
