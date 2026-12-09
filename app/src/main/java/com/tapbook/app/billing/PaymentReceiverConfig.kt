package com.tapbook.app.billing

import com.tapbook.app.sms.PaymentChannel

/**
 * Central place to set who receives plan payments.
 * Replace the example values before publishing — TapBook never auto-debits.
 */
object PaymentReceiverConfig {
    const val RECEIVER_NAME = "sisay taye"
    const val TELEBIRR_NUMBER = "0921261754"
    const val CBE_ACCOUNT = "1000011633645"
    const val CBE_BIRR_NUMBER = "0921261754"
    const val BANK_NAME = "Commercial Bank of Ethiopia"
    const val BANK_ACCOUNT = "1000011633645"
    const val MPESA_NUMBER = ""

    data class Destination(
        val label: String,
        val account: String
    )

    fun planPaymentChannels(): List<PaymentChannel> = listOf(
        PaymentChannel.TELEBIRR,
        PaymentChannel.CBE_BIRR,
        PaymentChannel.CBE
    )

    fun destination(channel: PaymentChannel): Destination {
        return when (channel) {
            PaymentChannel.TELEBIRR -> Destination("Telebirr", TELEBIRR_NUMBER)
            PaymentChannel.CBE_BIRR -> Destination("CBE Birr", CBE_BIRR_NUMBER)
            PaymentChannel.CBE -> Destination("CBE account", CBE_ACCOUNT)
            PaymentChannel.MPESA -> Destination("M-Pesa", MPESA_NUMBER)
            PaymentChannel.ABYSSINIA,
            PaymentChannel.AMHARA,
            PaymentChannel.AWASH,
            PaymentChannel.OROMIA,
            PaymentChannel.SIINQEE,
            PaymentChannel.OTHER_ET,
            PaymentChannel.GENERIC_BANK -> Destination("$BANK_NAME account", BANK_ACCOUNT)
            else -> Destination("Account", BANK_ACCOUNT)
        }
    }

    fun steps(plan: Plan, channel: PaymentChannel, dest: Destination): List<String> {
        return listOf(
            "Open ${channel.displayName} and send exactly ${plan.priceLabel} to ${dest.account}.",
            "Receiver name must match: $RECEIVER_NAME.",
            "No auto-pay — complete the transfer yourself.",
            "Attach the confirmation screenshot. Transaction ID is optional. Name and amount on the receipt must match this receiver."
        )
    }
}
