package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.ui.tv.watchlist.watchlistStatus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The line a watchlist card and its sheet carry for when the title was added (#3194). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvWatchlistStatusTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    /** A TV clock behind the server's makes a title added just now lie in the future: it reads as just now, never "in 41 minutes". */
    @Test
    fun aTimeAheadOfTheClockReadsAsJustNow() {
        val now = 1_700_000_000_000L
        val entry = WatchlistEntry(TitleKind.Movie, 1, "Heat", addedAtMillis = now + 41 * 60 * 1000L)
        composeTestRule.setContent { Text(watchlistStatus(entry, null, now), modifier = androidx.compose.ui.Modifier) }

        composeTestRule.onNodeWithText("Added now").assertExists()
    }
}
