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
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private val Tabs = listOf(TvTab.Search, TvTab.Tv, TvTab.Requests)

/**
 * The TV hub as the shell hosts it, under a real D-pad: the same hub as Movies for the series side, so it reads its extras as a series, Up
 * reaches the TV tab, Back goes page to tab, and its rows come in the server's order.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvSeriesTabFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<Int>()
    private val tiles = mutableListOf<Int>()
    private val extrasReads = mutableListOf<Pair<TitleKind, Int>>()
    private var extrasFail = false
    private var state: DiscoverHubUiState by mutableStateOf(readyState(hero = listOf(hero(HubTab.Series)), tab = HubTab.Series))
    private var tab by mutableStateOf(TvTab.Tv)

    private fun setShell() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTabShell(
                    tab = tab,
                    tabs = Tabs,
                    home = TvTab.Tv,
                    onSelectTab = { tab = it },
                    sheetOpen = false,
                    onOpenSheet = {},
                    onCloseSheet = {},
                    account = TvTopBarAccount(name = "Ada Lovelace", avatarUrl = null),
                    contentRequester = remember { FocusRequester() },
                ) {
                    TvDiscoverHub(
                        tab = HubTab.Series,
                        state = state,
                        onRetry = {},
                        onOpenTitle = { card: HubCard -> opened += card.tmdbId },
                        onOpenTile = { _, tile -> tiles += tile.id },
                        loadExtras = { kind, id ->
                            extrasReads += kind to id
                            if (extrasFail) null else HubTitleExtras("A synopsis.", "2024", null, 3, "TV-MA")
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun theHeroTakesTheShellsArrivalAndOkOpensItsTitle() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(HERO_ID), opened)
    }

    @Test
    fun theHeroAndACardReadTheirExtrasAsSeries() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)

        assertEquals(listOf(TitleKind.Series to HERO_ID), extrasReads.filter { it.second == HERO_ID })
        assertEquals(listOf(TitleKind.Series to POPULAR_FIRST), extrasReads.filter { it.second == POPULAR_FIRST })
    }

    @Test
    fun theHeroAndTheFocusedCardsNamesAreDrawn() {
        setShell()

        assertTrue("the hero's name", composeTestRule.onAllNodes(hasText("Hero Show")).fetchSemanticsNodes().isNotEmpty())
        composeTestRule.pressOnRoot(Key.DirectionDown)
        assertTrue("the focused card's name", composeTestRule.onAllNodes(hasText("Show $POPULAR_FIRST")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun aFailedExtrasReadLeavesTheHeroUsable() {
        extrasFail = true
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(HERO_ID), opened)
    }

    @Test
    fun theRowsFollowTheServersOrderAndATileRowIsAmongThem() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("the second row is the genre tiles, and OK opens the tile", listOf(1), tiles)
        assertEquals(emptyList<Int>(), opened)

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("the third row is Upcoming", listOf(UPCOMING_FIRST), opened)
    }

    @Test
    fun upFromThePageReachesTheTvTabAndBackGoesPageToTab() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionUp)
        item(R.string.shell_tab_tv).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        pressBack()

        item(R.string.shell_tab_tv).assertIsFocused()
    }

    @Test
    fun anEmptyHubSaysSoAndLeavesFocusOnTheBar() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        item(R.string.shell_tab_tv).assertIsFocused()

        state = DiscoverHubUiState.Empty
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText(string(DiscoverR.string.hubs_empty_message))).assertExists()
        composeTestRule.onNode(hasText(string(UiR.string.action_try_again))).assertDoesNotExist()
        item(R.string.shell_tab_tv).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        item(R.string.shell_tab_tv).assertIsFocused()
    }

    private fun item(labelRes: Int) = composeTestRule.onNode(hasContentDescription(string(labelRes)))

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }
}
