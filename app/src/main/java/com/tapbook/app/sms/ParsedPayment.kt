package com.tapbook.app.sms

data class ParsedPayment(
    val amount: Double,
    val currency: String,
    val payerName: String?,
    val payerPhone: String?,
    val channel: PaymentChannel,
    val reason: String?,
    val reference: String?,
    val senderId: String,
    val direction: TxDirection = TxDirection.CASH_IN,
    val accountSuffix: String? = null,
    val isTransfer: Boolean = false,
    val transferPeer: String? = null
)
