package com.cooper.binge.companion.seerr.ui.list

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.list.TitleListKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.theme.SeerrTheme
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a tap does on the list screen: Trending opens the title, a watchlist asks first, and a chip is a choice. */
@RunWith(RobolectricTestRunner::class)
class TitleListScreenTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private val opened = mutableListOf<HubCard>()
    private val removed = mutableListOf<HubCard>()
    private val chosen = mutableListOf<ListChoice>()
    private val card = HubCard(TitleKind.Movie, 1, "Big Buck Bunny", "2008", null, TitleAvailability.None, "https://server.example/movie/1")

    private fun show(
        list: TitleListKind,
        choices: ListChoices,
    ) = rule.setContent {
        SeerrTheme {
            TitleListScreen(
                list = list,
                title = null,
                state = TitleListUiState.Ready(choices, listOf(card), hasMore = false, appending = false, appendFailed = false),
                events = emptyFlow(),
                actions =
                    TitleListActions(
                        onBack = {},
                        onChoose = { chosen += it },
                        onRetry = {},
                        onLoadMore = {},
                        onOpenTitle = { opened += it },
                        onRemove = { removed += it },
                    ),
            )
        }
    }

    private fun tapTitle() = rule.onAllNodes(hasText(card.name) or hasContentDescription(card.name)).onFirst().performClick()

    @Test
    fun `a trending title opens at once`() {
        show(TitleListKind.Trending, ListChoices(listOf(ListChoice.Today, ListChoice.ThisWeek), ListChoice.Today))

        tapTitle()

        assertEquals(listOf(card), opened)
    }

    @Test
    fun `a watchlist title offers to view it or take it off, and does neither until asked`() {
        show(TitleListKind.Watchlist, ListChoices(listOf(ListChoice.All, ListChoice.Movies, ListChoice.Shows), ListChoice.All))

        tapTitle()
        assertTrue(opened.isEmpty() && removed.isEmpty())
        rule.onNodeWithText("View title").assertIsDisplayed()
        rule.onNodeWithText("Remove from watchlist").performClick()

        assertEquals(listOf(card), removed)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `viewing a watchlist title from its sheet opens it`() {
        show(TitleListKind.Watchlist, ListChoices(listOf(ListChoice.All, ListChoice.Movies, ListChoice.Shows), ListChoice.All))

        tapTitle()
        rule.onNodeWithText("View title").performClick()

        assertEquals(listOf(card), opened)
    }

    @Test
    fun `a chip is a choice, and a server with none shows no row`() {
        show(TitleListKind.Trending, ListChoices(listOf(ListChoice.Today, ListChoice.ThisWeek), ListChoice.Today))

        rule.onNodeWithText("This week").performClick()

        assertEquals(listOf(ListChoice.ThisWeek), chosen)
    }

    @Test
    fun `without choices there are no chips`() {
        show(TitleListKind.Trending, ListChoices())

        rule.onNodeWithText("This week").assertDoesNotExist()
    }
}
