package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.ui.tv.watchlist.TvWatchlistEvent
import com.cooper.binge.companion.seerr.ui.tv.watchlist.TvWatchlistScreen
import com.cooper.binge.companion.seerr.ui.tv.watchlist.TvWatchlistScreenActions
import com.cooper.binge.companion.seerr.ui.tv.watchlist.TvWatchlistUiState
import com.cooper.binge.companion.seerr.ui.tv.watchlist.key
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The watchlist screen under a real D-pad (#3194): a card opens its sheet and the sheet's close returns to that card; Remove takes the card
 * away and focus goes to the next one, the one before it at the end, or the empty state; a title the media server lists has no Remove.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvWatchlistFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var entries by mutableStateOf(listOf(own(1, ALIEN), own(2, BLADE), own(3, CASINO)))
    private var state by mutableStateOf(TvWatchlistUiState())
    private val events = Channel<TvWatchlistEvent>(Channel.BUFFERED)
    private val removals = mutableListOf<Int>()
    private var backs = 0

    @Test
    fun aClosedSheetReturnsToTheCardThatOpenedIt() {
        setScreen()
        card(BLADE).requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_view)).assertExists()
        pressBack()

        card(BLADE).assertIsFocused()
    }

    @Test
    fun removingACardMovesFocusToTheNextOne() {
        setScreen()
        openRemoveOn(BLADE)

        pressRemove()

        assertEquals(listOf(2), removals)
        card(CASINO).assertIsFocused()
        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_remove)).assertDoesNotExist()
    }

    @Test
    fun removingTheLastCardMovesFocusToThePreviousOne() {
        setScreen()
        openRemoveOn(CASINO)

        pressRemove()

        card(BLADE).assertIsFocused()
    }

    @Test
    fun removingTheOnlyCardShowsTheEmptyState() {
        entries = listOf(own(1, ALIEN))
        setScreen()
        openRemoveOn(ALIEN)

        pressRemove()

        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_empty)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_remove)).assertDoesNotExist()
        backButton().assertIsFocused()
    }

    /** An empty watchlist has a button to take focus, so the page is not left with nothing focused, and it closes the screen. */
    @Test
    fun anEmptyWatchlistHasAFocusedBackButtonThatClosesIt() {
        entries = emptyList()
        setScreen()

        backButton().assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, backs)
    }

    private fun backButton() = composeTestRule.onNode(hasText(string(R.string.tv_watchlist_empty_back)) and isFocusable())

    /** Seerr cannot take a title off the media server's own list, so its sheet offers no row that would fail. */
    @Test
    fun aMediaServerTitleHasNoRemoveRow() {
        entries = listOf(WatchlistEntry(TitleKind.Movie, 9, ALIEN, addedAtMillis = null))
        setScreen()
        card(ALIEN).requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_view)).assertExists()
        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_remove)).assertDoesNotExist()
    }

    /** A refused removal says so in the sheet, with a Try again, and the card stays. */
    @Test
    fun aRefusedRemovalSaysSoInTheSheet() {
        setScreen()
        openRemoveOn(BLADE)
        state = state.copy(removalFailed = entries[1].key())
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_remove_failed)).assertExists()
        composeTestRule.onNode(hasText(string(com.binge.designsystem.R.string.save_status_retry)) and isFocusable()).assertExists()
        card(BLADE).assertExists()
    }

    private fun setScreen() {
        composeTestRule.setContent {
            BingeTvTheme {
                val shown = entries
                TvOverlaySurface(onClose = {}) {
                    TvWatchlistScreen(
                        state = state,
                        rows = TvPagedRows(count = shown.size, at = { shown.getOrNull(it) }, itemKey = { shown[it].key() }),
                        events = events.receiveAsFlow(),
                        onRetryLoad = {},
                        actions =
                            TvWatchlistScreenActions(
                                onNeedFacts = {},
                                onRemove = { entry ->
                                    removals += entry.tmdbId
                                    entries = entries.filterNot { it.tmdbId == entry.tmdbId }
                                    events.trySend(TvWatchlistEvent.Removed(entry.key()))
                                },
                                onRequested = { _, _ -> },
                                onSheetClosed = {},
                                onOpenTitle = { _, _ -> },
                                onBack = { backs++ },
                            ),
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun openRemoveOn(title: String) {
        card(title).requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_watchlist_remove)).assertExists()
    }

    /** Remove is the last row, so Down from the first row reaches it. */
    private fun pressRemove() {
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.waitForIdle()
    }

    /** The card is the first of the nodes named for it: the sheet keeps a zero-size focus target of the same name beside it. */
    private fun card(title: String) = composeTestRule.onAllNodes(hasContentDescription(title) and isFocusable()).onFirst()

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    private fun own(
        id: Int,
        title: String,
    ) = WatchlistEntry(TitleKind.Movie, id, title, addedAtMillis = 1_000L * id)

    private companion object {
        const val ALIEN = "Alien"
        const val BLADE = "Blade Runner"
        const val CASINO = "Casino"
    }
}
