package com.tapbook.app.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDigitsTest {

    @Test
    fun counterpartyMobileParenIsNotOwnerAccount() {
        // (2519****8651) is the recipient phone, not the monitored Telebirr account.
        assertNull(AccountDigits.extract("ወደ Zeleke Menju(2519****8651) ETB 80.00 ተከፍሏል"))
        assertTrue(
            AccountDigits.extractAll(
                "ወደ Zeleke Menju(2519****8651) ETB 80.00 ተከፍሏል",
                ownerOnly = false
            ).contains("8651")
        )
    }

    @Test
    fun extractsRealCbeTailFromAsteriskAndXMask() {
        assertEquals("1520", AccountDigits.extract("your account 1****1520 has been credited with ETB 5,000.00"))
        assertEquals("1520", AccountDigits.extract("your account 1xxxx1520 has been credited with ETB 5,000.00"))
        assertNull(AccountDigits.extract("your account xxxx has been credited with ETB 5,000.00"))
    }

    @Test
    fun extractsCbeFromAccountTailForCashOut() {
        val body = "transferred ETB 5,000.00 from account 1*********3645 to account 1*********5665 (Bikila Fufa Emana)"
        assertEquals("3645", AccountDigits.extractFromAccount(body))
        assertEquals("5665", AccountDigits.extractToAccount(body))
    }

    @Test
    fun extractsAmharaFourDigitTail() {
        assertEquals("8643", AccountDigits.extract("Amhara Bank A/C 99********8643 credited ETB 100.00"))
        assertTrue(AccountDigits.bodyMatches("Amhara Bank A/C 99********8643 credited ETB 100.00", "8643"))
    }

    @Test
    fun extractsBoaTwoDigitTail() {
        assertEquals("07", AccountDigits.extract("Bank of Abyssinia account 5******07 credited ETB 50.00"))
        assertTrue(AccountDigits.allows("abyssinia:07", "abyssinia", "07"))
        assertTrue(AccountDigits.bodyMatches("account 5******07 credited", "07"))
    }

    @Test
    fun matchesAwashFullAccountTrailingDigits() {
        val body = "Awash Bank 01320143486900/BANK credited ETB 200.00"
        assertTrue(AccountDigits.bodyMatches(body, "6900"))
        assertTrue(AccountDigits.allows("awash:6900", "awash", null, body))
        assertTrue(AccountDigits.allows("awash:486900", "awash", null, body))
    }

    @Test
    fun distinguishesTwoAbyssiniaTails() {
        assertEquals("1520", AccountDigits.extract("Bank of Abyssinia account ****1520 credited ETB 200"))
        assertEquals("2244", AccountDigits.extract("Bank of Abyssinia account ****2244 credited ETB 80"))
        assertEquals("...1520", AccountDigits.display("1520"))
        assertEquals("...2244", AccountDigits.display("2244"))
    }

    @Test
    fun selectedDigitsRestrictChannelAndMatchFlexibleLength() {
        val keys = "abyssinia:1520"
        assertTrue(AccountDigits.allows(keys, "abyssinia", "1520"))
        assertTrue(AccountDigits.allows(keys, "ABYSSINIA", "520"))
        assertFalse(AccountDigits.allows(keys, "abyssinia", "2244"))
        assertTrue(AccountDigits.allows("", "abyssinia", "2244"))
        assertTrue(AccountDigits.allows("telebirr:8651", "abyssinia", "1520"))
        assertTrue(AccountDigits.isRealSuffix("07"))
        assertTrue(AccountDigits.isRealSuffix("8643"))
    }

    @Test
    fun bankWithoutDigitFilterAllowsEveryAccount() {
        // Telebirr filtered; CBE / BOA / Awash have no digit keys → all accounts allowed.
        val keys = "telebirr:8651"
        assertFalse(AccountDigits.hasDigitFilter(keys, "cbe"))
        assertFalse(AccountDigits.hasDigitFilter(keys, "abyssinia"))
        assertTrue(AccountDigits.allows(keys, "cbe", null, "CBE credited ETB 100"))
        assertTrue(AccountDigits.allows(keys, "cbe", "9999", "CBE debited ETB 50"))
        assertTrue(AccountDigits.allows(keys, "abyssinia", "07", "BOA 5******07 credited"))
        assertTrue(AccountDigits.allows(keys, "awash", null, "Awash Bank transfer ETB 20"))
        assertFalse(AccountDigits.allows(keys, "telebirr", "900", "Telebirr received ETB 10"))
        assertTrue(AccountDigits.allows(keys, "telebirr", "8651", "Telebirr received ETB 10"))
    }
}
