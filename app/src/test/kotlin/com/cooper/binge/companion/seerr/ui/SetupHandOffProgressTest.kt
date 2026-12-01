package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.handoff.HandOffProgress
import com.cooper.binge.companion.seerr.handoff.HandOffStatus
import com.cooper.binge.companion.seerr.handoff.toStatus
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.ui.tv.setupAddress
import com.cooper.binge.companion.seerr.ui.tv.setupNotSetUp
import com.cooper.binge.companion.seerr.ui.tv.setupSignIn
import com.cooper.homelab.core.presentation.connect.ConnectState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** What the phone's page hears about an address that waits on the TV: its plain-HTTP opt-in (#907), or its user going on (#1084). */
class SetupHandOffProgressTest {
    private fun address(
        serverUrl: String = "http://example.com:5055",
        insecure: Boolean = true,
        cleartextAllowed: Boolean = false,
        isInspecting: Boolean = false,
        error: SetupError? = null,
    ) = setupAddress(serverUrl, insecure, isInspecting, error, cleartextAllowed).state as ConnectState.Address

    private fun ConnectState<SetupServer>.progress(
        received: Boolean = false,
        failed: Boolean = false,
        attempts: Int = 0,
    ) = toHandOffProgress(received = received, failed = failed, attempts = attempts, saved = true)

    @Test
    fun `a received public plain-HTTP address asks the page to confirm on the TV`() {
        assertEquals(HandOffProgress.ConfirmOnTv, address().progress(received = true))
        assertEquals(HandOffStatus.CONFIRM, HandOffProgress.ConfirmOnTv.toStatus().state)
        assertFalse("the page offers no form while the TV decides", HandOffProgress.ConfirmOnTv.acceptsAddress)
    }

    @Test
    fun `a typed address, or one being read, waits on nothing on the TV`() {
        assertEquals(HandOffProgress.Waiting, address(cleartextAllowed = true).progress(received = false))
        assertFalse(address().awaitingCleartextConsent(received = false))
        assertEquals(HandOffProgress.Checking, address(isInspecting = true).progress(received = true))
    }

    /** #1084: any address a phone sent waits for the TV's user, not only a plain-HTTP one. */
    @Test
    fun `a received address waits on the TV until it is read, and a failed one offers the form again`() {
        val lan = address(serverUrl = "http://192.168.1.10:5055", insecure = false)
        assertEquals(HandOffProgress.ConfirmOnTv, lan.progress(received = true))
        val failed = address(serverUrl = "http://192.168.1.10:5055", insecure = false, error = SetupError.Unreachable)
        assertFalse(failed.awaitingConfirm(received = true))
        assertEquals(HandOffProgress.Failed, failed.progress(received = true, failed = true))
    }

    /** #1991: the server was reached, so the phone's page must not say it could not be. */
    @Test
    fun `a server that is not set up is its own state for the phone, not a failed address`() {
        val server =
            SetupServer("http://192.168.1.5:5055/", "Seerr", SeerrVariant.Seerr, null, null, emptyList(), false, null, setUp = false)
        val notSetUp = setupNotSetUp(server).state

        assertEquals(HandOffProgress.NotSetUp, notSetUp.progress(received = true, attempts = 1))
        assertEquals(HandOffStatus.NOT_SET_UP, HandOffProgress.NotSetUp.toStatus().state)
    }

    /** The machine reads connected a moment before the connection is stored; until then the phone hears that the TV is checking. */
    @Test
    fun `a connected machine is connected for the phone only once the connection is stored`() {
        assertEquals(HandOffProgress.Connected, ConnectState.Connected.toHandOffProgress(false, false, 0, saved = true))
        assertEquals(HandOffProgress.Checking, ConnectState.Connected.toHandOffProgress(false, false, 0, saved = false))
    }

    @Test
    fun `a TV on its sign-in step tells the phone which server it is, by the id and not only the address`() {
        val server =
            SetupServer("http://192.168.1.5:5055/", "Seerr", SeerrVariant.Seerr, null, null, emptyList(), false, null, instanceId = "abc")

        val status = setupSignIn(server = server).state.progress().toStatus()

        assertEquals("abc", status.serverId)
        assertEquals("http://192.168.1.5:5055/", status.address)
    }

    @Test
    fun `a status from a TV build that predates the id still reads, with none`() {
        val status = Json.decodeFromString<HandOffStatus>("""{"state":"signin","server":"Seerr","address":"http://192.168.1.5:5055/"}""")

        assertNull(status.serverId)
        assertEquals(status, Json.decodeFromString<HandOffStatus>(Json.encodeToString(status)))
        assertEquals("abc", Json.decodeFromString<HandOffStatus>(Json.encodeToString(status.copy(serverId = "abc"))).serverId)
    }
}
