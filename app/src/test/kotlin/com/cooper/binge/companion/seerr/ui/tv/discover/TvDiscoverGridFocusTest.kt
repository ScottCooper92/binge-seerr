package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.seerr.SeerrError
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

/**
 * The grid page on its own under a real D-pad: it takes focus when it opens, OK on a title hands it up, a pick in the pane reaches the
 * view model as one change, and a failed grid offers a focusable retry. Back and the return of focus to the tile are the overlay host's,
 * which `TvOverlayHostFocusTest` runs through the real shell.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvDiscoverGridFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<Int>()
    private val applied = mutableListOf<Pair<DiscoverSort, DiscoverFilters>>()
    private var retries = 0
    private var grid: DiscoverGridUiState by mutableStateOf(gridReady())

    private fun setGrid() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvDiscoverGridPage(
                    kind = TitleKind.Movie,
                    state = grid,
                    defaultSort = DiscoverSort.PopularityDesc,
                    actions =
                        TvDiscoverGridActions(
                            onApply = { sort, filters -> applied += sort to filters },
                            onClearAll = {},
                            onRetry = { retries++ },
                            onLoadMore = {},
                            onOpenTitle = { opened += it.tmdbId },
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun theGridTakesFocusWhenItOpensAndOkOnATitleHandsItUp() {
        setGrid()

        press(Key.DirectionRight)
        press(Key.DirectionCenter)

        assertEquals(listOf(GRID_FIRST), opened)
    }

    @Test
    fun aPickInThePaneReachesTheViewModelAsOneChange() {
        setGrid()

        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)

        assertEquals("one pick is one change", 1, applied.size)
        assertEquals(DiscoverSort.PopularityDesc, applied.single().first)
        assertEquals("the pick adds a genre to the one the grid opened with", setOf(18, 28), applied.single().second.genres)
    }

    @Test
    fun aFailedGridOffersARetryThatIsFocusable() {
        grid = DiscoverGridUiState.Error(gridControls(), SeerrError.Unreachable)
        setGrid()

        press(Key.DirectionRight)
        composeTestRule.onNode(hasText(string(UiR.string.action_try_again))).assertIsFocused()
        press(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    private fun press(key: Key) {
        composeTestRule.onRoot().performKeyInput { pressKey(key) }
        composeTestRule.waitForIdle()
    }
}
