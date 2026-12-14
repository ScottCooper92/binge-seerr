package com.cooper.binge.companion.seerr.ui.nav

import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
