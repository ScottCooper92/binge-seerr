package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.tv.GridColumnWalk
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

private const val CARDS = 40
private const val COLUMNS = 4
private const val ROWS = 6

/**
 * Up and Down in the discovery grid, the page behind a filtered grid and a see-all card, keep their column (#3090): from each of the first four
 * cells, six rows down and six back up, every cell is in the starting cell's column.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvDiscoverGridColumnsTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private fun setGrid(state: DiscoverGridUiState) {
        composeTestRule.setContent {
            BingeTvTheme {
                TvDiscoverGridPage(
                    kind = TitleKind.Movie,
                    state = state,
                    defaultSort = DiscoverSort.PopularityDesc,
                    today = LocalDate.of(2026, 1, 1),
                    actions =
                        TvDiscoverGridActions(
                            onApply = { _, _ -> },
                            onClearAll = {},
                            onClearGroup = {},
                            onRetry = {},
                            onLoadMore = {},
                            onOpenTitle = {},
                            onVisitEnded = {},
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun keepsItsColumn(
        state: DiscoverGridUiState,
        column: Int,
    ) {
        setGrid(state)
        // The pane is beside the cells: the first Right crosses to the first cell.
        composeTestRule.pressOnRoot(Key.DirectionRight)
        repeat(column) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        val walk =
            GridColumnWalk(composeTestRule, COLUMNS) {
                Regex("""Movie (\d+)""").find(it)?.groupValues?.get(1)?.toInt()?.minus(
                    GRID_FIRST - 1,
                )
            }
        assertEquals("the walk starts on cell ${column + 1}", column + 1, walk.focused())

        walk.assertKeepsItsColumn(ROWS)
    }

    private fun filtered() = gridReady(cards = CARDS)

    private fun unfiltered() = gridReady(cards = CARDS, controls = gridControls(filters = DiscoverFilters()))

    @Test
    fun aFilteredGridKeepsColumnOne() = keepsItsColumn(filtered(), 0)

    @Test
    fun aFilteredGridKeepsColumnTwo() = keepsItsColumn(filtered(), 1)

    @Test
    fun aFilteredGridKeepsColumnThree() = keepsItsColumn(filtered(), 2)

    @Test
    fun aFilteredGridKeepsColumnFour() = keepsItsColumn(filtered(), 3)

    @Test
    fun aSeeAllGridKeepsColumnTwo() = keepsItsColumn(unfiltered(), 1)

    @Test
    fun aSeeAllGridKeepsColumnFour() = keepsItsColumn(unfiltered(), 3)
}
