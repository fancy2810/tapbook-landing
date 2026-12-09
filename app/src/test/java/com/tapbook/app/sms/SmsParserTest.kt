package com.tapbook.app.sms

import com.tapbook.app.notify.PaymentCapture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParserTest {

    @Test
    fun telebirrIncomingWithReason() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "You have received ETB 250.00 from KEBEDE ALEMU 0912345678. Reason: Shoes. Your balance is ETB 1,200.00. TN: CHG12345"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(250.00, parsed.amount, 0.001)
        assertEquals("ETB", parsed.currency)
        assertEquals(PaymentChannel.TELEBIRR, parsed.channel)
        assertTrue(parsed.payerName!!.contains("KEBEDE"))
        assertEquals("Shoes", parsed.reason)
        assertEquals("CHG12345", parsed.reference)
    }

    @Test
    fun cbeBirrIncoming() {
        val parsed = SmsParser.parse(
            sender = "CBEBIRR",
            body = "CBE Birr: ETB 100.00 received from 0911223344. Transaction ID: BR998877"
        )
        assertNotNull(parsed)
        assertEquals(100.00, parsed!!.amount, 0.001)
        assertEquals(PaymentChannel.CBE_BIRR, parsed.channel)
    }

    @Test
    fun cbeCreditIgnoresDebit() {
        val credit = SmsParser.parse(
            sender = "CBE",
            body = "Dear Customer, your account 1xxxx1234 has been credited with ETB 5,000.00 on 19-Nov-2024. Sender: ABC TRADING."
        )
        assertNotNull(credit)
        assertEquals(5000.00, credit!!.amount, 0.001)
        assertEquals(PaymentChannel.CBE, credit.channel)

        val debit = SmsParser.parse(
            sender = "CBE",
            body = "Dear Customer, your account has been debited with ETB 50.00. You have sent to 0911xxxxxx."
        )
        assertNotNull(debit)
        assertEquals(TxDirection.CASH_OUT, debit!!.direction)
    }

    @Test
    fun cbeOutboundTransferIsCashOutWithParenRecipient() {
        val body =
            "You have successfully transferred ETB 5,000.00 from account 1*********3645 " +
                "to account 1*********5665 (Bikila Fufa Emana). " +
                "Service charge of ETB 1.00 and VAT(15%) of ETB 0.15 and Disaster Recovery(5%) of 0.05 " +
                "with total of ETB 5,001.20. Thank you for banking with CBE. https://www.combanketh.et"
        val parsed = SmsParser.parse(sender = "CBE", body = body)
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_OUT, parsed.direction)
        assertEquals(PaymentChannel.CBE, parsed.channel)
        assertEquals(5000.00, parsed.amount, 0.001)
        assertEquals("ETB", parsed.currency)
        assertEquals("Bikila Fufa Emana", parsed.payerName)
        assertEquals("3645", parsed.accountSuffix)
        assertTrue(parsed.reason == null || !parsed.reason.equals("null", true))
    }

    @Test
    fun cbeIncomingParenSenderName() {
        val parsed = SmsParser.parse(
            sender = "CBE",
            body = "Dear Customer, your account 1xxxx3645 has been credited with ETB 250.00 from account 1xxxx1111 (Hani Ahmed Mussa). TN: CBEIN9911"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_IN, parsed.direction)
        assertEquals("Hani Ahmed Mussa", parsed.payerName)
        assertEquals(250.00, parsed.amount, 0.001)
    }

    @Test
    fun telebirrCashOutExtractsRecipientNotSender() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "You have sent ETB 120.00 ወደ KEBEDE ALEMU(0912345678). Reason: charkol and endomin. TN: OUT99881"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_OUT, parsed.direction)
        assertEquals("KEBEDE ALEMU", parsed.payerName)
        assertEquals("charkol and endomin", parsed.reason)
        assertEquals(120.00, parsed.amount, 0.001)
    }

    @Test
    fun telebirrCashOutZelekeMenjuNameOnly() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "ወደ Zeleke Menju(2519****8651) ETB 80.00 ተከፍሏል. Reason: charkol and endomin. TN: ZX112233"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_OUT, parsed.direction)
        assertEquals("Zeleke Menju", parsed.payerName)
        assertEquals("charkol and endomin", parsed.reason)
        assertFalse(parsed.payerName!!.contains("2519"))
        // Recipient mobile tail is not the monitored account id.
        assertTrue(parsed.accountSuffix.isNullOrBlank())
    }

    @Test
    fun telebirrAmharicTransferFromOwnAccountIsCashOut() {
        val parsed = SmsParser.parse(
            sender = "127",
            body = "ከቴሌ ብር አካውንትዎ ETB 350.00 ወደ Bank of Abyssinia አስተላልፈዋል:: የግብይት መለያ: TRX998877. 19-Nov-2024 14:22"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_OUT, parsed.direction)
        assertEquals(350.00, parsed.amount, 0.001)
        assertEquals(PaymentChannel.TELEBIRR, parsed.channel)
        assertEquals("TRX998877", parsed.reference)
        assertTrue(
            parsed.payerName.isNullOrBlank() ||
                parsed.payerName!!.contains("Abyssinia", ignoreCase = true)
        )
    }

    @Test
    fun telebirrIncomingFromUntickedBankStillCashInOnTrackedTelebirr() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "ቴሌ ብር አካውንትዎ ETB 120.00 ተቀብለዋል ከ Amhara Bank. TN: IN778899"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_IN, parsed.direction)
        assertEquals(PaymentChannel.TELEBIRR, parsed.channel)
        assertEquals(120.00, parsed.amount, 0.001)
    }

    @Test
    fun inboundTransferWordingNeverFlipsTelebirrCreditToCashOut() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "You have received ETB 500.00 transfer of funds from Amhara Bank to your Telebirr account. TN: INBOUND01"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_IN, parsed.direction)
        assertEquals(PaymentChannel.TELEBIRR, parsed.channel)
        assertEquals(500.00, parsed.amount, 0.001)
        assertFalse(parsed.payerName.equals("null", ignoreCase = true))
    }

    @Test
    fun transferredToYourTelebirrIsCashIn() {
        val parsed = SmsParser.parse(
            sender = "127",
            body = "ETB 200.00 transferred to your Telebirr account from Bank of Abyssinia. TN: BOAIN002"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(TxDirection.CASH_IN, parsed.direction)
        assertEquals(PaymentChannel.TELEBIRR, parsed.channel)
    }

    @Test
    fun nameAndNoteNeverStoreLiteralNull() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "You have received ETB 10.00. TN: CLEANREF1"
        )
        assertNotNull(parsed)
        parsed!!
        assertTrue(parsed.payerName == null || !parsed.payerName.equals("null", true))
        assertTrue(parsed.reason == null || !parsed.reason.equals("null", true))
        assertEquals("CLEANREF1", parsed.reference)
    }

    @Test
    fun smsAndNotificationFingerprintsMatchOnReference() {
        val sms = SmsParser.parse(
            "TELEBIRR",
            "You have received ETB 90.00 from Abebe. TN: SAMEREF01. Balance ETB 500.00"
        )!!
        val nls = SmsParser.parse(
            "Telebirr",
            "You have received ETB 90.00 from Abebe. TN: SAMEREF01"
        )!!
        val a = PaymentFingerprint.of(sms, "full sms body unused when ref present", 1_700_000_000_000L)
        val b = PaymentFingerprint.of(nls, "short nls", 1_700_000_090_000L)
        assertEquals(a, b)
    }

    @Test
    fun cbeConnectMinus180IsUnauthorized() {
        assertTrue(UnauthorizedSenders.blocked("-180", "You received ETB 10.00"))
        assertTrue(UnauthorizedSenders.blocked("CBE Connect", "credited ETB 20"))
        assertNull(
            com.tapbook.app.notify.PaymentCapture.parse(
                "-180",
                "Dear customer you received ETB 50.00 from Abebe"
            )
        )
    }

    @Test
    fun telebirrAccountLabelIsNotStoredAsName() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "ቴሌ ብር አካውንትዎ ETB 50.00 ተቀብለዋል ከ Zeleke Menju(2519****8651). Reason: charkol. TN: IN445566"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals("Zeleke Menju", parsed.payerName)
        assertFalse(parsed.payerName!!.contains("ቴሌ"))
        assertEquals("charkol", parsed.reason)
    }

    @Test
    fun pinErrorCall126IsNotATransaction() {
        assertNull(
            SmsParser.parse(
                sender = "TELEBIRR",
                body = "ይቅርታ፤ ያስገቡት የሚስጥር ቁጥር ትክክል አይደለም። ወደ 126 ይደውሉ"
            )
        )
        assertNull(
            SmsParser.parse(
                sender = "127",
                body = "Wrong PIN. Please try again or call 126."
            )
        )
        assertNull(
            PaymentCapture.parse("TELEBIRR", "ወደ 126 ይደውሉ")
        )
    }

    @Test
    fun otpAndPromoAreNotTransactions() {
        assertNull(SmsParser.parse("CBE", "Your OTP is 482911. Do not share this code."))
        assertNull(SmsParser.parse("TELEBIRR", "Congratulations! Buy airtime and data bundle today."))
    }

    @Test
    fun realTransferWithHelplineFooterKeepsPaymentAmount() {
        val parsed = SmsParser.parse(
            sender = "TELEBIRR",
            body = "You have received ETB 250.00 from KEBEDE ALEMU. Reason: Shoes. TN: CHG12345. For help call 126."
        )
        assertNotNull(parsed)
        assertEquals(250.00, parsed!!.amount, 0.001)
        assertEquals(TxDirection.CASH_IN, parsed.direction)
    }

    @Test
    fun currencyAloneIsNotGuessedAsCashIn() {
        assertNull(SmsParser.parse("SMS", "Please keep ETB 126 ready at the counter."))
    }

    @Test
    fun unnamedHelplineAmountIsRejected() {
        assertTrue(
            TransactionGuard.looksLikeFalseHelplineEntry(126.0, "ወደ 126 ይደውሉ", null, null)
        )
        assertTrue(TransactionGuard.looksLikeFalseHelplineEntry(126.0, "", null, null))
        assertFalse(
            TransactionGuard.looksLikeFalseHelplineEntry(126.0, "You have received ETB 126.00 from Abebe", "Abebe", "TN1")
        )
    }

    @Test
    fun abyssiniaCreditIgnoresRemainingAndKeepsTail() {
        val parsed = SmsParser.parse(
            sender = "BOA",
            body = "Dear Customer, Bank of Abyssinia A/C 1xxxx1520 is credited with ETB 200.00. Your remaining balance is ETB 5,000.00"
        )
        assertNotNull(parsed)
        parsed!!
        assertEquals(200.00, parsed.amount, 0.001)
        assertEquals("ETB", parsed.currency)
        assertEquals(PaymentChannel.ABYSSINIA, parsed.channel)
        assertEquals("1520", parsed.accountSuffix)
        assertEquals(TxDirection.CASH_IN, parsed.direction)
    }

    @Test
    fun abyssiniaTwoDigitMaskDetectedAndMatched() {
        val body = "Dear Customer, your BOA A/C 5******07 is credited with ETB 80.00"
        val parsed = SmsParser.parse(sender = "BOA ALERT", body = body)
        assertNotNull(parsed)
        parsed!!
        assertEquals(PaymentChannel.ABYSSINIA, parsed.channel)
        assertEquals("07", parsed.accountSuffix)
        assertEquals(80.00, parsed.amount, 0.001)
        assertTrue(AccountDigits.allows("abyssinia:07", "abyssinia", parsed.accountSuffix, body))
        assertEquals("BOA", PaymentChannel.ABYSSINIA.ledgerLabel)
    }

    @Test
    fun internationalPaypal() {
        val parsed = SmsParser.parse(
            sender = "PayPal",
            body = "You received $20.00 USD from Jane Cooper. Note: Pasta"
        )
        assertNotNull(parsed)
        assertEquals(20.00, parsed!!.amount, 0.001)
        assertEquals("USD", parsed.currency)
        assertEquals(PaymentChannel.PAYPAL, parsed.channel)
        assertEquals("Pasta", parsed.reason)
    }
}
