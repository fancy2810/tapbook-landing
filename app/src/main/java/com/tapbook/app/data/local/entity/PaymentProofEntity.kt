package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "payment_proofs",
    indices = [Index(value = ["proofKey"], unique = true)]
)
data class PaymentProofEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val proofKey: String,
    val planId: String,
    val channelId: String,
    val createdAt: Long
) {
    companion object {
        fun hashKey(sha256: String) = "hash:$sha256"
        fun refKey(normalizedRef: String) = "ref:$normalizedRef"
    }
}
