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
        Index(value = ["reference"]),
        Index(value = ["transferGroupId"])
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
    val accountSuffix: String = "",
    /** [com.tapbook.app.sms.TransactionKind] id — `transfer` is self-account movement. */
    val txKind: String = com.tapbook.app.sms.TransactionKind.NORMAL.id,
    /** Peer bank/wallet label for transfers (e.g. Telebirr). */
    val transferPeer: String = "",
    /** Shared id linking the cash-out and cash-in legs of one transfer. */
    val transferGroupId: String? = null
) {
    val isCashIn: Boolean get() = !direction.equals("out", ignoreCase = true)

    val kind: com.tapbook.app.sms.TransactionKind
        get() = com.tapbook.app.sms.TransactionKind.from(txKind)

    val isTransfer: Boolean
        get() = kind.isTransfer ||
            com.tapbook.app.sms.TransferDetector.looksLikeStored(txKind, payerName, reason)

    /** Counts toward Total Income (excludes self-transfers). */
    val isRevenue: Boolean get() = isCashIn && !isTransfer

    /** Counts toward Total Expenses (excludes self-transfers). */
    val isExpense: Boolean get() = !isCashIn && !isTransfer

    /** Single display name: counterparty, else phone, else transaction reference — never "null". */
    val counterpartyName: String
        get() = when {
            isTransfer -> com.tapbook.app.sms.TransferDetector.displayLabel(
                transferPeer.ifBlank { null }
            )
            else -> com.tapbook.app.sms.CounterpartyNames.display(payerName, payerPhone, reference)
        }

    companion object {
        const val SOURCE_LOCAL = "local"
        const val SOURCE_REMOTE = "remote"
    }
}
