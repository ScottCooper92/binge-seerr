package com.cooper.binge.companion.seerr.ui

import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.ui.tv.SampleSetupServer
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.presentation.connect.ConnectError
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.cooper.homelab.core.presentation.connect.ProbedServer
import com.cooper.homelab.core.server.address.ServerAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.cooper.homelab.core.presentation.connect.SignInForm as ConnectForm

class SetupSignInReadsTest {
    private fun step(
        mode: SeerrSignInMode,
        values: Map<String, String> = emptyMap(),
        isConnecting: Boolean = false,
        error: ConnectError? = null,
    ): ConnectState.SignIn<SetupServer> =
        ConnectState.SignIn(
            server =
                ProbedServer(
                    address = requireNotNull(ServerAddress.parse(SampleSetupServer.baseUrl)),
                    name = SampleSetupServer.title,
                    setUp = true,
                    modes = SampleSetupServer.modes.mapNotNull { it.formMode() },
                    preview = SampleSetupServer,
                ),
            form = ConnectForm(mode = mode.formMode(), values = values),
            isConnecting = isConnecting,
            error = error,
        )

    @Test
    fun `the mode is the one the form shows, and the API key when it shows none`() {
        assertEquals(SeerrSignInMode.Local, step(SeerrSignInMode.Local).seerrMode)
        val none =
            step(SeerrSignInMode.ApiKey).let { it.copy(form = ConnectForm(mode = null, values = emptyMap())) }
        assertEquals(SeerrSignInMode.ApiKey, none.seerrMode)
    }

    @Test
    fun `a method can be committed once every field it asks for is filled`() {
        assertFalse(step(SeerrSignInMode.ApiKey).canSubmit)
        assertTrue(step(SeerrSignInMode.ApiKey, mapOf(FIELD_API_KEY to "k")).canSubmit)
        assertFalse(step(SeerrSignInMode.Local, mapOf(FIELD_EMAIL to "a@b.c")).canSubmit)
        assertTrue(step(SeerrSignInMode.Local, mapOf(FIELD_EMAIL to "a@b.c", FIELD_PASSWORD to "pw")).canSubmit)
        assertFalse(step(SeerrSignInMode.Jellyfin, mapOf(FIELD_USERNAME to "ana", FIELD_PASSWORD to " ")).canSubmit)
        assertTrue(step(SeerrSignInMode.Jellyfin, mapOf(FIELD_USERNAME to "ana", FIELD_PASSWORD to "pw")).canSubmit)
    }

    @Test
    fun `the code methods have no field to fill, so they can always be committed`() {
        assertTrue(step(SeerrSignInMode.Plex).canSubmit)
        assertTrue(step(SeerrSignInMode.QuickConnect).canSubmit)
    }

    @Test
    fun `a reset can be asked for only with an email typed`() {
        assertFalse(step(SeerrSignInMode.Local).canRequestReset)
        assertFalse(step(SeerrSignInMode.Local, mapOf(FIELD_EMAIL to "  ")).canRequestReset)
        assertTrue(step(SeerrSignInMode.Local, mapOf(FIELD_EMAIL to "a@b.c")).canRequestReset)
    }

    @Test
    fun `an attempt or a reset email holds the step`() {
        val idle = step(SeerrSignInMode.ApiKey)
        assertFalse(SeerrConnectUi(idle).isSigningIn(idle))
        assertTrue(SeerrConnectUi(idle, resetBusy = true).isSigningIn(idle))
        val running = step(SeerrSignInMode.ApiKey, isConnecting = true)
        assertTrue(SeerrConnectUi(running).isSigningIn(running))
    }

    @Test
    fun `the attempt's error wins over the reset's, which wins over a phone's rejected session`() {
        val failed = step(SeerrSignInMode.ApiKey, error = ConnectError.Failed(ServerFailure.SessionRejected))
        val ui = SeerrConnectUi(failed, resetError = SetupError.Unknown, handOffRejected = true)
        assertEquals(SetupError.Rejected, ui.signInError(failed))

        val clean = step(SeerrSignInMode.ApiKey)
        assertEquals(SetupError.Unknown, SeerrConnectUi(clean, resetError = SetupError.Unknown, handOffRejected = true).signInError(clean))
        assertEquals(SetupError.HandOffSessionRejected, SeerrConnectUi(clean, handOffRejected = true).signInError(clean))
        assertEquals(null, SeerrConnectUi(clean).signInError(clean))
    }

    @Test
    fun `each field id sets its own field`() {
        val form = SIGN_IN_FIELD_IDS.fold(SignInForm()) { acc, id -> acc.withField(id, "v-$id") }

        val expected = SignInForm(SeerrSignInMode.ApiKey, "v-$FIELD_API_KEY", "v-$FIELD_USERNAME", "v-$FIELD_EMAIL", "v-$FIELD_PASSWORD")
        assertEquals(expected, form)
    }
}
