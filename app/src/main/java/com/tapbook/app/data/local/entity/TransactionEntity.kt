package com.tapbook.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Amount, payer, channel, and timestamp are write-once. Only [reason] may change. */
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["smsHash"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["tripId"]),
        Index(value = ["reference"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val amount: Double,
    val currency: String,
    val payerName: String?,
    val payerPhone: String?,
    val senderId: String,
    val channelId: String,
    val reason: String?,
    val reference: String?,
    val tripId: Long?,
    val mode: String,
    val rawSms: String,
    val smsHash: String,
    val syncedAt: Long? = null,
    val remoteId: String? = null,
    /** `local` = captured on this owner device; `remote` = replica for staff. */
    val source: String = SOURCE_LOCAL,
    /** `in` cash in, `out` cash out. Single counterparty lives in [payerName]. */
    val direction: String = "in",
    val accountSuffix: String = ""
) {
    val isCashIn: Boolean get() = !direction.equals("out", ignoreCase = true)

    /** Single display name: counterparty, else phone, else transaction reference — never "null". */
    val counterpartyName: String
        get() = com.tapbook.app.sms.CounterpartyNames.display(payerName, payerPhone, reference)

    companion object {
        const val SOURCE_LOCAL = "local"
        const val SOURCE_REMOTE = "remote"
    }
}
