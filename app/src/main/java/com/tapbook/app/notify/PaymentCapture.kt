package com.tapbook.app.notify

import com.tapbook.app.R
import com.tapbook.app.TapBookApp
import com.tapbook.app.sms.ParsedPayment
import com.tapbook.app.sms.PaymentNotifier
import com.tapbook.app.sms.SmsParser
import java.text.NumberFormat
import java.util.Locale

object PaymentCapture {

    suspend fun ingest(
        app: TapBookApp,
        sender: String,
        body: String,
        timestamp: Long
    ): Boolean {
        val bodyClean = com.tapbook.app.sms.BalanceRedactor.strip(body).ifBlank { body }
        val parsed = parse(sender, bodyClean) ?: parse(sender, body) ?: return false
        val inserted = app.repository.recordPayment(parsed, bodyClean, timestamp)
        if (inserted <= 0) {
            notifyPlanLimitIfNeeded(app, timestamp)
            return false
        }
        notify(app, parsed)
        // Push to public.payments under the Owner join_code workspace (ETB).
        app.syncManager.syncAfterOwnerCapture()
        return true
    }

    private suspend fun notifyPlanLimitIfNeeded(app: TapBookApp, at: Long) {
        val block = app.repository.currentRecordBlock(at) ?: return
        if (block != com.tapbook.app.billing.PlanAccess.RecordBlock.DAILY_LIMIT &&
            block != com.tapbook.app.billing.PlanAccess.RecordBlock.MONTHLY_LIMIT
        ) {
            return
        }
        val lang = app.repository.getSettings().languageCode
        val copy = com.tapbook.app.localization.UiCopy.forLanguage(lang)
        val body = when (block) {
            com.tapbook.app.billing.PlanAccess.RecordBlock.DAILY_LIMIT -> copy.dailyLimitReached
            com.tapbook.app.billing.PlanAccess.RecordBlock.MONTHLY_LIMIT -> copy.monthlyLimitReached
            else -> return
        }
        PaymentNotifier.show(
            context = app,
            title = copy.planLimitTitle,
            body = body
        )
    }

    fun parse(sender: String, body: String): ParsedPayment? {
        if (com.tapbook.app.sms.UnauthorizedSenders.blocked(sender, body)) return null
        if (com.tapbook.app.sms.TransactionGuard.isNonTransaction(body)) return null
        return SmsParser.parse(sender, body)
            ?: SmsParser.parse(sender, "$sender\n$body")
    }

    private fun notify(app: TapBookApp, parsed: ParsedPayment) {
        val amount = NumberFormat.getNumberInstance(Locale.getDefault())
            .apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
            .format(parsed.amount)
        val who = parsed.payerName ?: parsed.channel.displayName
        PaymentNotifier.show(
            context = app,
            title = app.getString(R.string.notification_title),
            body = "$who · $amount ${parsed.currency} · ${parsed.channel.displayName}"
        )
    }
}
