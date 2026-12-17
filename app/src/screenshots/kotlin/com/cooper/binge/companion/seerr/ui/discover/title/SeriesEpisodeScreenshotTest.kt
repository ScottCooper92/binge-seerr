package com.cooper.binge.companion.seerr.ui.discover.title

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.request.SeasonChoice
import com.cooper.binge.companion.seerr.preview.SeerrFontScalePreviews
import com.cooper.binge.companion.seerr.preview.SeerrScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrScreenStatePreview
import com.cooper.binge.companion.seerr.preview.SeerrSpanishPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.discover.title.season.AdjacentEpisode
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeActions
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeScreen
import com.cooper.binge.companion.seerr.ui.discover.title.season.SeriesEpisodeUiState

private const val EPISODE_VOTES = 412
private const val PAGE_END_PX = 100_000

private val NO_EPISODE_ACTIONS =
    SeriesEpisodeActions(
        onBack = {},
        onRetry = {},
        onRequest = {},
        onRequestSheetClose = {},
        onOpenStatus = {},
        onCloseStatus = {},
        onOpenUrl = {},
        onRequested = {},
        onOpenShow = {},
        onOpenEpisode = { _, _ -> },
    )

@Composable
private fun Frame(
    state: SeriesEpisodeUiState,
    scrollState: ScrollState = rememberScrollState(),
) = SeriesEpisodeScreen(state, remember { SnackbarHostState() }, NO_EPISODE_ACTIONS, scrollState = scrollState)

/** The first episode of a season in [availability], with the second as up next. */
private fun episodePage(
    availability: TitleAvailability = TitleAvailability.None,
    longNames: Boolean = false,
): SeriesEpisodeUiState.Ready {
    val list = episodes(longNames = longNames)
    val seasons = listOf(season(1, availability, name = if (longNames) "The Season of the Very Long Name" else "Season 1"))
    val series = if (longNames) longSeries().copy(seasons = seasons) else fullSeries(seasons = seasons)
    val first = seasons.first()
    return SeriesEpisodeUiState.Ready(
        series = series,
        episode = list.first().copy(voteCount = EPISODE_VOTES),
        seasonNumber = 1,
        standard = SeasonChoice(first.number, first.name, first.episodeCount, availability),
        fourK = null,
        upNext = AdjacentEpisode(1, list[1]),
    )
}

/** The same page in the middle of a season: the episode before it as previous, and the one after as up next. */
private fun middleEpisodePage(): SeriesEpisodeUiState.Ready {
    val page = episodePage()
    val list = episodes()
    return page.copy(
        episode = list[1].copy(voteCount = EPISODE_VOTES),
        previous = AdjacentEpisode(1, list[0]),
        upNext = AdjacentEpisode(1, list[2]),
    )
}

/** One episode on the show's title template: still hero, stats, the season's primary, overview, details and up next. */
class SeriesEpisodeScreenshotTest {
    /** A season still open: the primary requests it. */
    @PreviewTest
    @SeerrScreenPreviews
    @Composable
    fun ready() = Frame(episodePage())

    /** The end of the page: the details, with the show as a link, and up next. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun pageEnd() = Frame(episodePage(), rememberScrollState(initial = PAGE_END_PX))

    /** The end of the page in the middle of a season: the episode before it as previous, and the one after as up next. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun pageEndMiddle() = Frame(middleEpisodePage(), rememberScrollState(initial = PAGE_END_PX))

    /** A season already in the library: the primary is its status, which opens the show. */
    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun seasonAvailable() = Frame(episodePage(TitleAvailability.Available))

    /** Long names at the large font scales. */
    @PreviewTest
    @SeerrFontScalePreviews
    @Composable
    fun largeFonts() = Frame(episodePage(longNames = true))

    @PreviewTest
    @SeerrSpanishPreviews
    @Composable
    fun spanish() = Frame(episodePage())

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun loading() = Frame(SeriesEpisodeUiState.Loading)

    @PreviewTest
    @SeerrScreenStatePreview
    @Composable
    fun error() = Frame(SeriesEpisodeUiState.Error(SeerrError.Unreachable))
}
