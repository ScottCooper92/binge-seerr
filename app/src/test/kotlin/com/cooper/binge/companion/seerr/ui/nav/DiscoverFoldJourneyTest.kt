package com.cooper.binge.companion.seerr.ui.nav

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.navigation3.runtime.NavKey
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.HomeRoute
import com.cooper.binge.companion.seerr.ui.ShellRoute
import com.cooper.binge.companion.seerr.ui.shell.SeerrTab
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val TABLET = "w900dp-h800dp"

private const val PHONE = "w400dp-h800dp"

private const val RATED = "Movies · Highest rated"

private const val VOTES = "300 votes or more"

private const val SHORT_TABLET = "w900dp-h400dp"

private const val SHORT_PHONE = "w400dp-h400dp"

private const val LAST_ROW = 7

/** Below the collapsed bar's own action (at 20px) and above the pill under the large title (at 64px), one pixel to the dp. */
private const val BAR_HEIGHT_PX = 40f

private const val POPULAR = "Popular movies · Most popular"

/**
 * The Discover tab's grid and the copy of it a fold pushes above the shell are one state (#3219): a choice made in either is
 * there in the other, and a grid opened from "Browse all" while folded is not that state.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = TABLET)
class DiscoverFoldJourneyTest {
    @get:Rule
    internal val host = RealNavHostRule(this)

    @After
    fun flagOff() {
        NavHostActivity.discoveryEnabled = false
    }

    private fun openTheTabRatedHighest() {
        NavHostActivity.discoveryEnabled = true
        host.connectDemo()
        host.launch(HomeRoute)
        host.awaitShowing(host.string(DiscoverR.string.hubs_row_recently_added))
        host.compose.onNodeWithTag("tab_discover").performClick()
        applyInSheet(host.string(DiscoverR.string.grid_sort_rating_desc))
        host.awaitShowing(RATED)
    }

    @Test
    fun `a filter removed while folded is gone after the unfold, and the order chosen before is kept`() {
        openTheTabRatedHighest()
        host.await("the grid's default vote filter") { host.isShowing(VOTES) }

        host.rotate(PHONE)
        host.awaitShowing(RATED)
        host.awaitShowing(VOTES)
        host.compose.onNodeWithContentDescription("Remove filter", substring = true).performClick()
        host.await("the filter gone on the folded copy") { !host.isShowing(VOTES) }
        host.rotate(TABLET)

        host.awaitShowing(RATED)
        host.await("the filter gone on the tab") { !host.isShowing(VOTES) }
        val route = host.tabStack(SeerrTab.Discover).lastOrNull() as DiscoverGridRoute
        assertEquals("the tab's route carries the removal", null, route.filters?.voteCountMin)
        assertEquals(DiscoverSort.RatingDesc, route.sort)
    }

    @Test
    fun `an open filter sheet is still open after a fold and a closed one is still closed after the unfold`() {
        openTheTabRatedHighest()
        val show = host.string(DiscoverR.string.grid_filters_show_results)
        host.clickUntil(
            "the filters sheet shows",
            target = { host.compose.onNodeWithContentDescription("Open filters", substring = true) },
            reached = { host.isShowing(show) },
        )

        host.rotate(PHONE)

        host.awaitShowing(show)
        host.clickUntil(
            "the sheet closed",
            target = { host.compose.onNodeWithText(show) },
            reached = { !host.isShowing(show) },
        )
        host.rotate(TABLET)

        host.awaitShowing(RATED)
        host.compose.waitForIdle()
        assertFalse("the sheet closed on the copy stays closed on the tab", host.isShowing(show))
    }

    private fun openTheTab() {
        NavHostActivity.discoveryEnabled = true
        host.connectDemo()
        host.launch(HomeRoute)
        host.awaitShowing(host.string(DiscoverR.string.hubs_row_recently_added))
        host.compose.onNodeWithTag("tab_discover").performClick()
    }

    /** The grid scrolls vertically; the chip row above it scrolls sideways. */
    private val grid = hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun scrolledTo(): Float =
        host.compose
            .onNode(grid)
            .fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .value()

    private fun scrollDown() {
        host.compose.onNode(grid).performScrollToIndex(LAST_ROW)
        host.compose.waitForIdle()
        assertTrue("the grid did not scroll, so the test proves nothing", scrolledTo() > 0f)
    }

    @Test
    fun `changing the order on the tab returns the list to the top`() {
        openTheTab()
        host.rotate(SHORT_TABLET)
        awaitFilters()
        scrollDown()

        applyInSheet(host.string(DiscoverR.string.grid_sort_rating_desc))

        host.await("the list back at the top") { scrolledTo() == 0f }
    }

    @Test
    fun `changing the order on the pushed copy returns the list to the top, and the fold itself does not`() {
        openTheTab()
        host.rotate(SHORT_PHONE)
        awaitFilters()
        scrollDown()
        host.rotate(SHORT_TABLET)
        awaitFilters()
        host.rotate(SHORT_PHONE)
        awaitFilters()
        assertTrue("a fold and an unfold left the place alone", scrolledTo() > 0f)

        applyInSheet(host.string(DiscoverR.string.grid_sort_rating_desc))

        host.await("the list back at the top") { scrolledTo() == 0f }
    }

    /**
     * Whether the Filters pill is under the large title. The action in the collapsed bar is always there, at the bar's own height; the pill
     * is a second control, lower on the screen, and leaves with the large bar when it collapses.
     */
    private fun pillUnderTitleShowing(): Boolean =
        host.compose
            .onAllNodes(hasContentDescription("Open filters", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .any { it.boundsInRoot.top > BAR_HEIGHT_PX }

    @Test
    fun `a list that opens away from the top, as after a fold, has its bar collapsed, and one at the top has it expanded`() {
        openTheTab()
        host.rotate(SHORT_PHONE)
        awaitFilters()
        host.await("the bar expanded at the top") { pillUnderTitleShowing() }
        scrollDown()
        host.rotate(SHORT_TABLET)
        awaitFilters()
        host.rotate(SHORT_PHONE)
        awaitFilters()

        host.await("the folded copy's bar collapsed over the scrolled list") { !pillUnderTitleShowing() }
    }

    @Test
    fun `Browse all while folded starts from default filters and leaves the tab's as they were`() {
        openTheTabRatedHighest()
        host.rotate(PHONE)
        host.awaitShowing(RATED)
        host.back()
        host.awaitShowing(host.string(DiscoverR.string.hubs_browse_all_movies))

        host.compose.onNodeWithText(host.string(DiscoverR.string.hubs_browse_all_movies)).performClick()

        host.awaitShowing(POPULAR)
        assertFalse("the Browse all grid did not take the tab's order", host.isShowing(RATED))
        host.back()
        host.rotate(TABLET)
        host.compose.onNodeWithTag("tab_discover").performClick()
        host.awaitShowing(RATED)
    }

    @Test
    fun `Back on the pushed copy then an unfold stays on the start tab`() {
        openTheTabRatedHighest()
        host.rotate(PHONE)
        host.awaitShowing(RATED)

        host.back()
        host.awaitShowing(host.string(DiscoverR.string.hubs_browse_all_movies))
        host.rotate(TABLET)

        host.awaitShowing(host.string(DiscoverR.string.hubs_row_recently_added))
        assertEquals(listOf<NavKey>(ShellRoute), host.stack())
        assertEquals("the start tab stays selected", SeerrTab.Movies, host.selectedTab())
        host.compose.onNodeWithTag("tab_discover").performClick()
        host.awaitShowing(RATED)
    }

    private fun awaitFilters() =
        host.await("the Filters pill") {
            host.compose
                .onAllNodesWithContentDescription("Open filters", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

    private fun applyInSheet(vararg choices: String) {
        host.await("the Filters pill") {
            host.compose
                .onAllNodesWithContentDescription("Open filters", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        host.clickUntil(
            "the filters sheet shows",
            // The pill also says how many filters are applied, so it is found by its start.
            target = { host.compose.onNodeWithContentDescription("Open filters", substring = true) },
            reached = { host.isShowing(host.string(DiscoverR.string.grid_filters_show_results)) },
        )
        choices.forEach {
            host.compose
                .onAllNodesWithText(it)
                .onLast()
                .performClick()
        }
        host.clickUntil(
            "the sheet closed",
            target = { host.compose.onNodeWithText(host.string(DiscoverR.string.grid_filters_show_results)) },
            reached = { !host.isShowing(host.string(DiscoverR.string.grid_filters_show_results)) },
        )
    }
}
