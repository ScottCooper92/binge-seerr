package com.cooper.binge.companion.seerr.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.homelab.core.presentation.connect.ConnectState
import com.cooper.homelab.core.presentation.connect.ProbedServer
import com.cooper.homelab.core.presentation.connect.SignInForm
import com.cooper.homelab.core.presentation.connect.SignInMode
import com.cooper.homelab.core.server.address.ServerAddress
import com.cooper.homelab.core.uiandroid.connect.ConnectAddressActions
import com.cooper.homelab.core.uiandroid.connect.ConnectLinkActions
import com.cooper.homelab.core.uiandroid.connect.ConnectSignInActions
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The setup flow on the shared connect screen: what its controls ask of the view model, and Back from the sign-in. */
@RunWith(RobolectricTestRunner::class)
class SeerrConnectContentTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private var continued = 0
    private var changedServer = 0
    private var checkedAgain = 0
    private var hostContext: Context? = null
    private var dispatcher: OnBackPressedDispatcher? = null

    private fun string(id: Int): String = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)

    private fun probed(
        setUp: Boolean,
        canResetPassword: Boolean = false,
        modes: List<SeerrSignInMode> = listOf(SeerrSignInMode.Local),
    ): ProbedServer<SetupServer> {
        val server =
            SetupServer(
                baseUrl = "http://seerr.lan:5055",
                title = "Living room",
                variant = SeerrVariant.Jellyseerr,
                versionLabel = "2.7.2",
                mediaServerName = null,
                modes = modes,
                canResetPassword = canResetPassword,
                backdropUrl = null,
                setUp = setUp,
            )
        return ProbedServer(
            address = requireNotNull(ServerAddress.parse(server.baseUrl)),
            name = server.title,
            setUp = setUp,
            modes = server.modes.mapNotNull { it.formMode() },
            preview = server,
        )
    }

    private fun show(
        state: ConnectState<SetupServer>,
        onDisconnect: (() -> Unit)? = null,
    ) = showUi(SeerrConnectUi(state), onDisconnect)

    private fun showUi(
        ui: SeerrConnectUi,
        onDisconnect: (() -> Unit)? = null,
    ) = rule.setContent {
        dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        hostContext = LocalContext.current
        BingeExpressiveTheme(dynamicColor = false) {
            SeerrConnectContent(
                ui = ui,
                addressActions = ConnectAddressActions({}, {}, { continued++ }, {}),
                signInActions = ConnectSignInActions({}, {}, {}, {}, { changedServer++ }, { checkedAgain++ }),
                linkActions = ConnectLinkActions({}, {}),
                onRequestPasswordReset = {},
                onDisconnect = onDisconnect,
            )
        }
    }

    @Test
    fun `continue on the address step reads the server`() {
        show(ConnectState.Address("http://seerr.lan:5055", false, false, false, null, false, false))

        rule.onNodeWithText(string(R.string.setup_continue)).performClick()

        assertEquals(1, continued)
    }

    @Test
    fun `back from the sign-in changes server`() {
        show(ConnectState.SignIn(probed(setUp = true), SignInForm(mode = SeerrSignInMode.Local.formMode()), false, null))

        rule.waitForIdle()
        rule.runOnIdle { dispatcher?.onBackPressed() }

        rule.runOnIdle { assertEquals(1, changedServer) }
    }

    @Test
    fun `the way off a rejected server shows only when the app offers it`() {
        val state = ConnectState.SignIn(probed(setUp = true), SignInForm(mode = SeerrSignInMode.Local.formMode()), false, null)
        show(state, onDisconnect = {})
        rule.onNodeWithText(string(R.string.hub_disconnect)).assertExists()
    }

    @Test
    fun `no way off the server is offered unless the app passes one`() {
        show(ConnectState.SignIn(probed(setUp = true), SignInForm(mode = SeerrSignInMode.Local.formMode()), false, null))
        rule.onNodeWithText(string(R.string.hub_disconnect)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xhdpi")
    fun `a swipe between the modes selects the next one`() {
        val selected = mutableListOf<SignInMode>()
        val state =
            ConnectState.SignIn(
                probed(setUp = true, modes = listOf(SeerrSignInMode.Local, SeerrSignInMode.Jellyfin)),
                SignInForm(mode = SeerrSignInMode.Local.formMode()),
                false,
                null,
            )
        rule.setContent {
            BingeExpressiveTheme(dynamicColor = false) {
                SeerrConnectContent(
                    ui = SeerrConnectUi(state),
                    addressActions = ConnectAddressActions({}, {}, {}, {}),
                    signInActions = ConnectSignInActions({ selected += it }, {}, {}, {}, {}, {}),
                    linkActions = ConnectLinkActions({}, {}),
                    onRequestPasswordReset = {},
                )
            }
        }

        rule.onRoot().performTouchInput { swipeLeft(startX = width * 0.9f, endX = width * 0.1f, durationMillis = 400) }
        rule.waitForIdle()

        assertEquals(listOf(SeerrSignInMode.Jellyfin.formMode()), selected)
    }

    private fun signIn(): ConnectState<SetupServer> =
        ConnectState.SignIn(probed(setUp = true), SignInForm(mode = SeerrSignInMode.Local.formMode()), false, null)

    @Test
    fun `a refused password reset says so on the sign-in step`() {
        showUi(SeerrConnectUi(signIn(), resetError = SetupError.Unreachable))

        rule.onNodeWithText(string(SetupError.Unreachable.messageRes())).assertExists()
    }

    @Test
    fun `a reset in flight holds the sign-in as an attempt does`() {
        val typed =
            ConnectState.SignIn(
                probed(setUp = true, canResetPassword = true),
                SignInForm(
                    SeerrSignInMode.Local.formMode(),
                    mapOf(
                        FIELD_EMAIL to "ana@example.com",
                    ),
                ),
                false,
                null,
            )
        showUi(SeerrConnectUi(typed, resetBusy = true))

        rule.onNodeWithText(string(R.string.setup_forgot_password)).assertIsNotEnabled()
    }

    @Test
    fun `back from a server that is not set up changes server`() {
        show(ConnectState.NotSetUp(probed(setUp = false), isChecking = false, error = null))

        rule.waitForIdle()
        rule.runOnIdle { dispatcher?.onBackPressed() }

        rule.runOnIdle { assertEquals(1, changedServer) }
    }

    @Test
    fun `a server that is not set up offers to check again and to change server`() {
        show(ConnectState.NotSetUp(probed(setUp = false), isChecking = false, error = null))

        rule.onNodeWithText(string(R.string.setup_check_again)).performClick()
        rule.onNodeWithText(string(R.string.setup_change_server)).performClick()

        assertEquals(1, checkedAgain)
        assertEquals(1, changedServer)
    }

    @Test
    fun `a server that is not set up offers its setup page and opens the server's address`() {
        show(ConnectState.NotSetUp(probed(setUp = false), isChecking = false, error = null))

        rule.onNodeWithText(string(R.string.setup_open_server_page)).performClick()

        val launched = shadowOf(hostContext as Activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, launched.action)
        assertEquals("http://seerr.lan:5055", launched.data.toString())
    }

    @Test
    fun `the setup page action is offered on no other step`() {
        show(ConnectState.Address("http://seerr.lan:5055", false, false, false, null, false, false))
        rule.onAllNodesWithText(string(R.string.setup_open_server_page)).assertCountEquals(0)
    }
}
