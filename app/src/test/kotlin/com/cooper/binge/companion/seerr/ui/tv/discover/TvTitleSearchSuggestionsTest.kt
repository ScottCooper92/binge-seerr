package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.ui.search.title.Trending
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun title(
    id: Int,
    name: String,
) = TitleResult(TitleKind.Movie, id, name, "2024", null, null, null, null, TitleAvailability.None, null)

/** The list under the Search field: it follows the query and stays up through results, and a press searches for the line. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleSearchSuggestionsTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val searched = mutableListOf<String>()
    private val trending = Trending.Ready(listOf(title(1, "Alienoid")), listOf(title(2, "Severance")))

    private fun show(state: TitleSearchUiState) {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitleSearch(
                    state = state,
                    actions = TvTitleSearchActions({}, {}, { searched += it }, {}, {}, {}),
                )
            }
        }
    }

    private fun ready(text: String) =
        TitleSearchUiState.Ready(
            text = text,
            results = listOf(title(9, "A result")),
            loaded = 1,
            type = SearchType.All,
            counts = emptyMap(),
            genreNames = emptyMap(),
            hasMore = false,
            appending = false,
            appendFailed = false,
            query = text,
            recents = listOf("alien", "dune"),
            trending = trending,
        )

    @Test
    fun theListShowsTheHistoryAndTheTrendingNamesOnTheIdlePage() {
        show(TitleSearchUiState.Idle("", listOf("alien", "dune"), trending))

        listOf("alien", "dune", "Alienoid", "Severance").forEach { composeTestRule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun theListStaysUpWhileTypingAndKeepsOnlyWhatMatches() {
        show(ready("dun"))

        composeTestRule.onNodeWithText("dune").assertIsDisplayed()
        listOf("alien", "Alienoid", "Severance").forEach {
            assertEquals(it, 0, composeTestRule.onAllNodes(hasText(it)).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun aTrendingNameMatchesTooWhileTyping() {
        show(ready("sev"))

        composeTestRule.onNodeWithText("Severance").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodes(hasText("dune")).fetchSemanticsNodes().size)
    }

    @Test
    fun aPressOnALineSearchesForIt() {
        show(ready("a"))

        composeTestRule.onNodeWithText("Alienoid").performClick()

        assertEquals(listOf("Alienoid"), searched)
    }
}
