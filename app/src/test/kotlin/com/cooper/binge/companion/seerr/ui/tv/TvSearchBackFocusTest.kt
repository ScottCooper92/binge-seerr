package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.viewmodel.compose.viewModel
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleSearch
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleSearchActions
import com.cooper.binge.companion.seerr.ui.tv.discover.tvPage
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val RESULT_COUNT = 24

private fun result(
    id: Int,
    kind: TitleKind = TitleKind.Movie,
) = TitleResult(kind, id, "Result $id", "2024", null, null, null, null, TitleAvailability.None, null)

private fun readyResults(firstKind: TitleKind = TitleKind.Movie): TitleSearchUiState.Ready {
    val all = (1..RESULT_COUNT).map { result(it, if (it == 1) firstKind else TitleKind.Movie) }
    return TitleSearchUiState.Ready(
        text = "result",
        results = all,
        loaded = all.size,
        type = SearchType.All,
        counts = emptyMap(),
        genreNames = emptyMap(),
        hasMore = false,
        appending = false,
        appendFailed = false,
        query = "result",
    )
}

/**
 * The Search tab inside the overlay host, under a real D-pad: a result opens its title over the shell, and Back puts focus on the result
 * that opened it, for one in the first row and for one further down, rather than on the search field.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvSearchBackFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack

    private fun setHost(firstKind: TitleKind = TitleKind.Movie) {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                val content = remember { FocusRequester() }
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref) },
                    personEntry = { ref, _ -> PersonStandIn(ref) },
                    gridEntry = {},
                ) {
                    TvTabShell(
                        tab = TvTab.Search,
                        tabs = listOf(TvTab.Search, TvTab.Movies),
                        home = TvTab.Search,
                        onSelectTab = {},
                        sheetOpen = false,
                        onOpenSheet = {},
                        onCloseSheet = {},
                        account = TvTopBarAccount(name = "Ada", avatarUrl = null),
                        contentRequester = content,
                    ) {
                        TvTitleSearch(
                            state = readyResults(firstKind),
                            actions =
                                TvTitleSearchActions(
                                    onQueryChange = {},
                                    onSubmit = {},
                                    onRecent = {},
                                    onRetry = {},
                                    onLoadMore = {},
                                    onOpenTitle = { owned.open(it.kind.tvPage(it.tmdbId)) },
                                ),
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun TitleStandIn(ref: TvTitleRef) {
        val requester = remember { FocusRequester() }
        Box(Modifier.fillMaxSize().focusRequester(requester).focusable()) { BasicText("title ${ref.tmdbId}") }
        LaunchedEffect(Unit) { requester.requestFocus() }
    }

    @androidx.compose.runtime.Composable
    private fun PersonStandIn(ref: TvPersonRef) {
        val requester = remember { FocusRequester() }
        Box(Modifier.fillMaxSize().focusRequester(requester).focusable()) { BasicText("person ${ref.personId}") }
        LaunchedEffect(Unit) { requester.requestFocus() }
    }

    private fun top() = composeTestRule.runOnUiThread { stack.backStack.last() }

    private fun openResultAfter(moves: List<Key>): TvTitleRef {
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        moves.forEach { composeTestRule.pressOnRoot(it) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val opened = top() as TvTitleRef
        composeTestRule.onNodeWithText("title ${opened.tmdbId}").assertIsDisplayed()
        return opened
    }

    private fun backAndConfirm(opened: TvTitleRef) {
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the title", TvShellRoute, top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the result the title was opened from", opened, top())
    }

    @Test
    fun backFromAFirstRowResultReturnsToThatResult() {
        setHost()
        val opened = openResultAfter(listOf(Key.DirectionRight))
        backAndConfirm(opened)
    }

    @Test
    fun backFromAResultPastTheFirstRowReturnsToThatResult() {
        setHost()
        val opened = openResultAfter(listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionRight))
        assertTrue("it is not the first result", opened.tmdbId > 1)
        backAndConfirm(opened)
    }

    @Test
    fun backFromAPersonResultReturnsToThatResult() {
        setHost(firstKind = TitleKind.Person)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val opened = top() as TvPersonRef
        composeTestRule.onNodeWithText("person ${opened.personId}").assertIsDisplayed()
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the person", TvShellRoute, top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the result the page was opened from", opened, top())
    }
}
