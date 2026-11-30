package com.cooper.binge.companion.seerr.ui.tv

import androidx.lifecycle.SavedStateHandle
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvOverlayStackTest {
    private val movie = TvTitleRef(TitleKind.Movie, 1)
    private val series = TvTitleRef(TitleKind.Series, 1)
    private val grid = DiscoverGridRoute(TitleKind.Movie, GridPreset.Genre(18), "Drama")

    @Test
    fun theShellIsTheBaseAndNothingIsOpenOverItAtFirst() {
        val stack = TvOverlayStack()

        assertEquals(listOf<Any>(TvShellRoute), stack.backStack.toList())
        assertFalse(stack.covered)
        assertFalse("Back at the shell is the shell's", stack.pop())
    }

    @Test
    fun aPageOpensOverTheShellAndABackClosesIt() {
        val stack = TvOverlayStack()

        stack.open(movie)

        assertTrue(stack.covered)
        assertTrue(stack.pop())
        assertEquals(listOf<Any>(TvShellRoute), stack.backStack.toList())
    }

    @Test
    fun aTitleOpenedFromAGridStacksAboveTheGridAndBackWalksDown() {
        val stack = TvOverlayStack()

        stack.open(grid)
        stack.openTitle(TitleKind.Series, 1)

        assertEquals(listOf<Any>(TvShellRoute, grid, series), stack.backStack.toList())
        stack.pop()
        assertEquals(grid, stack.backStack.last())
        stack.pop()
        assertEquals(TvShellRoute, stack.backStack.last())
    }

    @Test
    fun aMovieAndASeriesWithOneIdAreTwoPages() {
        val stack = TvOverlayStack()

        stack.open(movie)
        stack.open(series)

        assertEquals(3, stack.backStack.size)
    }

    @Test
    fun aKindWithNoPageAndThePageAlreadyOnTopOpenNothing() {
        val stack = TvOverlayStack()

        stack.openTitle(TitleKind.Person, 1)
        stack.openTitle(TitleKind.Collection, 1)
        assertFalse(stack.covered)
        stack.open(movie)
        stack.open(movie)

        assertEquals(2, stack.backStack.size)
    }

    @Test
    fun theShellOwesFocusOnceAfterItWasCoveredAndNotAfterAPageOverAPage() {
        val stack = TvOverlayStack()
        assertFalse("a first showing owes nothing", stack.takeShellFocusOwed())

        stack.open(grid)
        stack.open(movie)

        assertTrue(stack.takeShellFocusOwed())
        assertFalse("owed once", stack.takeShellFocusOwed())
        stack.open(series)
        assertFalse("a page over a page leaves the shell as it is", stack.takeShellFocusOwed())
    }

    @Test
    fun theOpenPagesAndWhatTheShellOwesComeBackAfterTheProcessWasKilled() {
        val handle = SavedStateHandle()
        val stack = TvOverlayStack(handle)
        stack.open(grid)
        stack.open(movie)

        // What the system keeps of the handle across a kill, and nothing of the view model: a new stack reads only that.
        val restoredHandle = survivingKill(handle)
        val restored = TvOverlayStack(restoredHandle)

        assertEquals(listOf<Any>(TvShellRoute, grid, movie), restored.backStack.toList())
        assertTrue("the shell still owes the focus it was covered with", restored.takeShellFocusOwed())
        assertFalse("and once paid, a second kill does not owe it again", TvOverlayStack(survivingKill(restoredHandle)).shellOwesFocus)
    }

    @Test
    fun aPopIsSavedToo() {
        val handle = SavedStateHandle()
        val stack = TvOverlayStack(handle)
        stack.open(movie)
        stack.pop()

        val restored = TvOverlayStack(survivingKill(handle))

        assertEquals(listOf<Any>(TvShellRoute), restored.backStack.toList())
    }

    private fun survivingKill(handle: SavedStateHandle) = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
}
