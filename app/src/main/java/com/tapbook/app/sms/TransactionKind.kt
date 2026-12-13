package com.tapbook.app.sms

/**
 * Revenue/expense vs self-account movement.
 * TRANSFER must not inflate income or expense totals.
 */
enum class TransactionKind(val id: String) {
    NORMAL("normal"),
    TRANSFER("transfer");

    val isTransfer: Boolean get() = this == TRANSFER

    companion object {
        fun from(raw: String?): TransactionKind =
            if (raw.equals(TRANSFER.id, ignoreCase = true)) TRANSFER else NORMAL
    }
}
