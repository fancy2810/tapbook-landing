package com.tapbook.app.billing

import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Reads name, amount, and optional transaction ID from a receipt screenshot.
 */
object ReceiptScan {

    data class Fields(
        val text: String = "",
        val amount: Double? = null,
        val ref: String? = null
    )

    suspend fun extract(bytes: ByteArray): Fields = withContext(Dispatchers.Default) {
        val fromOcr = ocr(bytes)
        parseFields(fromOcr)
    }

    fun parseFields(text: String): Fields {
        val cleaned = com.tapbook.app.sms.BalanceRedactor.strip(text)
        return Fields(
            text = cleaned,
            amount = extractAmount(cleaned),
            ref = extractRef(cleaned)
        )
    }

    private fun ocr(bytes: ByteArray): String {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return ""
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = Tasks.await(client.process(image), 6, TimeUnit.SECONDS)
            result.text.orEmpty()
        } catch (_: Exception) {
            ""
        } finally {
            runCatching { client.close() }
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun extractAmount(text: String): Double? {
        val lines = text.lines()
        val tagged = Regex(
            "(?i)(ETB|USD|Br|Birr|ብር)\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)" +
                "|([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)\\s*(ETB|USD|Br|Birr|ብር)"
        )
        tagged.findAll(text).forEach { match ->
            val surrounding = text.substring(
                (match.range.first - 24).coerceAtLeast(0),
                (match.range.last + 25).coerceAtMost(text.length)
            )
            if (com.tapbook.app.sms.BalanceRedactor.looksLikeAccountBalance(surrounding)) return@forEach
            val raw = match.groupValues.drop(1).firstOrNull { it.any { ch -> ch.isDigit() } } ?: return@forEach
            ReceiptVerifier.parseAmount(raw)?.let { return it }
        }
        for (line in lines) {
            if (com.tapbook.app.sms.BalanceRedactor.looksLikeAccountBalance(line)) continue
            Regex("[0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?").find(line)?.value?.let { raw ->
                ReceiptVerifier.parseAmount(raw)?.let { return it }
            }
        }
        return null
    }

    private fun extractRef(text: String): String? {
        val match = Regex(
            "(?i)(?:txn(?: id)?|trx(?: id)?|tn|transaction(?: id)?|receipt(?: id)?|ref(?:erence)?|ft)\\s*[:\\#\\-]?\\s*([A-Z0-9\\-]{5,24})"
        ).find(text) ?: return null
        val raw = match.groupValues.getOrNull(1) ?: return null
        return raw.takeIf { ProofRules.isAcceptableRef(it) }
    }
}
