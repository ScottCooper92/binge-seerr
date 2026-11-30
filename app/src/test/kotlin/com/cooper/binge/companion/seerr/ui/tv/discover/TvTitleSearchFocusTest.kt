package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Search tab under a real D-pad: a result opens by OK, a failed search offers a focusable Try again, and an empty one says so. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleSearchFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<TitleResult>()
    private var retries = 0
    private var state: TitleSearchUiState by mutableStateOf(ready())

    private fun setPage() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitleSearch(
                    state = state,
                    actions =
                        TvTitleSearchActions(
                            onQueryChange = {},
                            onSubmit = {},
                            onRecent = {},
                            onRetry = { retries++ },
                            onLoadMore = {},
                            onOpenTitle = { opened += it },
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun okOnAResultOpensIt() {
        setPage()

        focusField()
        val cell = composeTestRule.onAllNodes(hasContentDescription("Alpha Film", substring = true) and isFocusable()).onLast()
        cell.requestFocus()
        composeTestRule.waitForIdle()
        cell.assertIsFocused()
        press(Key.DirectionCenter)

        assertEquals(listOf("Alpha Film"), opened.map { it.name })
    }

    @Test
    fun aFailureMovesFocusFromTheFocusedResultToTryAgainAndOkRetries() {
        setPage()
        focusField()
        val cell = composeTestRule.onAllNodes(hasContentDescription("Alpha Film", substring = true) and isFocusable()).onLast()
        cell.requestFocus()
        composeTestRule.waitForIdle()
        cell.assertIsFocused()

        state = TitleSearchUiState.Error("a", SeerrError.Unreachable)
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isFocused()).assert(hasText("Try again", substring = true, ignoreCase = true))
        press(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun aSearchWithNoMatchSaysSo() {
        state = TitleSearchUiState.NoResults("zzz", "zzz", SearchType.All)
        setPage()

        composeTestRule.onAllNodes(hasText("zzz", substring = true)).assertCountEquals(2)
    }

    /** The design system's own tests put focus in the field first: a request on a cell alone does not take. */
    private fun focusField() {
        val field = composeTestRule.onNode(hasContentDescription("Search movies", substring = true) and !hasSetTextAction())
        field.requestFocus()
        composeTestRule.waitForIdle()
        field.assertIsFocused()
    }

    private fun press(key: Key) {
        composeTestRule.onRoot().performKeyInput { pressKey(key) }
        composeTestRule.waitForIdle()
    }

    private fun ready(): TitleSearchUiState.Ready {
        val all = listOf(title(TitleKind.Movie, 1, "Alpha Film"), title(TitleKind.Series, 2, "Beta Show"))
        return TitleSearchUiState.Ready(
            text = "a",
            results = all,
            loaded = all.size,
            type = SearchType.All,
            counts = emptyMap(),
            genreNames = emptyMap(),
            hasMore = false,
            appending = false,
            appendFailed = false,
            query = "a",
        )
    }

    private fun title(
        kind: TitleKind,
        id: Int,
        name: String,
    ) = TitleResult(kind, id, name, "2024", null, null, null, null, TitleAvailability.None, null)
}
