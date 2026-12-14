package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.VersionState
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.ui.FIXED_NOW_MILLIS
import com.cooper.binge.companion.seerr.ui.tv.TvLoadPhase
import com.cooper.binge.companion.seerr.ui.tv.TvPagedRows
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows

private const val DAY_MILLIS = 24L * 60 * 60 * 1000

private fun entry(
    id: Int,
    title: String,
    kind: TitleKind = TitleKind.Movie,
    days: Long? = id.toLong(),
) = WatchlistEntry(kind, id, title, addedAtMillis = days?.let { FIXED_NOW_MILLIS - it * DAY_MILLIS })

private val Entries =
    listOf(
        entry(1, "Dune: Part Two"),
        entry(2, "Severance", TitleKind.Series),
        entry(3, "Heat"),
        entry(4, "Slow Horses", TitleKind.Series, days = null),
        entry(5, "Arrival"),
        entry(6, "Andor", TitleKind.Series),
    )

private fun facts(
    entry: WatchlistEntry,
    availability: TitleAvailability = TitleAvailability.None,
    requestable: Boolean = true,
) = WatchlistTitleFacts(
    name = entry.title.orEmpty(),
    year = "2024",
    runtimeMinutes = 166.takeIf { entry.kind == TitleKind.Movie },
    seasons = 2.takeIf { entry.kind == TitleKind.Series },
    voteAverage = 8.1f,
    posterUrl = null,
    backdropUrl = null,
    overview = "A short synopsis of the title, as its page gives it.",
    standard = VersionState(availability, mayRequest = requestable && availability == TitleAvailability.None),
    fourK = null,
    canRequest = requestable,
    seasonChoices = null,
    partialRequests = true,
)

private fun rows(list: List<WatchlistEntry>) = TvPagedRows(count = list.size, at = { list.getOrNull(it) })

/** The watchlist screen (#3194): the grid of cards loaded, loading, empty and failed, and the sheet of a title in each state it can be in. */
class TvWatchlistScreenshotTest {
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun GridLoaded() = Grid(rows(Entries))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun GridLoadedLargeText() = Grid(rows(Entries))

    /** Facts not yet read: the cards and the band keep their size, with what the list itself gave. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun GridFactsLoading() = Grid(rows(Entries), withFacts = false)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun GridLoading() = Grid(TvPagedRows(count = 0, at = { null }, refresh = TvLoadPhase.Loading))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun GridEmpty() = Grid(rows(emptyList()))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun GridEmptyLargeText() = Grid(rows(emptyList()))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun GridFailed() = Grid(TvPagedRows(count = 0, at = { null }, refresh = TvLoadPhase.Failed))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun GridFailedLargeText() = Grid(TvPagedRows(count = 0, at = { null }, refresh = TvLoadPhase.Failed))

    /** A title the account keeps itself: View, Request, then Remove from watchlist last, in the destructive style. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SheetOwnItem() = Sheet(Entries[0], facts(Entries[0]))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SheetOwnItemLargeText() = Sheet(Entries[0], facts(Entries[0]))

    /** A title from the media server's own list: Seerr cannot take it off, so there is no Remove row. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SheetPlexItem() = Sheet(Entries[3], facts(Entries[3]))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SheetPlexItemLargeText() = Sheet(Entries[3], facts(Entries[3]))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SheetRemovalFailed() = Sheet(Entries[0], facts(Entries[0]), removal = TvWatchlistRemoval.Failed)

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SheetRemovalFailedLargeText() = Sheet(Entries[0], facts(Entries[0]), removal = TvWatchlistRemoval.Failed)

    /** Already held, or an account that may not request: no Request row. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SheetNotRequestable() = Sheet(Entries[2], facts(Entries[2], TitleAvailability.Available, requestable = false))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SheetNotRequestableLargeText() = Sheet(Entries[2], facts(Entries[2], TitleAvailability.Available, requestable = false))
}

@Composable
private fun Grid(
    rows: TvPagedRows<WatchlistEntry>,
    withFacts: Boolean = true,
) = TvWatchlistGrid(
    count = rows.count.takeIf { it > 0 },
    rows = rows,
    facts = { if (withFacts) facts(it) else null },
    onNeedFacts = {},
    detailOpen = false,
    onOpen = {},
    onRetryLoad = {},
    onBack = {},
    now = FIXED_NOW_MILLIS,
)

@Composable
private fun Sheet(
    entry: WatchlistEntry,
    facts: WatchlistTitleFacts,
    removal: TvWatchlistRemoval = TvWatchlistRemoval.Idle,
) {
    Box(Modifier.fillMaxSize()) {
        TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) {
            TvWatchlistPage(
                rows = TvSheetRows.None,
                entry = entry,
                facts = facts,
                removal = removal,
                canRequest = facts.requestable,
                onRequest = {},
                actions = TvWatchlistSheetActions(onDismiss = {}, onView = {}, onRemove = {}, onRequested = {}),
                now = FIXED_NOW_MILLIS,
            )
        }
    }
}
