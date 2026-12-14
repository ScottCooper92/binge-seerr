package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isFocusable
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.ui.tv.watchlist.TvWatchlistGrid
import com.cooper.binge.companion.seerr.ui.tv.watchlist.key
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A real paged list shrinking under a grid on screen (#3194): a title taken off leaves the list one shorter, and the grid's key map asks for
 * the keys of the list it had. The count, the keys and the reads of [toRows] must agree with the live list, or the app dies with an
 * IndexOutOfBoundsException from the paging items, as it did on a television.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvPagingRowsShrinkTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardComposeRule()

    private val titles = MutableStateFlow((1..7).map { WatchlistEntry(TitleKind.Movie, it, "Title $it", addedAtMillis = 1L) })
    private var shown = 0

    @Test
    fun aTitleFilteredOutWhileTheGridIsOnScreenDoesNotCrashIt() {
        composeTestRule.setContent {
            BingeTvTheme {
                val items = remember { titles.map { PagingData.from(it) } }.collectAsLazyPagingItems()
                SideEffect { shown = items.itemCount }
                TvWatchlistGrid(
                    count = null,
                    rows = items.toRows(null) { it.key() },
                    facts = { null },
                    onNeedFacts = {},
                    detailOpen = false,
                    onOpen = {},
                    onRetryLoad = {},
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(7, shown)

        titles.value = titles.value.filterNot { it.tmdbId == 3 }
        composeTestRule.waitForIdle()

        assertEquals(6, shown)
        composeTestRule.onNode(hasContentDescription("Title 7") and isFocusable()).assertExists()
    }
}
