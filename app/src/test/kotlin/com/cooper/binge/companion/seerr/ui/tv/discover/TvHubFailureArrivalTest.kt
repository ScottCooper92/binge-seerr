package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/**
 * A cold launch into a hub that cannot load: the first Down from where focus starts reaches Try again, whether the failure is there
 * from the first frame or arrives after it (#2934). The failure page claims the shell's arrival, so no key is spent on it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvHubFailureArrivalTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var state: DiscoverHubUiState by mutableStateOf(DiscoverHubUiState.Error(SeerrError.Unreachable))

    private fun launch() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTabShell(
                    tab = TvTab.Movies,
                    tabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Requests),
                    home = TvTab.Movies,
                    onSelectTab = {},
                    sheetOpen = false,
                    onOpenSheet = {},
                    onCloseSheet = {},
                    account = TvTopBarAccount(name = "Ada Lovelace", avatarUrl = null),
                    contentRequester = remember { FocusRequester() },
                ) {
                    TvDiscoverHub(tab = HubTab.Movies, state = state, onRetry = {}, onOpenTitle = {})
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun tryAgain() = composeTestRule.onNode(hasTextExactly(string(UiR.string.action_try_again)) and isFocusable())

    private fun pressDown() {
        composeTestRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeTestRule.waitForIdle()
    }

    @Test
    fun aFailureThereFromTheFirstFrameIsReachedByOneDown() {
        launch()

        pressDown()

        tryAgain().assertIsFocused()
    }

    @Test
    fun aFailureThatArrivesAfterTheFirstFrameIsReachedByOneDown() {
        state = DiscoverHubUiState.Loading()
        launch()

        state = DiscoverHubUiState.Error(SeerrError.Unreachable)
        composeTestRule.waitForIdle()
        pressDown()

        tryAgain().assertIsFocused()
    }
}
