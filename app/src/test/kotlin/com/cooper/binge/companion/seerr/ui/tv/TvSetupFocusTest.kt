package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrSignInMode
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.ui.AddressHandOff
import com.cooper.binge.companion.seerr.ui.FIELD_API_KEY
import com.cooper.binge.companion.seerr.ui.FIELD_EMAIL
import com.cooper.binge.companion.seerr.ui.FIELD_PASSWORD
import com.cooper.binge.companion.seerr.ui.FIELD_USERNAME
import com.cooper.binge.companion.seerr.ui.SeerrConnectUi
import com.cooper.binge.companion.seerr.ui.SetupActions
import com.cooper.binge.companion.seerr.ui.SetupError
import com.cooper.binge.companion.seerr.ui.SetupServer
import com.cooper.binge.companion.seerr.ui.signInForm
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.isFocusableLeaf
import com.cooper.binge.companion.seerr.util.string
import com.cooper.homelab.core.presentation.connect.LinkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.homelab.core.presentation.connect.SignInForm as ConnectForm
import com.cooper.homelab.core.uiglue.R as UiGlueR

/**
 * The setup steps under a real D-pad. Robolectric hosts Compose on the JVM, and the television qualifier
 * is load-bearing: a 2D focus search on a handset's screen behaves nothing like a panel's.
 *
 * Every walk starts from where the page lands the remote and moves one press at a time, so an assertion
 * names the control that stopped answering rather than the last one that did.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvSetupFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val edits = mutableListOf<String>()
    private val selectedModes = mutableListOf<SeerrSignInMode>()
    private val fieldEdits = mutableListOf<Pair<String, String>>()
    private var inspected = 0
    private var connected = 0
    private var changedServer = 0
    private var cancelledLink = 0
    private var whenLinkCancelled: () -> Unit = {}
    private var startedHandOff = 0
    private var cancelledHandOff = 0
    private var resetRequests = 0

    private val actions =
        SetupActions(
            onEditAddress = { edits += it },
            onInspect = { inspected++ },
            onChangeServer = { changedServer++ },
            onSelectMode = { selectedModes += it },
            onEditField = { id, value -> fieldEdits += id to value },
            onConnect = { connected++ },
            onPlexLaunched = {},
            onCancelLink = {
                cancelledLink++
                whenLinkCancelled()
            },
            onRequestPasswordReset = { resetRequests++ },
            onStartHandOff = { startedHandOff++ },
            onCancelHandOff = { cancelledHandOff++ },
        )

    /** The page lands on the chosen method (#2628); right reaches the field, and focus alone doesn't raise the keyboard. */
    @Test
    fun theTypedAddressLandsOnItsMethodAndRightReachesTheFieldWithoutEditingIt() {
        setScreen(address("http://seerr.lan:5055"))

        modeRow(R.string.tv_setup_type_address).assertIsFocused()
        pressRight()

        addressField().assertIsFocused()
        textInput().assertIsNotFocused()
    }

    @Test
    fun theCodeIsOfferedFirstAndTheFieldWaitsForIt() {
        setScreen(address(""), offerHandOff = true)

        assertEquals(1, startedHandOff)
        addressField().assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.tv_setup_status_preparing)).assertIsDisplayed()
    }

    /** The code method is where the page lands; the address method is one press down, with nothing to confirm. */
    @Test
    fun theCodeMethodLandsOnItselfAndDownOpensTheAddressMethod() {
        val code = AddressHandOff.Listening("http://192.168.1.20:41234/a/k7m2pqx4")
        setScreen(address("").copy(handOff = code, code = code), offerHandOff = true)

        composeTestRule.onNodeWithText(string(R.string.tv_setup_status_waiting)).assertIsDisplayed()
        tab(R.string.tv_setup_send_from_phone).assertIsFocused()
        pressDown()

        assertEquals(1, cancelledHandOff)
        addressField().assertIsDisplayed()
    }

    /** #907: a phone's plain-HTTP public address waits on the opt-in, so the TV leaves its code and focuses the opt-in. */
    @Test
    fun anAddressFromAPhoneThatNeedsTheOptInFocusesTheOptIn() {
        val code = AddressHandOff.Listening("http://192.168.1.20:41234/a/k7m2pqx4")
        setScreen(address("http://example.com:5055", insecure = true).copy(received = true, code = code), offerHandOff = true)

        composeTestRule.onNodeWithText(string(R.string.setup_allow_cleartext)).assertIsFocused()
        composeTestRule.onNodeWithText(string(R.string.tv_setup_status_waiting)).assertDoesNotExist()
        assertEquals("the phone is waiting, so nothing is cancelled", 0, cancelledHandOff)
    }

    /** #1084: any address a phone sent waits for the TV's user, with the address in view and focus on Continue. */
    @Test
    fun anAddressFromAPhoneFocusesContinueAndOkReadsIt() {
        val code = AddressHandOff.Listening("http://192.168.1.20:41234/a/k7m2pqx4")
        setScreen(address("http://192.168.1.10:5055").copy(received = true, code = code), offerHandOff = true)

        composeTestRule.onNodeWithText(string(R.string.tv_setup_confirm_sent_address)).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.tv_setup_status_waiting)).assertDoesNotExist()
        continueButton().assertIsFocused()
        assertEquals("the phone is waiting, so nothing is cancelled", 0, cancelledHandOff)
        pressOk()

        assertEquals(1, inspected)
    }

    /** #1099: a sent address that waits on the local-network permission focuses Allow, since Continue could only fail. */
    @Test
    fun anAddressFromAPhoneThatNeedsTheLocalNetworkFocusesAllow() {
        val code = AddressHandOff.Listening("http://192.168.1.20:41234/a/k7m2pqx4")
        setScreen(address("http://192.168.1.10:5055", needsLocalNetwork = true).copy(received = true, code = code), offerHandOff = true)

        val allow =
            hasText(string(UiGlueR.string.connect_local_network_allow_short)) or
                hasText(string(UiGlueR.string.connect_local_network_open_settings))
        composeTestRule.onNode(allow and isFocusableLeaf()).assertIsFocused()
        assertEquals("the phone is waiting, so nothing is cancelled", 0, cancelledHandOff)
    }

    /** Back always steps back (#2628): the address is the first step, so Back leaves it from any method, not to the code. */
    @Test
    fun backFromTheTypedAddressLeavesTheStep() {
        val code = AddressHandOff.Listening("http://192.168.1.20:41234/a/k7m2pqx4")
        var left = 0
        composeTestRule.setContent {
            BackHandler { left++ }
            BingeTvTheme { TvSetupScreen(ui = address("").copy(handOff = code, code = code), actions = actions, offerHandOff = true) }
        }
        composeTestRule.waitForIdle()
        pressDown()
        addressField().assertIsDisplayed()

        pressBack()

        assertEquals("Back leaves the address step", 1, left)
        assertEquals("Back does not go back to the code", 0, startedHandOff)
    }

    /** Back from any sign-in tab is one press back to the address, as Change server is; none swallows it or leaves the app. */
    @Test
    fun backFromTheTypedSignInStepsBackToTheAddress() = backFromTab(SeerrSignInMode.Local)

    @Test
    fun backFromTheApiKeyTabStepsBackToTheAddress() = backFromTab(SeerrSignInMode.ApiKey)

    @Test
    fun backFromTheJellyfinTabStepsBackToTheAddress() = backFromTab(SeerrSignInMode.Jellyfin)

    @Test
    fun backFromTheQuickConnectTabStepsBackToTheAddress() = backFromTab(SeerrSignInMode.QuickConnect)

    @Test
    fun backFromThePhoneCodeTabOfTheSignInStepStepsBackToTheAddress() {
        val code = AddressHandOff.Listening("http://192.168.1.20:41234/a/k7m2pqx4")
        setScreen(signIn(modes = listOf(SeerrSignInMode.Local)).copy(code = code), offerHandOff = true)
        tab(R.string.tv_setup_send_from_phone).assertIsFocused()

        pressBack()

        assertEquals(1, changedServer)
    }

    /** A waiting Quick Connect code: one Back cancels it and leaves for the address, not a second press. */
    @Test
    fun backOnAWaitingQuickConnectCodeCancelsItAndStepsBackToTheAddressInOnePress() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.QuickConnect),
                link = LinkState("A1B2C3", null, false),
            ),
        )

        pressBack()

        assertEquals(1, cancelledLink)
        assertEquals(1, changedServer)
    }

    /** The edit overlay sets no step-back: from a typed method its own Back closes it once, with no detour through the phone method. */
    @Test
    fun backOnTheEditOverlaysSignInStepClosesTheOverlay() {
        var closed = 0
        composeTestRule.setContent {
            BingeTvTheme {
                androidx.activity.compose.BackHandler { closed++ }
                TvSetupScreen(
                    ui = signIn(modes = listOf(SeerrSignInMode.Local, SeerrSignInMode.ApiKey)),
                    actions = actions,
                    offerHandOff = true,
                    backStepsToAddress = false,
                )
            }
        }
        composeTestRule.waitForIdle()
        pressDown()
        field(AdminR.string.setup_email).assertIsDisplayed()

        pressBack()

        assertEquals(1, closed)
        assertEquals(0, changedServer)
    }

    /** The reconnect page is a root with nothing to return to: Back from a typed tab is not consumed, so it leaves the app. */
    @Test
    fun backOnTheReconnectPageIsNotConsumed() {
        setScreen(signIn(modes = listOf(SeerrSignInMode.Local)), offerHandOff = true, backStepsToAddress = false)
        pressDown()
        field(AdminR.string.setup_email).assertIsDisplayed()

        pressBack()

        assertEquals(0, changedServer)
        assertEquals(0, cancelledLink)
    }

    /** The failure and Try again are one group in the card (#3032), and Try again is still one Right from the tab. */
    @Test
    fun anExpiredQuickConnectCodeSaysSoAndRightFromItsTabReachesTryAgain() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.QuickConnect, SeerrSignInMode.ApiKey),
                form = signInForm(mode = SeerrSignInMode.QuickConnect),
                error = SetupError.LinkExpired,
            ),
        )

        composeTestRule.onNodeWithText(string(AdminR.string.setup_error_link_expired)).assertIsDisplayed()
        modeRow(R.string.setup_mode_quick_connect).assertIsFocused()
        pressRight()

        button(UiR.string.action_try_again).assertIsFocused()
    }

    /** Back from a server that is not set up is one press to the address, kept, with the remote on the method that was used. */
    @Test
    fun backFromAServerThatIsNotSetUpStepsBackToTheAddressOnItsMethod() {
        composeTestRule.setContent {
            var ui by remember { mutableStateOf(setupNotSetUp(SampleSetupServer.copy(setUp = false))) }
            val live =
                SetupActions(
                    onEditAddress = {},
                    onInspect = {},
                    onChangeServer = {
                        changedServer++
                        ui = setupAddress(serverUrl = "http://seerr.lan:5055")
                    },
                    onSelectMode = {},
                    onEditField = { _, _ -> },
                    onConnect = {},
                    onPlexLaunched = {},
                    onCancelLink = {},
                    onRequestPasswordReset = {},
                )
            BingeTvTheme { TvSetupScreen(ui = ui, actions = live, backStepsToAddress = true) }
        }
        composeTestRule.waitForIdle()

        pressBack()

        assertEquals(1, changedServer)
        modeRow(R.string.tv_setup_type_address).assertIsFocused()
        pressRight()
        addressField().assertIsFocused()
    }

    private fun backFromTab(mode: SeerrSignInMode) {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.Jellyfin, SeerrSignInMode.QuickConnect, SeerrSignInMode.Local, SeerrSignInMode.ApiKey),
                form = signInForm(mode = mode),
            ),
        )

        pressBack()

        assertEquals(1, changedServer)
    }

    /**
     * The code tab asks for its code as it is settled on, with no timer, and a sweep across the tabs asks for one code
     * in all: the tabs either side of it ask for none.
     */
    @Test
    fun sweepingAcrossTheTabsMintsOneCodeAndNeedsNoClock() {
        composeTestRule.mainClock.autoAdvance = false
        setLiveScreen(
            modes = listOf(SeerrSignInMode.Jellyfin, SeerrSignInMode.QuickConnect, SeerrSignInMode.Local, SeerrSignInMode.ApiKey),
            form = signInForm(mode = SeerrSignInMode.Jellyfin),
        )
        assertEquals(0, connected)

        pressDown()
        modeRow(R.string.setup_mode_quick_connect).assertIsFocused()
        assertEquals("the code is asked for at once, not after a dwell", 1, connected)
        pressDown()
        pressDown()
        modeRow(R.string.setup_mode_api_key).assertIsFocused()

        assertEquals("a sweep across Jellyfin, Quick Connect, Local account and API key mints one code", 1, connected)
    }

    /** A screen reader on the editable node reads the label with the value, not "edit box" and the value alone (#1040). */
    @Test
    fun theEditableNodeCarriesTheFieldsLabel() {
        setScreen(address("http://seerr.lan:5055"))

        textInput().assert(hasContentDescription(string(R.string.setup_server_url)))
    }

    @Test
    fun okOnTheFieldStartsEditingAndTypingReportsEachEdit() {
        setScreen(address(""))

        pressRight()
        pressOk()
        textInput().assertIsFocused()
        textInput().performTextInput("h")

        assertEquals(listOf("h"), edits)
    }

    /** Selecting into a field that already holds text puts the caret at its end, so typing appends rather than prepends. */
    @Test
    fun okOnAFilledFieldPutsTheCaretAtTheEndSoTypingAppends() {
        setScreen(address("http://seerr.lan"))

        pressRight()
        pressOk()
        textInput().performTextInput("e")

        assertEquals(listOf("http://seerr.lane"), edits)
    }

    @Test
    fun downFromTheFieldReachesContinueAndOkInspects() {
        setScreen(address("http://seerr.lan:5055"))

        pressRight()
        pressDown()
        continueButton().assertIsFocused()
        pressOk()

        assertEquals(1, inspected)
    }

    @Test
    fun upFromContinueReachesTheField() {
        setScreen(address("http://seerr.lan:5055"))

        pressRight()
        pressDown()
        pressUp()

        addressField().assertIsFocused()
    }

    /** The field is disabled while the address is inspected; when the inspection fails the remote lands on the method (#1044, #2628). */
    @Test
    fun aFailedInspectionPutsTheRemoteBackOnTheMethod() {
        var state by mutableStateOf(address("http://seerr.lan:5055"))
        composeTestRule.setContent {
            BingeTvTheme { TvSetupScreen(ui = state, actions = actions) }
        }
        composeTestRule.waitForIdle()
        pressRight()
        addressField().assertIsFocused()

        state = setupAddress(serverUrl = "http://seerr.lan:5055", isInspecting = true)
        composeTestRule.waitForIdle()
        state = setupAddress(serverUrl = "http://seerr.lan:5055", error = SetupError.NotSeerr)
        composeTestRule.waitForIdle()

        modeRow(R.string.tv_setup_type_address).assertIsFocused()
    }

    /** Continue cannot hold focus while the address is inspected; after a failure the remote is back on the method (#1044). */
    @Test
    fun aFailedInspectionFromContinuePutsTheRemoteBackOnTheMethod() {
        var state by mutableStateOf(address("http://seerr.lan:5055"))
        composeTestRule.setContent {
            BingeTvTheme { TvSetupScreen(ui = state, actions = actions) }
        }
        composeTestRule.waitForIdle()
        pressRight()
        pressDown()
        continueButton().assertIsFocused()

        state = setupAddress(serverUrl = "http://seerr.lan:5055", isInspecting = true)
        composeTestRule.waitForIdle()
        state = setupAddress(serverUrl = "http://seerr.lan:5055", error = SetupError.NotSeerr)
        composeTestRule.waitForIdle()

        modeRow(R.string.tv_setup_type_address).assertIsFocused()
    }

    /** A disabled Continue is not a stop: the remote passes it until there is an address to continue with. */
    @Test
    fun anEmptyAddressLeavesContinueOutOfReach() {
        setScreen(address(""))

        pressRight()
        pressDown()
        continueButton().assertIsNotFocused()
        assertEquals("a blank address must not be inspected", 0, inspected)
    }

    @Test
    fun theSignInStepOffersEveryModeIncludingPlexAndQuickConnect() {
        setScreen(signIn(modes = listOf(SeerrSignInMode.Plex, SeerrSignInMode.Local, SeerrSignInMode.ApiKey)))

        modeRow(R.string.setup_mode_plex).assertIsDisplayed()
        modeRow(R.string.setup_mode_local).assertIsDisplayed()
        modeRow(R.string.setup_mode_api_key).assertIsDisplayed()
    }

    @Test
    fun quickConnectIsOfferedBecauseItsCodeIsApprovedElsewhere() {
        setScreen(signIn(modes = listOf(SeerrSignInMode.Plex, SeerrSignInMode.QuickConnect)))

        modeRow(R.string.setup_mode_quick_connect).assertIsDisplayed()
    }

    @Test
    fun plexIsOfferedBecauseItsCodeIsTypedAtPlexTvSlashLink() {
        setScreen(signIn(modes = listOf(SeerrSignInMode.Local, SeerrSignInMode.Plex)))

        modeRow(R.string.setup_mode_plex).assertIsDisplayed()
    }

    @Test
    fun aQuickConnectLinkTakesThePageAndShowsTheCode() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.QuickConnect),
                link = LinkState("A1B2C3", null, false),
            ),
        )

        composeTestRule.onNodeWithText("A1B2C3").assertIsDisplayed()
        composeTestRule.onNodeWithText(string(UiR.string.link_waiting)).assertIsDisplayed()
        // The form is gone: waiting on a code is the whole page while it is in flight.
        assertTrue(
            "the mode chooser must not sit under a link that is waiting",
            composeTestRule.onAllNodes(hasText(string(R.string.tv_setup_mode_title))).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun aPlexLinkTakesThePageAndShowsTheCodeWithTheTelevisionsOwnCopy() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.Plex),
                link = LinkState("JKLM", "https://app.plex.tv/auth", false),
            ),
        )

        composeTestRule.onNodeWithText("JKLM").assertIsDisplayed()
        // Not the phone sheet's "opens in your browser" copy: this surface has none to open.
        composeTestRule.onNodeWithText(string(R.string.tv_link_plex_body)).assertIsDisplayed()
    }

    /** A waiting code has no button of its own: Back, or another tab, is the way out. */
    @Test
    fun aWaitingCodeHasNoButtonOfItsOwn() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.QuickConnect),
                link = LinkState("A1B2C3", null, false),
            ),
        )

        button(UiR.string.link_cancel).assertDoesNotExist()
    }

    @Test
    fun backOnTheLinkPlateCancelsTheLink() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.QuickConnect),
                link = LinkState("A1B2C3", null, false),
            ),
        )

        pressBack()

        assertEquals(1, cancelledLink)
    }

    /** Back leaves the tab with nothing in flight and no error: it offers the way to ask again, not a stale Connecting. */
    @Test
    fun backOnAWaitingCodeOffersTryAgainRatherThanConnecting() {
        var state by mutableStateOf(
            signIn(
                modes = listOf(SeerrSignInMode.QuickConnect),
                link = LinkState("A1B2C3", null, false),
            ),
        )
        whenLinkCancelled = { state = state.copy(link = null) }
        composeTestRule.setContent {
            BingeTvTheme { TvSetupScreen(ui = state, actions = actions, offerHandOff = false) }
        }
        composeTestRule.waitForIdle()

        // The code is asked for once the tab has been rested on; Back comes after that.
        composeTestRule.mainClock.advanceTimeBy(1_000)
        pressBack()
        composeTestRule.mainClock.advanceTimeBy(1_000)
        composeTestRule.waitForIdle()

        button(UiR.string.action_try_again).assertIsDisplayed()
        composeTestRule.onNodeWithText(string(R.string.tv_setup_connecting)).assertDoesNotExist()
    }

    @Test
    fun theSignInStepLandsOnTheChosenModeThenWalksTheFieldThenConnect() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.Local, SeerrSignInMode.ApiKey),
                form = signInForm(mode = SeerrSignInMode.ApiKey, apiKey = "k3y"),
            ),
        )

        modeRow(R.string.setup_mode_api_key).assertIsFocused()
        pressRight()
        field(R.string.setup_api_key).assertIsFocused()
        pressDown()
        button(R.string.setup_connect).assertIsFocused()
        pressOk()

        assertEquals(1, connected)
    }

    /**
     * A server that can mail a reset link offers it, as the phone does (#1037): a button before Sign in that asks for the
     * link at once, for the email typed.
     */
    @Test
    fun forgotPasswordSitsBesideSignInAndAsksForTheLink() {
        setLiveScreen(
            modes = listOf(SeerrSignInMode.Local),
            form = signInForm(mode = SeerrSignInMode.Local, email = "a@example.com", password = "secret"),
            canResetPassword = true,
        )

        modeRow(R.string.setup_mode_local).assertIsFocused()
        pressRight()
        field(AdminR.string.setup_email).assertIsFocused()
        pressDown()
        field(AdminR.string.setup_password).assertIsFocused()
        pressDown()
        button(R.string.setup_sign_in).assertIsFocused()
        // The commit sits at the end of the row, so Forgot password? is one step back from it.
        pressLeft()
        button(R.string.setup_forgot_password).assertIsFocused()
        pressOk()

        assertEquals(1, resetRequests)
        assertEquals(0, connected)
    }

    /** Left from anywhere in the card comes back to the selected method, not whichever method sits level with it. */
    @Test
    fun leftFromTheCardComesBackToTheSelectedMethod() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.Local, SeerrSignInMode.Jellyfin, SeerrSignInMode.QuickConnect, SeerrSignInMode.ApiKey),
                form = signInForm(mode = SeerrSignInMode.Local, email = "a@example.com", password = "secret"),
            ),
        )
        pressRight()
        pressDown()
        pressDown()
        button(R.string.setup_sign_in).assertIsFocused()

        pressLeft()

        modeRow(R.string.setup_mode_local).assertIsFocused()
    }

    @Test
    fun forgotPasswordWithoutAnEmailIsInert() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.Local),
                form = signInForm(mode = SeerrSignInMode.Local),
                canResetPassword = true,
            ),
        )

        button(R.string.setup_forgot_password).requestFocus()
        composeTestRule.waitForIdle()
        pressOk()

        assertEquals(0, resetRequests)
    }

    /** Only a local account has a password the server can reset, so the other modes have no Forgot password? (#1302). */
    @Test
    fun anotherModeHasNoForgotPassword() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.Jellyfin, SeerrSignInMode.Local),
                form = signInForm(mode = SeerrSignInMode.Jellyfin),
                canResetPassword = true,
            ),
        )

        composeTestRule.onAllNodes(hasText(string(R.string.setup_forgot_password))).assertCountEquals(0)
        button(R.string.setup_sign_in).assertExists()
    }

    @Test
    fun aServerThatCannotMailAResetOffersNone() {
        setScreen(signIn(modes = listOf(SeerrSignInMode.Local)))

        composeTestRule.onAllNodes(hasText(string(R.string.setup_forgot_password))).assertCountEquals(0)
    }

    /** The methods follow focus, as tabs do: moving onto one selects it, with nothing to press. */
    @Test
    fun movingAcrossTheMethodsSelectsEachOne() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.Local, SeerrSignInMode.ApiKey),
                form = signInForm(mode = SeerrSignInMode.ApiKey),
            ),
        )

        modeRow(R.string.setup_mode_api_key).assertIsFocused()
        pressUp()
        modeRow(R.string.setup_mode_local).assertIsFocused()

        assertEquals(listOf(SeerrSignInMode.Local), selectedModes)
        assertTrue("choosing a method types nothing", fieldEdits.isEmpty())
    }

    @Test
    fun okOnTheCurrentModeIsANoOp() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.ApiKey, SeerrSignInMode.Local),
                form = signInForm(mode = SeerrSignInMode.ApiKey),
            ),
        )

        modeRow(R.string.setup_mode_api_key).assertIsFocused()
        pressOk()

        assertTrue("re-pressing the chosen mode must not re-commit it", selectedModes.isEmpty() && fieldEdits.isEmpty())
    }

    /**
     * A resumed pending link can carry a mode the server no longer offers — its own set changed, or
     * this is a different server than it was minted against — and every current mode is finishable,
     * so there is no unfinishable mode left to test this with; an unoffered one stands in instead.
     */
    @Test
    fun aModeThisServerDoesNotOfferIsReplacedByOneItDoes() {
        setScreen(
            signIn(
                modes = listOf(SeerrSignInMode.ApiKey),
                form = signInForm(mode = SeerrSignInMode.Local),
            ),
        )

        // The page may send it again as it recomposes; what it must do is only ever pick the one mode the server offers.
        assertEquals(SeerrSignInMode.ApiKey, selectedModes.last())
        assertTrue(selectedModes.all { it == SeerrSignInMode.ApiKey })
    }

    /** Every known mode finishes on TV now; a server profile with none recognised is the one thing left to guard. */
    @Test
    fun aServerWithNoRecognisedModesSaysSoAndLandsOnChangeServer() {
        setScreen(signIn(modes = emptyList(), form = signInForm(SeerrSignInMode.ApiKey)))

        composeTestRule.onNodeWithText(string(R.string.tv_setup_no_modes_here)).assertIsDisplayed()
        button(R.string.setup_change_server).assertIsFocused()
        pressOk()

        assertEquals(1, changedServer)
    }

    /** The page over a sign-in whose form takes the edits it asks for, so a toggle reads back what OK did to it. */
    private fun setLiveScreen(
        modes: List<SeerrSignInMode>,
        form: ConnectForm = signInForm(mode = modes.first()),
        canResetPassword: Boolean = false,
    ) {
        composeTestRule.setContent {
            var current by remember { mutableStateOf(form) }
            val live =
                SetupActions(
                    onEditAddress = {},
                    onInspect = {},
                    onChangeServer = {},
                    onSelectMode = { mode ->
                        current =
                            signInForm(
                                mode,
                                apiKey = current.value(FIELD_API_KEY),
                                username = current.value(FIELD_USERNAME),
                                email = current.value(FIELD_EMAIL),
                                password = current.value(FIELD_PASSWORD),
                            )
                    },
                    onEditField = { id, value -> current = current.with(id, value) },
                    onConnect = { connected++ },
                    onPlexLaunched = {},
                    onCancelLink = {},
                    onRequestPasswordReset = { resetRequests++ },
                )
            BingeTvTheme { TvSetupScreen(ui = signIn(modes = modes, form = current, canResetPassword = canResetPassword), actions = live) }
        }
        composeTestRule.waitForIdle()
    }

    private fun setScreen(
        ui: SeerrConnectUi,
        offerHandOff: Boolean = false,
        backStepsToAddress: Boolean = true,
    ) {
        composeTestRule.setContent {
            BingeTvTheme {
                TvSetupScreen(ui = ui, actions = actions, offerHandOff = offerHandOff, backStepsToAddress = backStepsToAddress)
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun addressField() = field(R.string.setup_server_url)

    /**
     * The field's frame, which the remote lands on and which names the field; the text input inside edits only on OK, and
     * names the field too, so the frame is the one that cannot take text.
     */
    private fun field(label: Int) =
        composeTestRule.onNode(
            hasContentDescription(string(label)) and isFocusable() and !hasSetTextAction(),
        )

    private fun textInput() = composeTestRule.onNode(hasSetTextAction())

    // A disabled button is a focusable surface over its own text node rather than one merged node, so the
    // label may sit a level below the node that carries focus.
    private fun button(label: Int) =
        composeTestRule.onNode(
            (hasText(string(label)) or hasAnyDescendant(hasText(string(label)))) and isFocusableLeaf(),
        )

    private fun modeRow(label: Int) = composeTestRule.onNode(hasText(string(label)) and isFocusableLeaf())

    private fun tab(label: Int) = modeRow(label)

    private fun continueButton() = composeTestRule.onNode(hasText(string(R.string.setup_continue)) and isFocusableLeaf())

    private fun pressUp() = composeTestRule.pressOnRoot(Key.DirectionUp)

    private fun pressRight() = composeTestRule.pressOnRoot(Key.DirectionRight)

    private fun pressLeft() = composeTestRule.pressOnRoot(Key.DirectionLeft)

    private fun pressDown() = composeTestRule.pressOnRoot(Key.DirectionDown)

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    private fun pressOk() = composeTestRule.pressOnRoot(Key.DirectionCenter)

    private fun address(
        serverUrl: String,
        insecure: Boolean = false,
        needsLocalNetwork: Boolean = false,
    ) = setupAddress(serverUrl = serverUrl, insecure = insecure, needsLocalNetwork = needsLocalNetwork)

    private fun signIn(
        modes: List<SeerrSignInMode>,
        form: ConnectForm = signInForm(mode = modes.first()),
        link: LinkState? = null,
        canResetPassword: Boolean = false,
        error: SetupError? = null,
    ) = setupSignIn(
        form = form,
        error = error,
        server =
            SetupServer(
                baseUrl = "http://seerr.lan:5055",
                title = "Living room",
                variant = SeerrVariant.Jellyseerr,
                versionLabel = "2.7.2",
                mediaServerName = null,
                modes = modes,
                canResetPassword = canResetPassword,
                backdropUrl = null,
            ),
        link = link,
    )
}
