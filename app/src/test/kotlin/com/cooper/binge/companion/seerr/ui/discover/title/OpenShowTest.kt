package com.cooper.binge.companion.seerr.ui.discover.title

import androidx.compose.runtime.mutableStateListOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.HomeRoute
import com.cooper.binge.companion.seerr.ui.SeriesEpisodeRoute
import com.cooper.binge.companion.seerr.ui.SeriesEpisodesRoute
import com.cooper.binge.companion.seerr.ui.TitleDetailRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** The Show link on an episode's page: it returns to the show's page where one is open, so the stack never holds it twice. */
class OpenShowTest {
    private fun stackOf(vararg keys: NavKey) = NavBackStack(mutableStateListOf(*keys))

    @Test
    fun `an episode opened from its show goes back to that page`() {
        val show = TitleDetailRoute(TitleKind.Series, 1399)
        val stack = stackOf(HomeRoute, show, SeriesEpisodesRoute(1399, "Show", 1), SeriesEpisodeRoute(1399, "Show", 1, 1))

        stack.openShow(1399)

        assertEquals(listOf(HomeRoute, show), stack.toList())
        assertSame("the page that was open stays, with its state", show, stack.last())
    }

    @Test
    fun `an episode with no show page below opens one`() {
        val stack = stackOf(HomeRoute, TitleDetailRoute(TitleKind.Series, 7), SeriesEpisodeRoute(1399, "Show", 1, 1))

        stack.openShow(1399)

        assertEquals(TitleDetailRoute(TitleKind.Series, 1399), stack.last())
        assertEquals(4, stack.size)
    }

    @Test
    fun `a film with the same id is not the show`() {
        val stack = stackOf(HomeRoute, TitleDetailRoute(TitleKind.Movie, 1399), SeriesEpisodeRoute(1399, "Show", 1, 1))

        stack.openShow(1399)

        assertEquals(TitleDetailRoute(TitleKind.Series, 1399), stack.last())
    }
}
