package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Owner delete tombstones. Survives SMS/notification re-scans and prevents
 * resurrecting a payment that was intentionally removed.
 */
@Entity(
    tableName = "payment_delete_tombstones",
    indices = [Index(value = ["referenceKey"])]
)
data class PaymentDeleteTombstoneEntity(
    /** Canonical key: smsHash, or ref|amount, or a stable fallback. */
    @PrimaryKey val key: String,
    val smsHash: String = "",
    val referenceKey: String = "",
    val amount: Double = 0.0,
    val deletedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun keyFor(
            smsHash: String?,
            reference: String?,
            amount: Double,
            timestamp: Long,
            channelId: String,
            direction: String
        ): String {
            val hash = smsHash?.trim().orEmpty()
            if (hash.isNotBlank()) return "h:$hash"
            val ref = reference?.trim()?.uppercase().orEmpty()
            if (ref.length >= 5) return "r:$ref|${"%.2f".format(amount)}"
            return "t:$timestamp|${"%.2f".format(amount)}|$channelId|$direction"
        }

        fun referenceKey(reference: String?, amount: Double): String {
            val ref = reference?.trim()?.uppercase().orEmpty()
            if (ref.length < 5) return ""
            return "$ref|${"%.2f".format(amount)}"
        }

        fun fromTransaction(tx: TransactionEntity): PaymentDeleteTombstoneEntity {
            val refKey = referenceKey(tx.reference, tx.amount)
            return PaymentDeleteTombstoneEntity(
                key = keyFor(
                    smsHash = tx.smsHash,
                    reference = tx.reference,
                    amount = tx.amount,
                    timestamp = tx.timestamp,
                    channelId = tx.channelId,
                    direction = tx.direction
                ),
                smsHash = tx.smsHash.trim(),
                referenceKey = refKey,
                amount = tx.amount,
                deletedAt = System.currentTimeMillis()
            )
        }
    }
}
