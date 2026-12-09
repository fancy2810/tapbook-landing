package com.tapbook.app.billing

import com.tapbook.app.sms.PaymentChannel

/**
 * Checkout hook. Core tracking never depends on a network call.
 * Replace [startCheckout] with Telebirr / card SDK calls when ready.
 */
class BillingManager {

    fun startCheckout(plan: Plan, channel: PaymentChannel): CheckoutIntent {
        return CheckoutIntent(
            plan = plan,
            channel = channel,
            instructions = buildInstructions(plan, channel)
        )
    }

    private fun buildInstructions(plan: Plan, channel: PaymentChannel): String {
        val dest = PaymentReceiverConfig.destination(channel)
        return PaymentReceiverConfig.steps(plan, channel, dest).joinToString("\n")
    }
}

data class CheckoutIntent(
    val plan: Plan,
    val channel: PaymentChannel,
    val instructions: String
)
