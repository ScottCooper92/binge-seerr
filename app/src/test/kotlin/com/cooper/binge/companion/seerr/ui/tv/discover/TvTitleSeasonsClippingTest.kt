package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the title's own meta line says here: nothing the episode's row also says, so a match is only the episode's row. */
private const val TITLE_FACT = "2h 11m"

/**
 * The Seasons tab's focused episode keeps its rating and facts row at a large font (#2955): the design system's episode copy gives up
 * synopsis lines before it gives up that row. Clipping is read from the node's bounds in the root against its size, never from
 * `hasVisualOverflow`, which is true for text that is only ellipsized.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleSeasonsClippingTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    /**
     * The episode's facts as the strip joins them: the year and the season's state. The title's own meta line is given other facts in the
     * test, and the season pill, which says "episodes", is left out, so this is the one row the test is about.
     */
    private val factsRow =
        SemanticsMatcher("the episode's facts row") { node ->
            val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
            val text = texts.joinToString { it.text }
            "2024" in text && "Available" in text && "episodes" !in text
        }

    private fun assertFactsRowDrawn(fontScale: Float) {
        composeTestRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BingeTvTheme {
                    TvTitlePage(
                        view = previewTitleView(facts = listOf(TITLE_FACT), seasons = previewSeasons(withStates = true)),
                        actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}),
                        actionsFocus = remember { FocusRequester() },
                        initialExpanded = true,
                        initialTabKey = "seasons",
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val nodes = composeTestRule.onAllNodes(factsRow).fetchSemanticsNodes()
        val root = composeTestRule.onRoot().fetchSemanticsNode()
        assertEquals("exactly one facts row is in the tab at font scale $fontScale", 1, nodes.size)
        val row = nodes.single()
        val drawn = row.boundsInRoot
        val height = row.size.height
        assertTrue("the facts row is clipped at font scale $fontScale", drawn.height >= height - 1f)
        assertTrue("the facts row is off the screen at font scale $fontScale", drawn.bottom <= root.size.height + 1f)
        assertTrue("the facts row runs off the right edge at font scale $fontScale", drawn.right <= root.size.width + 1f)
    }

    @Test
    fun theFocusedEpisodesFactsRowIsDrawnWholeAtTheDefaultFont() = assertFactsRowDrawn(1f)

    @Test
    fun theFocusedEpisodesFactsRowIsDrawnWholeAtOneAndAHalfTimes() = assertFactsRowDrawn(1.5f)

    @Test
    fun theFocusedEpisodesFactsRowIsDrawnWholeAtTwiceTheSize() = assertFactsRowDrawn(2f)
}
