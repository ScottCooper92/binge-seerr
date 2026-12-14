package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isFocused
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A row that comes back above the one the user is on, as a return reads a failed row again (#3200): focus stays on the card it was on,
 * and nothing is asked of the user.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvHubRowArrivalTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val full = readyState()

    /** The hub as it stood while its genre row, between the two card rows, had failed. */
    private var state: DiscoverHubUiState by mutableStateOf(full.copy(rows = full.rows.filterNot { it.row.sliderId == GENRE_ROW_ID }))

    private fun setShell() {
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

    /** Focus is on the row that holds the card, which describes itself by the titles in it and the one it is on. */
    private fun focusedOnCard(id: Int) =
        composeTestRule.onAllNodes(isFocused() and hasContentDescription("Movie $id", substring = true)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun aRowThatArrivesAboveTheFocusedCardLeavesFocusOnIt() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        assertTrue("on the first card of the row below, before the row arrives", focusedOnCard(UPCOMING_FIRST))

        state = full
        composeTestRule.waitForIdle()

        assertTrue("and still there once the row above it is in", focusedOnCard(UPCOMING_FIRST))
    }

    @Test
    fun aHeroAndARowThatArriveTogetherAboveTheFocusedCardLeaveFocusOnIt() {
        state = full.copy(rows = full.rows.filterNot { it.row.sliderId == GENRE_ROW_ID }, hero = emptyList(), heroPlace = false)
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        assertTrue("on the first row, with no hero above it", focusedOnCard(POPULAR_FIRST))
        composeTestRule.pressOnRoot(Key.DirectionDown)
        assertTrue("on the row below", focusedOnCard(UPCOMING_FIRST))

        state = full
        composeTestRule.waitForIdle()

        assertTrue("and still there once the hero and the row above it are in", focusedOnCard(UPCOMING_FIRST))
    }

    private companion object {
        const val GENRE_ROW_ID = 2
    }
}
