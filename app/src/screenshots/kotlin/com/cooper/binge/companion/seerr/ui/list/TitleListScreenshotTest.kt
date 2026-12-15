package com.cooper.binge.companion.seerr.ui.list

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.discover.list.TitleListKind
import com.cooper.binge.companion.seerr.preview.SeerrExpandedFontScalePreviews
import com.cooper.binge.companion.seerr.preview.SeerrExpandedSpanishPreviews
import com.cooper.binge.companion.seerr.preview.SeerrFontScale13Previews
import com.cooper.binge.companion.seerr.preview.SeerrFontScalePreviews
import com.cooper.binge.companion.seerr.preview.SeerrListPanePreview
import com.cooper.binge.companion.seerr.preview.SeerrScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrScreenStatePreview
import com.cooper.binge.companion.seerr.preview.SeerrSpanishPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTabletPanesPreview
import kotlinx.coroutines.flow.emptyFlow

/**
 * Trending's and the watchlist's own list screen: one row of choices over the design system's poster grid, with a skeleton, an empty
 * plate and a failure. The layout is drawn at the phone, the foldable and the tablet; the font scales and Spanish on the phone and the wide windows.
 */
class TitleListScreenshotTest {
    /** Trending's layout: Today and This week over the grid. */
    @PreviewTest
    @SeerrScreenPreviews
    @Composable
    fun trending() = Frame(TitleListKind.Trending, trendingState())

    @PreviewTest
    @SeerrListPanePreview
    @Composable
    fun trendingFoldable() = Frame(TitleListKind.Trending, trendingState())

    @PreviewTest
    @SeerrTabletPanesPreview
    @Composable
    fun trendingTablet() = Frame(TitleListKind.Trending, trendingState())

    @PreviewTest
    @SeerrFontScale13Previews
    @Composable
    fun trendingFont13() = Frame(TitleListKind.Trending, trendingState())

    /** At 2x the long title wraps and the cards grow, and the chips stay one scrolling line. */
    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun trendingFont20() = Frame(TitleListKind.Trending, trendingState())

    @PreviewTest
    @SeerrExpandedFontScalePreviews
    @Composable
    fun trendingExpandedLargeText() = Frame(TitleListKind.Trending, trendingState())

    @PreviewTest
    @SeerrSpanishPreviews
    @Composable
    fun trendingSpanish() = Frame(TitleListKind.Trending, trendingState())

    @PreviewTest
    @SeerrExpandedSpanishPreviews
    @Composable
    fun trendingExpandedSpanish() = Frame(TitleListKind.Trending, trendingState())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun trendingThisWeek() = Frame(TitleListKind.Trending, trendingWeekState())

    /** A server that does not take the choices: no chips, every kind asked for and the row's own kept. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun trendingOlderServer() = Frame(TitleListKind.Trending, trendingOlderServerState())

    /** The watchlist's layout: All, Movies and TV over the grid. */
    @PreviewTest
    @SeerrScreenPreviews
    @Composable
    fun watchlist() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrListPanePreview
    @Composable
    fun watchlistFoldable() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrTabletPanesPreview
    @Composable
    fun watchlistTablet() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrFontScale13Previews
    @Composable
    fun watchlistFont13() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun watchlistFont20() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrExpandedFontScalePreviews
    @Composable
    fun watchlistExpandedLargeText() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrSpanishPreviews
    @Composable
    fun watchlistSpanish() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrExpandedSpanishPreviews
    @Composable
    fun watchlistExpandedSpanish() = Frame(TitleListKind.Watchlist, watchlistState())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun watchlistShows() = Frame(TitleListKind.Watchlist, watchlistShowsState())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun loading() = Frame(TitleListKind.Trending, loadingState())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun watchlistLoading() = Frame(TitleListKind.Watchlist, watchlistLoadingState())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun appendFailed() = Frame(TitleListKind.Trending, appendFailedState())

    /** An empty watchlist says what fills it, and the choices stay so another can be picked. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun emptyWatchlist() = Frame(TitleListKind.Watchlist, emptyWatchlistState())

    @PreviewTest
    @SeerrSpanishPreviews
    @Composable
    fun emptyWatchlistSpanish() = Frame(TitleListKind.Watchlist, emptyWatchlistState())

    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun emptyWatchlistLargeText() = Frame(TitleListKind.Watchlist, emptyWatchlistState())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun emptyTrending() = Frame(TitleListKind.Trending, emptyTrendingState())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun error() = Frame(TitleListKind.Trending, failedState())

    @PreviewTest
    @SeerrSpanishPreviews
    @Composable
    fun errorSpanish() = Frame(TitleListKind.Trending, failedState())
}

@Composable
private fun Frame(
    list: TitleListKind,
    state: TitleListUiState,
) {
    TitleListScreen(list = list, title = null, state = state, events = emptyFlow(), actions = noListActions)
}
