package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.template.TvProfilePage
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountActions
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountRef
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountState
import com.cooper.binge.companion.seerr.ui.tv.account.previewAccountRows
import com.cooper.binge.companion.seerr.ui.tv.account.previewAccountView
import com.cooper.binge.companion.seerr.ui.tv.account.toProfileState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.previewTitleView
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val USER_ID = 7

/**
 * The account's page on the real overlay host, with the page as the app draws it on the design system's profile page and only the view
 * models stood in for, under a real D-pad: arrival is on Your settings, Up from the first row returns to it, a title opens above the page and
 * Back returns to the card that opened it, and Back from the page closes it onto the shell.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvAccountJourneyFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack
    private var settingsOpened = 0

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref) },
                    accountEntry = { _, closer -> AccountStandIn(closer, owned) },
                    gridEntry = {},
                ) {}
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun TitleStandIn(ref: TvTitleRef) {
        TvTitlePage(
            view = previewTitleView(request = null),
            actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}),
            actionsFocus = remember(ref) { FocusRequester() },
        )
    }

    @Composable
    private fun AccountStandIn(
        closer: TvOverlayCloser,
        owned: TvOverlayStack,
    ) {
        TvProfilePage(
            state =
                TvAccountState.Ready(previewAccountView()).toProfileState(
                    previewAccountRows(),
                    TvAccountActions(onOpenSettings = { settingsOpened++ }, onRetry = {}),
                ),
            closer = closer,
            onItemClick = { _, index, _ -> owned.openTitle(TitleKind.Movie, index + 1) },
            extras = { null },
            onNeedExtras = {},
        )
    }

    private fun top(): NavKey = composeTestRule.runOnUiThread { stack.backStack.last() }

    private fun back() {
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
    }

    private fun openAccount() {
        composeTestRule.runOnUiThread { stack.openAccount(USER_ID) }
        composeTestRule.waitForIdle()
    }

    @Test
    fun arrivalIsOnYourSettings() {
        setHost()
        openAccount()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, settingsOpened)
        assertEquals(TvAccountRef(USER_ID), top())
    }

    @Test
    fun upFromTheFirstRowReturnsToYourSettings() {
        setHost()
        openAccount()
        composeTestRule.pressOnRoot(Key.DirectionDown)

        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, settingsOpened)
    }

    @Test
    fun aTitleOpensAboveThePageAndBackReturnsToTheSameCard() {
        setHost()
        openAccount()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val title = top()
        assertEquals(TvTitleRef(TitleKind.Movie, 2), title)

        back()
        assertEquals(TvAccountRef(USER_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("OK lands on the card the title was opened from", title, top())
    }

    @Test
    fun backFromThePageClosesItOntoTheShell() {
        setHost()
        openAccount()

        back()

        assertEquals(TvShellRoute, top())
    }

    @Test
    fun thePageSurvivesTheActivityBeingRecreated() {
        setHost()
        openAccount()

        composeTestRule.scenario.recreate()
        setHost()

        assertEquals(TvAccountRef(USER_ID), top())
    }
}
