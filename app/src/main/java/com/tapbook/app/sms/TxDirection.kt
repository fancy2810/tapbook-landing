package com.tapbook.app.sms

enum class TxDirection(val id: String) {
    CASH_IN("in"),
    CASH_OUT("out");

    val isIn: Boolean get() = this == CASH_IN

    companion object {
        fun fromId(raw: String?): TxDirection =
            if (raw.equals(CASH_OUT.id, ignoreCase = true) ||
                raw.equals("out", true) ||
                raw.equals("debit", true)
            ) {
                CASH_OUT
            } else {
                CASH_IN
            }
    }
}
