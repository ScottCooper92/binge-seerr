package com.cooper.binge.companion.seerr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The splash holds until the restore has settled and, on a phone, the Discovery setting has been read. */
class SplashHoldTest {
    @Test
    fun `a phone holds while the setting is unread, and clears once it is read, on or off`() {
        assertTrue(splashHeld(restoreSettled = true, television = false, discoveryResolved = null))
        assertFalse(splashHeld(restoreSettled = true, television = false, discoveryResolved = true))
        assertFalse(splashHeld(restoreSettled = true, television = false, discoveryResolved = false))
    }

    @Test
    fun `a phone still waits for the connection restore once the setting is read`() {
        assertTrue(splashHeld(restoreSettled = false, television = false, discoveryResolved = false))
    }

    @Test
    fun `a television does not wait for the setting`() {
        assertFalse(splashHeld(restoreSettled = true, television = true, discoveryResolved = null))
        assertTrue(splashHeld(restoreSettled = false, television = true, discoveryResolved = null))
    }
}
