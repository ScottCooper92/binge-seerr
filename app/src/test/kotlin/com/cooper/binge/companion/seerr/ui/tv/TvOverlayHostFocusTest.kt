package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.seeAll
import com.cooper.binge.companion.seerr.discover.sliders.tileGrid
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.tv.discover.CARDS_IN_A_ROW
import com.cooper.binge.companion.seerr.ui.tv.discover.TvDiscoverGridActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvDiscoverGridPage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvDiscoverHub
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.gridReady
import com.cooper.binge.companion.seerr.ui.tv.discover.readyState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TITLE_TAG = "title-page"

/** A view model whose identity says which store a screen resolved it from. */
class StoreProbe : androidx.lifecycle.ViewModel()

/**
 * The overlay host in the real tab shell, with stand-ins for the view models behind a page, under a real D-pad: a tile opens its grid, a
 * card in the grid opens a title over it, Back walks down one level at a time and returns to the card that opened each, the hub is not in
 * the composition under a page, and the pages survive the activity being recreated.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvOverlayHostFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack
    private var outerProbe: StoreProbe? = null
    private var shellProbe: StoreProbe? = null
    private var titleProbe: StoreProbe? = null

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                outerProbe = viewModel<StoreProbe>()
                stack = owned
                val content = remember { FocusRequester() }
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref ->
                        titleProbe = viewModel<StoreProbe>()
                        TitleStandIn(ref)
                    },
                    gridEntry = { GridStandIn(owned) },
                ) {
                    shellProbe = viewModel<StoreProbe>()
                    TvTabShell(
                        tab = TvTab.Movies,
                        tabs = listOf(TvTab.Movies, TvTab.Requests),
                        home = TvTab.Movies,
                        onSelectTab = {},
                        sheetOpen = false,
                        onOpenSheet = {},
                        onCloseSheet = {},
                        account = TvTopBarAccount(name = "Ada", avatarUrl = null),
                        contentRequester = content,
                    ) {
                        TvDiscoverHub(
                            tab = HubTab.Movies,
                            state = readyState(hero = emptyList()),
                            onRetry = {},
                            onOpenTitle = { owned.openTitle(it.kind, it.tmdbId) },
                            onOpenTile = { row, tile ->
                                row.tileGrid(tile)?.let { owned.open(DiscoverGridRoute(it.kind, it.preset, tile.name)) }
                            },
                            onSeeAll = { row, title -> row.seeAll()?.let { owned.open(DiscoverGridRoute(it.kind, it.preset, title)) } },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun GridStandIn(owned: TvOverlayStack) {
        TvDiscoverGridPage(
            kind = TitleKind.Movie,
            state = gridReady(),
            defaultSort = DiscoverSort.PopularityDesc,
            actions =
                TvDiscoverGridActions(
                    onApply = { _, _ -> },
                    onClearAll = {},
                    onClearGroup = {},
                    onRetry = {},
                    onLoadMore = {},
                    onOpenTitle = { owned.openTitle(it.kind, it.tmdbId) },
                ),
        )
    }

    @Composable
    private fun TitleStandIn(ref: TvTitleRef) {
        val requester = remember { FocusRequester() }
        Box(Modifier.fillMaxSize().focusRequester(requester).focusable()) { BasicText("$TITLE_TAG ${ref.tmdbId}") }
        LaunchedEffect(Unit) { requester.requestFocus() }
    }

    private fun top(): NavKey = composeTestRule.runOnUiThread { stack.backStack.last() }

    private fun openFirstTile() {
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    @Test
    fun aTileOpensItsGridAndBackReturnsToTheSameTile() {
        setHost()

        openFirstTile()
        val opened = top()
        assertTrue("OK on a tile opens its grid", opened is DiscoverGridRoute)

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the grid", TvShellRoute, top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the tile again, which opens the same grid", opened, top())
    }

    @Test
    fun seeAllOpensTheRowsGridAndBackReturnsToTheSameCard() {
        setHost()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        repeat(CARDS_IN_A_ROW) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val opened = top()
        assertTrue("OK on See all opens the row's grid", opened is DiscoverGridRoute)

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the grid", TvShellRoute, top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on See all again, which opens the same grid", opened, top())
    }

    @Test
    fun theHubIsNotInTheCompositionUnderAPage() {
        setHost()
        composeTestRule.onNode(hasText("Popular movies")).assertIsDisplayed()

        openFirstTile()
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodes(hasText("Popular movies")).assertCountEquals(0)
    }

    @Test
    fun aTitleOpenedFromTheGridClosesBackOntoTheGridAndTheSameCell() {
        setHost()
        openFirstTile()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val title = top() as TvTitleRef
        composeTestRule.onNodeWithText("$TITLE_TAG ${title.tmdbId}").assertIsDisplayed()

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertTrue("Back closes the title onto the grid", top() is DiscoverGridRoute)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the cell the title was opened from", title, top())

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the grid", TvShellRoute, top())
    }

    @Test
    fun theGridAndTheTitleOverItSurviveTheActivityBeingRecreated() {
        setHost()
        openFirstTile()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val title = top() as TvTitleRef

        composeTestRule.scenario.recreate()
        setHost()

        assertEquals("the title is still on top", title, top())
        composeTestRule.onNodeWithText("$TITLE_TAG ${title.tmdbId}").assertIsDisplayed()
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertTrue("and the grid is under it", top() is DiscoverGridRoute)
    }

    @Test
    fun theShellResolvesItsViewModelsFromTheStoreItsCallbacksUseAndAPageFromItsOwn() {
        setHost()
        openFirstTile()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertTrue("the shell shares the caller's store", shellProbe === outerProbe)
        assertTrue("a page has a store of its own", titleProbe !== outerProbe)
    }
}
