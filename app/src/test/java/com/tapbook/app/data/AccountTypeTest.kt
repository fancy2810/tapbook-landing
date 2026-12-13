package com.tapbook.app.data

import com.tapbook.app.data.local.entity.AccountType
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.DeviceRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTypeTest {

    @Test
    fun legacyAndUnknownValuesStayCorporate() {
        assertEquals(AccountType.CORPORATE, AccountType.from(null))
        assertEquals(AccountType.CORPORATE, AccountType.from(""))
        assertEquals(AccountType.CORPORATE, AccountType.from("garbage"))
        assertEquals(AccountType.PERSONAL, AccountType.from("personal"))
        assertEquals(AccountType.CORPORATE, AppSettingsEntity().account)
    }

    @Test
    fun personalOwnerCannotShareWorkspace() {
        val personal = AppSettingsEntity(accountType = AccountType.PERSONAL.name)
        assertTrue(personal.isPersonalAccount)
        assertFalse(personal.canShareWorkspace)
    }

    @Test
    fun corporateOwnerSharesWorkspace() {
        val corporate = AppSettingsEntity(accountType = AccountType.CORPORATE.name)
        assertFalse(corporate.isPersonalAccount)
        assertTrue(corporate.canShareWorkspace)
    }

    @Test
    fun staffNeverOwnsAWorkspace() {
        val staff = AppSettingsEntity(
            deviceRole = DeviceRole.STAFF.name,
            accountType = AccountType.CORPORATE.name
        )
        assertFalse(staff.canShareWorkspace)
    }
}
