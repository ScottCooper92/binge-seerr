package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.preview.SeerrTvLargestFontScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvSpanishScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.ui.HAND_OFF_CODE
import com.cooper.binge.companion.seerr.ui.PREVIEW_API_KEY
import com.cooper.binge.companion.seerr.ui.SeerrConnectUi
import com.cooper.binge.companion.seerr.ui.SetupActions
import com.cooper.binge.companion.seerr.ui.SetupError
import com.cooper.binge.companion.seerr.ui.SetupNotice
import com.cooper.binge.companion.seerr.ui.previewSetupServer
import com.cooper.binge.companion.seerr.ui.signInForm
import com.cooper.homelab.core.presentation.connect.ConnectState

/**
 * The television setup's arms past the empty address step, which `TvSetupAddressStepScreenshotTest`
 * frames: an address typed, refused and inspected, and each sign-in the remote can finish, with the
 * focused control where the frame seeds one. The states come from `TvPreviewData.kt`'s builders, so the
 * IDE preview and the frame cannot drift.
 */
class TvSetupScreenshotTest {
    /** The address step offering the demo (#1705): on the code page, and on the typed form the remote falls back to. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressDemoOfferedOnCodePage() = TvSetupScreen(ui = setupAddress(canTryDemo = true), actions = NoSetupActions, offerHandOff = true)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressDemoOfferedOnTypedForm() = TvSetupScreen(ui = setupAddress(canTryDemo = true), actions = NoSetupActions)

    @PreviewTest
    @SeerrTvSpanishScreenPreviews
    @Composable
    fun addressDemoOfferedOnTypedFormSpanish() = TvSetupScreen(ui = setupAddress(canTryDemo = true), actions = NoSetupActions)

    /** A server that has not finished its first-run setup: the message in place of the tabs, with Check again focused (#1982). */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun notSetUp() = TvSetupScreen(ui = setupNotSetUp(previewSetupServer().copy(setUp = false)), actions = NoSetupActions)

    @PreviewTest
    @SeerrTvSpanishScreenPreviews
    @Composable
    fun notSetUpSpanish() = TvSetupScreen(ui = setupNotSetUp(previewSetupServer().copy(setUp = false)), actions = NoSetupActions)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressTyped() =
        TvSetupScreen(
            ui = setupAddress(serverUrl = "http://seerr.lan:5055"),
            actions = NoSetupActions,
            initialFocus = TvSetupFocus.Continue,
        )

    /** Plain http to a name that is not a private address: the warning and the opt-in under the field, Continue held. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressInsecure() =
        TvSetupScreen(ui = setupAddress(serverUrl = "http://seerr.example.com", insecure = true), actions = NoSetupActions)

    /**
     * #907: an address a phone sent that waits on the opt-in. The page is the typed form, landed on the opt-in, and the
     * field sits where it does with no note under it (compare [addressTyped]).
     */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressFromPhoneAwaitingOptIn() =
        TvSetupScreen(
            ui = setupAddress(serverUrl = "http://seerr.example.com", insecure = true).copy(received = true),
            actions = NoSetupActions,
            offerHandOff = true,
        )

    /** #1084: any address a phone sent waits for the TV's user, landed on Continue, with a note saying where it came from. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressFromPhoneAwaitingConfirm() =
        TvSetupScreen(
            ui = setupAddress(serverUrl = "http://192.168.1.10:5055").copy(received = true),
            actions = NoSetupActions,
            offerHandOff = true,
        )

    /** The same in Spanish, whose warning runs longest: it has to fit above the button bar without moving the field. */
    @PreviewTest
    @SeerrTvSpanishScreenPreviews
    @Composable
    fun addressFromPhoneAwaitingOptInSpanish() =
        TvSetupScreen(
            ui = setupAddress(serverUrl = "http://seerr.example.com", insecure = true).copy(received = true),
            actions = NoSetupActions,
            offerHandOff = true,
        )

    /** The opt-in ticked: Continue beside the field is what goes on now. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressInsecureAllowed() =
        TvSetupScreen(
            ui = setupAddress(serverUrl = "http://seerr.example.com", insecure = true, cleartextAllowed = true),
            actions = NoSetupActions,
        )

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressNotSeerr() =
        TvSetupScreen(ui = setupAddress(serverUrl = "http://nas.lan:9000", error = SetupError.NotSeerr), actions = NoSetupActions)

    /** An empty field on a TV that knows its own network offers that network as the address's start, as a hint. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressEmptyOnNetwork() = TvSetupScreen(ui = setupAddress(), actions = NoSetupActions, lanPrefix = "192.168.86")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun addressInspecting() =
        TvSetupScreen(ui = setupAddress(serverUrl = "http://seerr.lan:5055", isInspecting = true), actions = NoSetupActions)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun loading() = TvSetupScreen(ui = SeerrConnectUi(ConnectState.Loading), actions = NoSetupActions)

    /** Jellyfin sign-in with the credential field focused. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInJellyfin() = TvSetupScreen(ui = setupSignIn(), actions = NoSetupActions, initialFocus = TvSetupFocus.Credential)

    /** A local account on a server that mails resets: Sign in, still dimmed, with Forgot password? beside it (#1037). */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInLocal() =
        TvSetupScreen(
            ui = setupSignIn(form = signInForm(mode = SeerrSignInMode.Local, email = "scott@example.com")),
            actions = NoSetupActions,
            initialFocus = TvSetupFocus.Credential,
        )

    /** A server that cannot mail a reset: no Forgot password?, and Sign in alone under the fields. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInLocalNoReset() =
        TvSetupScreen(
            ui =
                setupSignIn(
                    form = signInForm(mode = SeerrSignInMode.Local, email = "scott@example.com"),
                    server = SampleSetupServer.copy(canResetPassword = false),
                ),
            actions = NoSetupActions,
        )

    /** Email and password typed: Sign in and Forgot password? both live, side by side. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInLocalForgot() =
        TvSetupScreen(
            ui = setupSignIn(form = ForgotForm),
            actions = NoSetupActions,
        )

    /** The same in Spanish, whose Forgot password? label runs longest. */
    @PreviewTest
    @SeerrTvSpanishScreenPreviews
    @Composable
    fun signInLocalForgotSpanish() =
        TvSetupScreen(
            ui = setupSignIn(form = ForgotForm),
            actions = NoSetupActions,
        )

    /** An API key typed, with Connect focused. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInApiKey() =
        TvSetupScreen(
            ui = setupSignIn(form = signInForm(mode = SeerrSignInMode.ApiKey, apiKey = PREVIEW_API_KEY)),
            actions = NoSetupActions,
            initialFocus = TvSetupFocus.Connect,
        )

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInRejected() =
        TvSetupScreen(
            ui =
                setupSignIn(
                    form = signInForm(mode = SeerrSignInMode.Local, email = "scott@example.com", password = "hunter2"),
                    error = SetupError.Rejected,
                ),
            actions = NoSetupActions,
        )

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInConnecting() =
        TvSetupScreen(
            ui = setupSignIn(form = signInForm(mode = SeerrSignInMode.ApiKey, apiKey = PREVIEW_API_KEY), isConnecting = true),
            actions = NoSetupActions,
        )

    /** A server whose only sign-ins finish elsewhere, so there is nothing to type. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInNothingTyped() =
        TvSetupScreen(
            ui = setupSignIn(server = SampleSetupServer.copy(modes = listOf(SeerrSignInMode.Plex, SeerrSignInMode.QuickConnect))),
            actions = NoSetupActions,
        )

    /**
     * The server rejected the saved session (#810): the code page on the saved server, saying so, with Disconnect beside
     * Change server for a server that is gone.
     */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun reconnectCode() =
        TvSetupScreen(
            ui = setupSignIn(notice = SetupNotice.SessionRejected).copy(code = HAND_OFF_CODE),
            actions = ReconnectActions,
            offerHandOff = true,
        )

    /** The same, typed with the remote: the reason under the fields. Disconnect stays on the code page. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun reconnectTyped() = TvSetupScreen(ui = setupSignIn(notice = SetupNotice.SessionRejected), actions = ReconnectActions)

    /** A Quick Connect code that expired (#3032): the message and Try again are one group, centred in the card, the text above the button. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun quickConnectExpired() = TvSetupScreen(ui = quickConnectExpiredUi(), actions = NoSetupActions)

    @PreviewTest
    @SeerrTvSpanishScreenPreviews
    @Composable
    fun quickConnectExpiredSpanish() = TvSetupScreen(ui = quickConnectExpiredUi(), actions = NoSetupActions)

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun quickConnectExpiredLargestFont() = TvSetupScreen(ui = quickConnectExpiredUi(), actions = NoSetupActions)

    /** An Emby server's sign-in (#1053): the same username and password as Jellyfin, under Emby's own name. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun signInEmby() =
        TvSetupScreen(
            ui =
                setupSignIn(
                    form = signInForm(mode = SeerrSignInMode.Emby, username = "scott"),
                    server =
                        SampleSetupServer.copy(
                            modes = listOf(SeerrSignInMode.Emby, SeerrSignInMode.Local),
                            mediaServerName = null,
                        ),
                ),
            actions = NoSetupActions,
            initialFocus = TvSetupFocus.Credential,
        )

    /** A reset email went out: the notice says so under the buttons, and Forgot password? waits out its minute. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun resetEmailSent() =
        TvSetupScreen(
            ui = setupSignIn(form = ForgotForm, notice = SetupNotice.ResetEmailSent).copy(resetCoolingDown = true),
            actions = NoSetupActions,
        )

    /** The reset request failed: the error says why under the buttons, and Forgot password? is there to try again. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun resetFailed() =
        TvSetupScreen(
            ui = setupSignIn(form = ForgotForm, error = SetupError.Unreachable),
            actions = NoSetupActions,
        )
}

private val ForgotForm = signInForm(mode = SeerrSignInMode.Local, email = "scott@example.com", password = "hunter22")

private val ReconnectActions = SetupActions({}, {}, {}, {}, { _, _ -> }, {}, {}, {}, {}, onDisconnect = {})

private fun quickConnectExpiredUi() =
    setupSignIn(
        form = signInForm(mode = SeerrSignInMode.QuickConnect),
        server = SampleSetupServer.copy(modes = listOf(SeerrSignInMode.QuickConnect, SeerrSignInMode.ApiKey)),
        error = SetupError.LinkExpired,
    )
