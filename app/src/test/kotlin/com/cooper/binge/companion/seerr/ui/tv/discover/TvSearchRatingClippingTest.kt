package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.Density
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val RATING_TEXT = "7.8"
private const val RATED_NAME = "Rated"

/**
 * The rating badge on a search result's poster is drawn whole, inside its cell, at the larger font scales. Clipping is read from the
 * node's bounds in the root against its size, never from `hasVisualOverflow`, which is true for text that is only ellipsized.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvSearchRatingClippingTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private fun assertBadgeDrawnWhole(fontScale: Float) {
        val rated = TitleResult(TitleKind.Movie, 1, RATED_NAME, "2024", null, null, null, 7.8, TitleAvailability.None, null)
        val unrated = TitleResult(TitleKind.Person, 2, "Person", null, null, null, null, null, TitleAvailability.None, null)
        composeTestRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                BingeTvTheme {
                    TvTitleSearch(
                        state =
                            TitleSearchUiState.Ready(
                                text = "r",
                                results = listOf(rated, unrated),
                                loaded = 2,
                                type = SearchType.All,
                                counts = emptyMap(),
                                genreNames = emptyMap(),
                                hasMore = false,
                                appending = false,
                                appendFailed = false,
                                query = "r",
                            ),
                        actions = TvTitleSearchActions({}, {}, {}, {}, {}, {}),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val badges = composeTestRule.onAllNodesWithText(RATING_TEXT, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("only the rated title draws a badge at font scale $fontScale", 1, badges.size)
        val badge = badges.single()
        val drawn = badge.boundsInRoot
        val cell = composeTestRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().first { drawn.center in it.boundsInRoot }
        assertTrue(
            "the badge is clipped at font scale $fontScale",
            drawn.height >= badge.size.height - 1f && drawn.width >= badge.size.width - 1f,
        )
        assertTrue("the badge leaves its cell at font scale $fontScale", drawn.right <= cell.boundsInRoot.right + 1f)
        assertTrue("the badge leaves its cell at font scale $fontScale", drawn.left >= cell.boundsInRoot.left - 1f)
        assertTrue("the badge leaves its cell at font scale $fontScale", drawn.bottom <= cell.boundsInRoot.bottom + 1f)
    }

    @Test
    fun theBadgeIsDrawnWholeAtOneAndAThirdTimes() = assertBadgeDrawnWhole(1.3f)

    @Test
    fun theBadgeIsDrawnWholeAtTwiceTheSize() = assertBadgeDrawnWhole(2f)
}
