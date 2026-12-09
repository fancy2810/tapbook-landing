package com.tapbook.app.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteTextTest {
    @Test
    fun keepsShortAmharicReason() {
        assertEquals("ደብተር", NoteText.clean("ደብተር"))
    }

    @Test
    fun stripsBoilerplate() {
        assertNull(NoteText.clean("Your balance is ETB 12"))
        assertNull(NoteText.clean("remaining balance 900"))
        assertEquals("ደብተር", NoteText.clean("ደብተር remaining balance 12"))
        assertEquals("charkol", NoteText.clean("Reason: charkol"))
    }
}
