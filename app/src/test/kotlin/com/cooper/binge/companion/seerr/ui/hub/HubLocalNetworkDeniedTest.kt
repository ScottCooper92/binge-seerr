package com.cooper.binge.companion.seerr.ui.hub

import com.cooper.binge.companion.seerr.auth.SeerrConnectionHealth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The hub's problem page for a call the local-network permission refused, named by the connection's health and not guessed from the address (#3216). */
class HubLocalNetworkDeniedTest {
    @Test
    fun `the connection's reading becomes the hub's own problem`() {
        assertEquals(ConnectionHealth.LocalNetworkDenied, SeerrConnectionHealth.LocalNetworkDenied.toConnectionHealth())
    }

    @Test
    fun `an unreachable server stays unreachable, however local its address is`() {
        assertEquals(ConnectionHealth.Unreachable, SeerrConnectionHealth.Unreachable.toConnectionHealth())
    }

    @Test
    fun `it is a problem the hub shows in place of its dashboard`() {
        assertTrue(ConnectionHealth.LocalNetworkDenied.isProblem())
        assertFalse(ConnectionHealth.LocalNetworkDenied.showsDashboard())
    }
}
