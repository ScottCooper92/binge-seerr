package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleSearch
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleSearchActions
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val RESULT_COUNT = 40

private fun results() =
    (1..RESULT_COUNT).map { TitleResult(TitleKind.Movie, it, "Result $it", "2024", null, null, null, null, TitleAvailability.None, null) }

/** Up and Down in the search results grid keep their column (#3090). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvSearchGridColumnsTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private fun setSearch() {
        val all = results()
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitleSearch(
                    state =
                        TitleSearchUiState.Ready(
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
                        ),
                    actions =
                        TvTitleSearchActions(
                            onQueryChange = {},
                            onSubmit = {},
                            onRecent = {},
                            onRetry = {},
                            onLoadMore = {},
                            onOpenTitle = {},
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun keepsItsColumn(column: Int) {
        setSearch()
        // The query pane is beside the results: the first Down takes focus into it, and Right crosses to the first result.
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        repeat(column) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        val walk =
            GridColumnWalk(composeTestRule, COLUMNS) {
                Regex("""Result (\d+)""")
                    .find(it)
                    ?.groupValues
                    ?.get(1)
                    ?.toInt()
            }
        assertEquals("the walk starts on result ${column + 1}", column + 1, walk.focused())

        walk.assertKeepsItsColumn(ROWS)
    }

    @Test
    fun upAndDownKeepColumnOne() = keepsItsColumn(0)

    @Test
    fun upAndDownKeepColumnTwo() = keepsItsColumn(1)

    @Test
    fun upAndDownKeepColumnThree() = keepsItsColumn(2)

    @Test
    fun upAndDownKeepColumnFour() = keepsItsColumn(3)

    private companion object {
        const val COLUMNS = 4
        const val ROWS = 6
    }
}
