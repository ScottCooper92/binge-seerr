package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

private const val PANE_ROWS_TO_STEP = 20
private val TODAY: LocalDate = LocalDate.of(2026, 6, 1)

/**
 * The filter pane scrolled to its end (#2935): the design system fades the category list under the pane's header once it can scroll back,
 * so no row is cut flat against it. Here the pane is stepped to its last category under a D-pad, and the row focus ends on must be drawn
 * whole, below the header's text and inside the screen, at the default font and at 1.5x and 2x. Bounds are read against the node's size,
 * never from `hasVisualOverflow`. This checks the bottom row and that focus reached the pane's end; the fade under the header at the top
 * is proved by the `PaneScrolled` frames, not here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvDiscoverGridPaneScrollTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val focused = SemanticsMatcher.expectValue(SemanticsProperties.Focused, true)

    private fun assertLastRowClearOfTheHeader(fontScale: Float) {
        composeTestRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BingeTvTheme {
                    TvDiscoverGridPage(
                        kind = TitleKind.Movie,
                        state = gridReady(controls = gridControls(DiscoverFilters(), vocabulary = fullGridVocabulary())),
                        defaultSort = DiscoverSort.PopularityDesc,
                        actions = TvDiscoverGridActions({ _, _ -> }, {}, {}, {}, {}, {}),
                        today = TODAY,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        repeat(PANE_ROWS_TO_STEP) { composeTestRule.pressOnRoot(Key.DirectionDown) }

        val root = composeTestRule.onRoot().fetchSemanticsNode()
        val header = composeTestRule.onNode(hasText(string(R.string.tv_grid_no_filters))).fetchSemanticsNode()
        val focusedNodes = composeTestRule.onAllNodes(focused).fetchSemanticsNodes()
        val row = focusedNodes.last()
        val drawn = row.boundsInRoot
        assertTrue("the focused row is cut at font scale $fontScale", drawn.height >= row.size.height - 1f)
        assertTrue("the focused row is under the header at font scale $fontScale", drawn.top >= header.boundsInRoot.bottom - 1f)
        assertTrue("the focused row runs off the screen at font scale $fontScale", drawn.bottom <= root.size.height + 1f)
        assertTrue("focus is not in the pane at font scale $fontScale", drawn.right <= root.size.width / 2f)
        assertTrue("the pane did not scroll to its end at font scale $fontScale", drawn.top > root.size.height / 2f)
    }

    @Test
    fun theLastRowOfAScrolledPaneIsWholeAndClearOfTheHeaderAtTheDefaultFont() = assertLastRowClearOfTheHeader(1f)

    @Test
    fun theLastRowOfAScrolledPaneIsWholeAndClearOfTheHeaderAtOneAndAHalfTimes() = assertLastRowClearOfTheHeader(1.5f)

    @Test
    fun theLastRowOfAScrolledPaneIsWholeAndClearOfTheHeaderAtTwiceTheSize() = assertLastRowClearOfTheHeader(2f)
}
