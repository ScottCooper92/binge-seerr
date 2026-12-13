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
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.HubTitleExtras
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.HubRowUi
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
import com.binge.designsystem.tv.R as TvR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private val Tabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Requests)

/** A page of a paged row: more than the strip reads at rest, so only a step toward the end asks for the next. */
private const val PAGE_OF_TITLES = 20

/** How many genre tiles the preview hub holds when it has many. */
private const val GENRE_TILES = 6

/**
 * The Movies hub as the shell hosts it, under a real D-pad: the hub claims the shell's arrival, Up reaches the Movies tab, Back goes
 * page to tab, a title is observed by what OK opens, and the failed and empty pages. A tile row is in the hub, and OK on a tile opens its grid.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvMoviesTabFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<Int>()
    private val tiles = mutableListOf<Int>()
    private val seeAlls = mutableListOf<String>()
    private val loadMores = mutableListOf<Int>()
    private val retryMores = mutableListOf<Int>()
    private var retries = 0
    private var extrasFail = false
    private val fakeExtras =
        FakeTitleExtras {
            _,
            _,
            ->
            if (extrasFail) null else HubTitleExtras("A synopsis.", "2024", 112, null, "PG-13")
        }
    private var state: DiscoverHubUiState by mutableStateOf(readyState())
    private var tab by mutableStateOf(TvTab.Movies)

    private fun setShell() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTabShell(
                    tab = tab,
                    tabs = Tabs,
                    home = TvTab.Movies,
                    onSelectTab = { tab = it },
                    sheetOpen = false,
                    onOpenSheet = {},
                    onCloseSheet = {},
                    account = TvTopBarAccount(name = "Ada Lovelace", avatarUrl = null),
                    contentRequester = remember { FocusRequester() },
                ) {
                    TvDiscoverHub(
                        tab = HubTab.Movies,
                        state = state,
                        onRetry = { retries++ },
                        onOpenTitle = { card: HubCard -> opened += card.tmdbId },
                        onOpenTile = { _, tile -> tiles += tile.id },
                        onSeeAll = { _, title -> seeAlls += title },
                        onLoadMore = { loadMores += it.sliderId },
                        onRetryMore = { retryMores += it.sliderId },
                        extras = fakeExtras.state,
                        onNeedExtras = fakeExtras::onNeed,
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
    fun theHeroReadsItsExtrasForTheHubsKindAndItsOwnId() {
        setShell()

        assertEquals(listOf(TitleKind.Movie to HERO_ID), fakeExtras.reads.filter { it.second == HERO_ID })
    }

    @Test
    fun theHeroAndTheFocusedCardsNamesAreDrawn() {
        setShell()

        assertTrue("the hero's name", composeTestRule.onAllNodes(hasText("Hero Movie")).fetchSemanticsNodes().isNotEmpty())
        composeTestRule.pressOnRoot(Key.DirectionDown)
        val card = composeTestRule.onAllNodes(hasText("Movie $POPULAR_FIRST")).fetchSemanticsNodes()
        assertTrue("the focused card's name", card.isNotEmpty())
    }

    @Test
    fun theExtrasTheAppHoldsAreDrawnForTheFocusedTitle() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionDown)

        assertTrue("the age rating the app's cache holds", composeTestRule.onAllNodes(hasText("PG-13")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun aTitleIsReadOnceHoweverOftenFocusReturnsToIt() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionDown)

        assertEquals(1, fakeExtras.reads.count { it.second == HERO_ID })
        assertEquals(1, fakeExtras.reads.count { it.second == POPULAR_FIRST })
    }

    @Test
    fun aFailedExtrasReadLeavesTheHeroUsable() {
        extrasFail = true
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(HERO_ID), opened)
    }

    @Test
    fun downFromTheHeroReachesTheFirstRowAndOkOpensItsFirstTitle() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(POPULAR_FIRST), opened)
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
    fun aPosterRowEndsInSeeAllAndOkOpensItsGridRatherThanATitle() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        repeat(CARDS_IN_A_ROW) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf("Popular movies"), seeAlls)
        assertEquals(emptyList<Int>(), opened)
    }

    @Test
    fun aStepLeftFromSeeAllLandsOnTheRowsLastTitle() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        repeat(CARDS_IN_A_ROW) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        composeTestRule.pressOnRoot(Key.DirectionLeft)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(POPULAR_FIRST + CARDS_IN_A_ROW - 1), opened)
        assertEquals(emptyList<String>(), seeAlls)
    }

    @Test
    fun aStepRightAcrossATileRowOpensThatTileAndTheRowStopsAtItsLast() {
        state = readyState(manyTiles = true)
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        repeat(GENRE_TILES + 2) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("the second tile, then the last one however far right goes", listOf(2, GENRE_TILES), tiles)
    }

    @Test
    fun aTileRowRemembersItsTileWhenFocusLeavesItAndReturns() {
        state = readyState(manyTiles = true)
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(2), tiles)
    }

    @Test
    fun aRowWithNoGridAsksForItsNextPageAsFocusReachesItsEnd() {
        val search = HubRow.Search(9, "Alien", HubTab.Movies, "alien")
        state =
            readyState().copy(
                rows = listOf(HubRowUi.Cards(search, List(PAGE_OF_TITLES) { card(HubTab.Movies, 300 + it) }, hasMore = true)),
                hero = emptyList(),
                heroPlace = false,
            )
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        assertEquals("nothing is asked for at the start of the row", emptyList<Int>(), loadMores)
        repeat(PAGE_OF_TITLES - 3) { composeTestRule.pressOnRoot(Key.DirectionRight) }

        assertTrue("the row asked for its next page near the end", 9 in loadMores)
        assertEquals("and a row with no grid has no See all", emptyList<String>(), seeAlls)
    }

    /**
     * A page that failed ends the row in a Try again card one step past its last title, in place: reading the row asks for nothing, OK on the
     * card asks for that row's page again, and once the server has answered the row carries on past where it was.
     */
    @Test
    fun aRowWhoseNextPageFailedEndsInATryAgainCardThatRetriesAndThenCarriesOn() {
        val search = HubRow.Search(9, "Alien", HubTab.Movies, "alien")

        fun failedRow(
            count: Int,
            failed: Boolean,
        ) = HubRowUi.Cards(search, List(count) { card(HubTab.Movies, 300 + it) }, hasMore = true, appendFailed = failed)
        state = readyState().copy(rows = listOf(failedRow(PAGE_OF_TITLES, failed = true)), hero = emptyList(), heroPlace = false)
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        repeat(PAGE_OF_TITLES) { composeTestRule.pressOnRoot(Key.DirectionRight) }

        assertEquals("a failed page is not asked for by reading the row", emptyList<Int>(), loadMores)
        assertTrue("the row says so in place", composeTestRule.onAllNodes(hasLoadMoreFailure()).fetchSemanticsNodes().isNotEmpty())

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("Try again asks for that row's page", listOf(9), retryMores)

        state = readyState().copy(rows = listOf(failedRow(PAGE_OF_TITLES * 2, failed = false)), hero = emptyList(), heroPlace = false)
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionRight)

        val gone = composeTestRule.onAllNodes(hasLoadMoreFailure()).fetchSemanticsNodes().isEmpty()
        assertTrue("the card is gone once the page came", gone)
        assertEquals("nothing was opened by the card", emptyList<Int>(), opened)
    }

    private fun hasLoadMoreFailure() =
        hasText(string(TvR.string.tv_row_load_more_failed), substring = true) or
            hasContentDescription(string(TvR.string.tv_row_load_more_failed), substring = true)

    @Test
    fun aTileRowHasNoSeeAllBecauseItsTilesAreTheGrids() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(emptyList<String>(), seeAlls)
    }

    @Test
    fun upFromThePageReachesTheMoviesTabAndBackGoesPageToTab() {
        setShell()

        composeTestRule.pressOnRoot(Key.DirectionUp)
        item(R.string.shell_tab_movies).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        pressBack()

        item(R.string.shell_tab_movies).assertIsFocused()
    }

    @Test
    fun aFailedLoadOffersARetry() {
        state = DiscoverHubUiState.Error(SeerrError.Unreachable)
        setShell()

        val retry = composeTestRule.onNode(hasTextExactly(string(UiR.string.action_try_again)) and isFocusable())
        retry.requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    /** The page is replaced under the focused Try again by the rows a recovery loads: focus lands in the page, where Try again's own reload puts it. */
    @Test
    fun rowsThatLoadUnderTheFocusedTryAgainTakeFocusInThePage() {
        state = DiscoverHubUiState.Error(SeerrError.Unreachable)
        setShell()
        composeTestRule.onNode(hasTextExactly(string(UiR.string.action_try_again)) and isFocusable()).requestFocus()
        composeTestRule.waitForIdle()

        state = readyState()
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(HERO_ID), opened)
    }

    @Test
    fun rowsThatLoadWhileFocusIsOnTheTabBarLeaveItThere() {
        state = DiscoverHubUiState.Error(SeerrError.Unreachable)
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        item(R.string.shell_tab_movies).assertIsFocused()

        state = readyState()
        composeTestRule.waitForIdle()

        item(R.string.shell_tab_movies).assertIsFocused()
        assertTrue(opened.isEmpty())
    }

    @Test
    fun anEmptyHubSaysSoAndLeavesFocusOnTheBar() {
        setShell()
        composeTestRule.pressOnRoot(Key.DirectionUp)
        item(R.string.shell_tab_movies).assertIsFocused()

        state = DiscoverHubUiState.Empty
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText(string(DiscoverR.string.hubs_empty_message))).assertExists()
        composeTestRule.onNode(hasText(string(UiR.string.action_try_again))).assertDoesNotExist()
        item(R.string.shell_tab_movies).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        item(R.string.shell_tab_movies).assertIsFocused()
    }

    private fun item(labelRes: Int) = composeTestRule.onNode(hasContentDescription(string(labelRes)))

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }
}
