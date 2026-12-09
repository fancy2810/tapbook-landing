package com.tapbook.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun parsesFlexibleJsonKeys() {
        val info = AppUpdateChecker.parse(
            """{"version_code":2,"version_name":"1.1.0","download_url":"https://example.com/tapbook.apk","notes":"Fixes"}"""
        )
        assertNotNull(info)
        assertEquals(2, info!!.versionCode)
        assertEquals("1.1.0", info.versionName)
        assertEquals("https://example.com/tapbook.apk", info.apkUrl)
        assertEquals("Fixes", info.message)
    }

    @Test
    fun rejectsInvalidManifest() {
        assertNull(AppUpdateChecker.parse("{}"))
        assertNull(AppUpdateChecker.parse("""{"versionCode":2}"""))
        assertNull(AppUpdateChecker.parse("not-json"))
    }
}
