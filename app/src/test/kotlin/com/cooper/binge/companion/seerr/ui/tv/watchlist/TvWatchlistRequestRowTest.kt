package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.cooper.binge.companion.seerr.R as AppR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** The watchlist sheet's request row says what the title page's button says: Request in 4K where only 4K is open. */
@RunWith(RobolectricTestRunner::class)
class TvWatchlistRequestRowTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private val entry = WatchlistEntry(TitleKind.Movie, 7, "Heat", addedAtMillis = null)

    private val facts =
        WatchlistTitleFacts(
            name = "Heat",
            year = "1995",
            runtimeMinutes = 8,
            seasons = null,
            voteAverage = null,
            posterUrl = null,
            backdropUrl = null,
            overview = null,
            standard = VersionState(TitleAvailability.None, mayRequest = true),
            fourK = null,
            canRequest = true,
            seasonChoices = null,
            partialRequests = true,
        )

    private fun show(
        standardOpen: Boolean,
        fourKOpen: Boolean,
    ) {
        val target = RequestSheetTarget(TitleKind.Movie, 7, "Heat", standardOpen = standardOpen, fourKOpen = fourKOpen)
        rule.setContent {
            BingeTvTheme {
                TvWatchlistSheet(
                    entry = entry,
                    facts = facts,
                    removal = TvWatchlistRemoval.Idle,
                    requestTarget = target,
                    actions = TvWatchlistSheetActions(onDismiss = {}, onView = {}, onRemove = {}, onRequested = {}),
                    now = 0L,
                )
            }
        }
        rule.waitForIdle()
    }

    private val plain get() = string(AppR.string.tv_watchlist_request)
    private val fourK get() = string(DiscoverR.string.title_page_request_4k)

    @Test
    fun standardOnlySaysRequest() {
        show(standardOpen = true, fourKOpen = false)

        rule.onAllNodes(hasText(plain)).assertCountEquals(1)
        rule.onAllNodes(hasText(fourK)).assertCountEquals(0)
    }

    @Test
    fun fourKOnlySaysRequestIn4K() {
        show(standardOpen = false, fourKOpen = true)

        rule.onAllNodes(hasText(fourK)).assertCountEquals(1)
        rule.onAllNodes(hasText(plain)).assertCountEquals(0)
    }

    @Test
    fun bothSayRequest() {
        show(standardOpen = true, fourKOpen = true)

        rule.onAllNodes(hasText(plain)).assertCountEquals(1)
        rule.onAllNodes(hasText(fourK)).assertCountEquals(0)
    }

    @Test
    fun theRequestSheetTargetCarriesTheFilmsYearAndRuntime() {
        assertEquals("1995", entry.requestTarget(facts)?.meta)
        assertEquals("1995 · 8m", entry.requestTarget(facts, meta = "1995 · 8m")?.meta)
    }
}
