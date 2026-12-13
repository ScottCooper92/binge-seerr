package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCollectionRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCrewRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.tvPage
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TvOverlayStackTest {
    @get:Rule
    val composeTestRule = createSeerrComposeRule()

    private companion object {
        const val COLLECTION_ID = 900
        const val PERSON_ID = 42
        const val SIZE_DP = 10
    }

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
    fun theOpenPagesComeBackAfterTheProcessWasKilled() {
        val handle = SavedStateHandle()
        val stack = TvOverlayStack(handle)
        stack.open(grid)
        stack.open(movie)

        // What the system keeps of the handle across a kill, and nothing of the view model: a new stack reads only that.
        val restored = TvOverlayStack(survivingKill(handle))

        assertEquals(listOf<Any>(TvShellRoute, grid, movie), restored.backStack.toList())
    }

    @Test
    fun aTitleOpenedOnARequestKeepsTheRequestAcrossAKill() {
        val handle = SavedStateHandle()
        val onRequest = TvTitleRef(TitleKind.Movie, 1, openRequestId = 12)
        TvOverlayStack(handle).open(onRequest)

        val restored = TvOverlayStack(survivingKill(handle))

        assertEquals(listOf<Any>(TvShellRoute, onRequest), restored.backStack.toList())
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

    @Test
    fun aPersonOpensFromATitleAndATitleFromThePersonAndBackWalksDownThree() {
        val stack = TvOverlayStack()

        stack.open(movie)
        stack.openPerson(PERSON_ID)
        stack.openTitle(TitleKind.Series, 1)

        assertEquals(listOf<Any>(TvShellRoute, movie, TvPersonRef(PERSON_ID), series), stack.backStack.toList())
        stack.pop()
        assertEquals(TvPersonRef(PERSON_ID), stack.backStack.last())
    }

    @Test
    fun aCollectionOpensFromATitleAndATitleFromTheCollectionAndBackWalksDownThree() {
        val stack = TvOverlayStack()

        stack.open(movie)
        stack.openCollection(COLLECTION_ID)
        stack.openTitle(TitleKind.Series, 1)

        assertEquals(listOf<Any>(TvShellRoute, movie, TvCollectionRef(COLLECTION_ID), series), stack.backStack.toList())
        stack.pop()
        assertEquals(TvCollectionRef(COLLECTION_ID), stack.backStack.last())
        stack.pop()
        assertEquals(movie, stack.backStack.last())
        stack.pop()
        assertFalse(stack.covered)
    }

    @Test
    fun thePersonAlreadyOnTopOpensNothingAgain() {
        val stack = TvOverlayStack()

        stack.openPerson(PERSON_ID)
        stack.openPerson(PERSON_ID)

        assertEquals(2, stack.backStack.size)
    }

    @Test
    fun theCollectionAlreadyOnTopOpensNothingAgain() {
        val stack = TvOverlayStack()

        stack.openCollection(COLLECTION_ID)
        stack.openCollection(COLLECTION_ID)

        assertEquals(2, stack.backStack.size)
    }

    @Test
    fun aPersonIsSavedAndComesBackAfterTheProcessWasKilled() {
        val handle = SavedStateHandle()
        val stack = TvOverlayStack(handle)
        stack.open(movie)
        stack.openPerson(PERSON_ID)

        val restored = TvOverlayStack(survivingKill(handle))

        assertEquals(listOf<Any>(TvShellRoute, movie, TvPersonRef(PERSON_ID)), restored.backStack.toList())
    }

    @Test
    fun aCollectionIsSavedAndComesBackAfterTheProcessWasKilled() {
        val handle = SavedStateHandle()
        val stack = TvOverlayStack(handle)
        stack.open(movie)
        stack.openCollection(COLLECTION_ID)

        val restored = TvOverlayStack(survivingKill(handle))

        assertEquals(listOf<Any>(TvShellRoute, movie, TvCollectionRef(COLLECTION_ID)), restored.backStack.toList())
    }

    @Test
    fun aResultOpensThePageOfItsKind() {
        assertEquals(TvTitleRef(TitleKind.Movie, 5), TitleKind.Movie.tvPage(5))
        assertEquals(TvTitleRef(TitleKind.Series, 5), TitleKind.Series.tvPage(5))
        assertEquals(TvPersonRef(5), TitleKind.Person.tvPage(5))
        assertEquals(TvCollectionRef(5), TitleKind.Collection.tvPage(5))
    }

    @Test
    fun theBackReleaseIsForwardedOnlyWhereThePlatformWillNotDispatchIt() {
        assertFalse("API 30 has no platform dispatch", platformDispatchesBack(30, callbackEnabled = true))
        assertTrue(platformDispatchesBack(33, callbackEnabled = true))
        assertTrue(platformDispatchesBack(36, callbackEnabled = true))
        assertFalse("the callback is off", platformDispatchesBack(36, callbackEnabled = false))
        assertTrue("no opt-out in the manifest: on at API 36, target 36", onBackInvokedCallbackEnabled(36, 36))
        assertFalse("Android 13 to 15 leave it off whatever the target", onBackInvokedCallbackEnabled(34, 36))
        assertFalse(onBackInvokedCallbackEnabled(36, 35))
        assertFalse("API 34, target 36 forwards", platformDispatchesBack(34, onBackInvokedCallbackEnabled(34, 36)))
        assertTrue("API 36, target 36 does not forward", platformDispatchesBack(36, onBackInvokedCallbackEnabled(36, 36)))
    }

    @Test
    fun aPressIsDispatchedOnceOnReleaseWhenForwarding() {
        assertEquals(1, dispatchesForOnePress(forward = true))
    }

    @Test
    fun aPressIsNotDispatchedWhenThePlatformWillDoIt() {
        assertEquals(0, dispatchesForOnePress(forward = false))
    }

    private fun dispatchesForOnePress(forward: Boolean): Int {
        var dispatches = 0
        composeTestRule.setContent {
            val focus = remember { FocusRequester() }
            Box(Modifier.tvBackOnKeyUp(forward) { dispatches++ }) { Box(Modifier.size(SIZE_DP.dp).focusRequester(focus).focusable()) }
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        composeTestRule.onRoot().performKeyInput { pressKey(Key.Back) }
        return dispatches
    }

    private fun survivingKill(handle: SavedStateHandle) = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })

    @Test
    fun theAccountPageOpensOnceAndComesBackAfterAKill() {
        val handle = SavedStateHandle()
        val stack = TvOverlayStack(handle)
        stack.openAccount(7)
        stack.openAccount(7)
        stack.openTitle(TitleKind.Movie, 1)

        val restored = TvOverlayStack(survivingKill(handle))

        assertEquals(listOf<Any>(TvShellRoute, TvAccountRef(7), movie), restored.backStack.toList())
    }

    @Test
    fun aTitlesCrewOpensOverTheTitleAndComesBackAfterAKill() {
        val handle = SavedStateHandle()
        val stack = TvOverlayStack(handle)
        stack.open(movie)
        stack.openCrew(TitleKind.Movie, 1)
        stack.openCrew(TitleKind.Movie, 1)

        assertEquals(listOf<Any>(TvShellRoute, movie, TvCrewRef(TitleKind.Movie, 1)), stack.backStack.toList())
        val restored = TvOverlayStack(survivingKill(handle))
        assertEquals(listOf<Any>(TvShellRoute, movie, TvCrewRef(TitleKind.Movie, 1)), restored.backStack.toList())
    }

    @Test
    fun theMenuAndTheAccountPageOpenTheSameWatchlistGridUnderItsHeading() {
        val stack = TvOverlayStack()

        stack.openWatchlist("Watchlist")

        assertEquals(ownWatchlistRoute("Watchlist"), stack.backStack.last())
        assertEquals("Watchlist", (stack.backStack.last() as DiscoverGridRoute).title)
        assertEquals(GridPreset.OwnWatchlist, (stack.backStack.last() as DiscoverGridRoute).preset)
    }
}
