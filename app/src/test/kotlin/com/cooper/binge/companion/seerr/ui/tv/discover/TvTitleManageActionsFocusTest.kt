package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val FAILED = "Couldn't change your watchlist"

/**
 * The watchlist and Block on a title's page under a real D-pad: each sits after the primary, OK on it asks for what it names, and
 * a failed call is said in place with a Try again that asks again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleManageActionsFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var toggles = 0
    private var blocks = 0
    private var retries = 0
    private var view by mutableStateOf(previewTitleView(watchlist = TvWatchlistAction(onList = false), canBlock = true))
    private var notice by mutableStateOf<TvPageNotice?>(null)

    private fun setPage() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions =
                        TvTitlePageActions(
                            onRequest = {},
                            onOpenTitle = {},
                            onToggleWatchlist = { toggles++ },
                            onBlock = { blocks++ },
                        ),
                    actionsFocus = remember { FocusRequester() },
                    notice = notice,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun okOnTheWatchlistAsksToToggleIt() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, toggles)
        assertEquals(0, blocks)
    }

    @Test
    fun blockComesAfterTheWatchlistAndOkOnItAsksToBlock() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.onNode(hasText(string(DiscoverR.string.title_page_action_block))).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, blocks)
        assertEquals(0, toggles)
    }

    @Test
    fun focusGoesBackToTheEntryWhenBlockLeavesTheRowWhileFocused() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.onNode(hasText(string(DiscoverR.string.title_page_action_block))).assertIsFocused()
        view = previewTitleView(watchlist = TvWatchlistAction(onList = false), canBlock = false)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText("Request")).assertIsFocused()
    }

    @Test
    fun aTitleTheAccountMayNotBlockOrWatchlistOffersNeither() {
        view = previewTitleView()
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(0, toggles)
        assertEquals(0, blocks)
    }

    @Test
    fun aFailedCallIsSaidInPlaceAndTryAgainAsksAgain() {
        notice = TvPageNotice(FAILED) { retries++ }
        setPage()

        composeTestRule.onNode(hasText(FAILED, substring = true)).assertExists()
        repeat(3) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        val tryAgain = string(UiR.string.action_try_again)
        composeTestRule.onNode(hasText(tryAgain).or(hasContentDescription(tryAgain))).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }
}
