package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.grid.ActiveFilterChip
import com.cooper.binge.companion.seerr.ui.grid.ChipKind
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/**
 * A grid opened from a genre or a keyword draws its filter pane once, whole, when the lists the pane is built from have settled, and
 * not piece by piece as they arrive. Until then the page is its skeleton, and focus goes where it does today once the pane is there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvDiscoverGridSettleTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var grid: DiscoverGridUiState by mutableStateOf(gridReady())
    private var retries = 0
    private val opened = mutableListOf<Int>()

    private fun setGrid() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvDiscoverGridPage(
                    kind = TitleKind.Movie,
                    state = grid,
                    defaultSort = DiscoverSort.PopularityDesc,
                    actions = TvDiscoverGridActions({ _, _ -> }, {}, {}, { retries++ }, {}, { opened += it.tmdbId }),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun controls(
        chip: ActiveFilterChip?,
        settled: Boolean,
    ) = gridControls(vocabulary = fullGridVocabulary().copy(settled = settled)).copy(chip = chip)

    private val genre = ActiveFilterChip(ChipKind.Genre, "Drama")
    private val keyword = ActiveFilterChip(ChipKind.Keyword, "dragon")

    private fun assertSkeletonThenPane(chip: ActiveFilterChip) {
        grid = DiscoverGridUiState.Loading(controls(chip, settled = false))
        setGrid()
        val genres = string(DiscoverR.string.grid_filter_genres)
        composeTestRule.onAllNodesWithText(genres).assertCountEquals(0)
        composeTestRule.onAllNodesWithText(string(DiscoverR.string.grid_filters_sort)).assertCountEquals(0)

        // The titles arriving first change nothing: the pane waits for the lists.
        grid = gridReady(controls = controls(chip, settled = false))
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText(genres).assertCountEquals(0)

        grid = gridReady(controls = controls(chip, settled = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText(genres)).assertIsDisplayed()
    }

    @Test
    fun aGridOpenedOnAGenreIsItsSkeletonUntilTheListsSettleAndThenTheWholePane() = assertSkeletonThenPane(genre)

    @Test
    fun aGridOpenedOnAKeywordIsItsSkeletonUntilTheListsSettleAndThenTheWholePane() = assertSkeletonThenPane(keyword)

    @Test
    fun aFailedFirstPageShowsTryAgainAtOnceAndItTakesFocusWhileTheListsAreStillLoading() {
        grid = DiscoverGridUiState.Error(controls(genre, settled = false), SeerrError.Unreachable)
        setGrid()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.onNode(hasText(string(UiR.string.action_try_again))).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun theFirstCardTakesFocusWhenTheSkeletonGivesWay() {
        grid = gridReady(controls = controls(genre, settled = false))
        setGrid()
        grid = gridReady(controls = controls(genre, settled = true))
        composeTestRule.waitForIdle()

        // Focus is where it is on a grid that was never held back: the pane, and Right then OK open the first card.
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals(listOf(GRID_FIRST), opened)
    }
}
