package com.cooper.binge.companion.seerr.ui.discover.title.season

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.component.BingeStatusButton
import com.binge.designsystem.component.BingeStatusButtonEmphasis
import com.binge.designsystem.component.DetailInfoEntry
import com.binge.designsystem.component.DetailStat
import com.binge.designsystem.component.EpisodeListRow
import com.binge.designsystem.component.InfoValue
import com.binge.designsystem.component.SectionHeader
import com.binge.designsystem.template.DetailInfo
import com.binge.designsystem.template.DetailState
import com.binge.designsystem.template.MediaDetail
import com.binge.designsystem.template.MediaDetailCallbacks
import com.binge.designsystem.template.MovieDetailScreen
import com.binge.designsystem.template.readingInset
import com.binge.designsystem.theme.BingeSentiment
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.feature.discover.R
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheet
import com.cooper.binge.companion.seerr.ui.discover.request.seasonLabel
import com.cooper.binge.companion.seerr.ui.discover.title.TitleSheetHeaderFacts
import com.cooper.binge.companion.seerr.ui.discover.title.TitleStatusSheet
import com.cooper.binge.companion.seerr.ui.discover.title.TitleWatch
import com.cooper.binge.companion.seerr.ui.discover.title.WatchPrimary
import com.cooper.binge.companion.seerr.ui.discover.title.companyEntry
import com.cooper.binge.companion.seerr.ui.discover.title.ratingStat
import com.cooper.binge.companion.seerr.ui.discover.title.rememberTitleWatch
import com.cooper.binge.companion.seerr.ui.discover.title.rememberWatchTap
import com.cooper.binge.companion.seerr.ui.discover.title.requestTarget
import com.cooper.binge.companion.seerr.ui.discover.title.statusStyle
import com.cooper.binge.companion.seerr.ui.discover.title.titleFailedState
import com.cooper.binge.companion.seerr.ui.discover.title.toDisplayDate
import com.cooper.binge.companion.seerr.ui.discover.title.toState
import java.util.Locale

/** What the episode page reports back: its own taps, and the hand-offs to the show's page and to another episode. */
class SeriesEpisodeActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onRequest: (fourK: Boolean) -> Unit,
    val onRequestSheetClose: () -> Unit,
    val onOpenStatus: () -> Unit,
    val onCloseStatus: () -> Unit,
    val onOpenUrl: (String) -> Unit,
    val onRequested: (RequestResult) -> Unit,
    val onOpenShow: () -> Unit,
    val onOpenEpisode: (seasonNumber: Int, episodeNumber: Int) -> Unit,
)

/**
 * One episode, on the same title template as its show's page, as Binge's episode page is: the still as the hero under the show's name
 * and the episode's number, the rating and air date, the season's request, Watch or status as the primary, the overview, the details,
 * and the episode after it. The request is the show's own sheet with this episode's season ticked, since the server takes seasons.
 */
@Composable
fun SeriesEpisodeScreen(
    state: SeriesEpisodeUiState,
    snackbar: SnackbarHostState,
    actions: SeriesEpisodeActions,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
) {
    when (state) {
        SeriesEpisodeUiState.Loading ->
            MovieDetailScreen(
                state = DetailState.Loading(stats = LOADING_STATS, hasPrimary = true),
                callbacks = MediaDetailCallbacks(onBack = actions.onBack),
                modifier = modifier,
                snackbarHostState = snackbar,
            )
        is SeriesEpisodeUiState.Error ->
            MovieDetailScreen(
                state = titleFailedState(state.error, actions.onRetry),
                callbacks = MediaDetailCallbacks(onBack = actions.onBack, onRetry = actions.onRetry),
                modifier = modifier,
                snackbarHostState = snackbar,
            )
        is SeriesEpisodeUiState.Ready -> ReadyEpisode(state, snackbar, actions, modifier, scrollState)
    }
}

@Composable
private fun ReadyEpisode(
    state: SeriesEpisodeUiState.Ready,
    snackbar: SnackbarHostState,
    actions: SeriesEpisodeActions,
    modifier: Modifier,
    scrollState: ScrollState,
) {
    val series = state.series
    val season = state.held.toState()
    val watch = rememberTitleWatch(season, series.watchUrl, series.mediaServer, TitleKind.Series, series.tmdbId)
    val watchTap = rememberWatchTap(watch, actions.onOpenUrl)
    MovieDetailScreen(
        state = DetailState.Content(episodeDetail(state, actions)),
        callbacks = MediaDetailCallbacks(onBack = actions.onBack),
        modifier = modifier,
        primary = { primaryModifier -> SeasonPrimary(state, watch, watchTap.onClick, actions, primaryModifier) },
        atEnd = adjacentSections(state, actions),
        overlays = {
            if (state.requestSheetOpen) {
                RequestSheet(
                    target = series.requestTarget(fourK = state.requestSheetFourK, preselectedSeason = state.seasonNumber),
                    onDismiss = actions.onRequestSheetClose,
                    onResult = actions.onRequested,
                )
            }
            if (state.statusSheetOpen) {
                TitleStatusSheet(
                    state = season,
                    canRequest = series.canRequest,
                    onDismiss = actions.onCloseStatus,
                    fourKOpen = state.fourKOpen,
                    onRequestFourK = { actions.onRequest(true) },
                    header = TitleSheetHeaderFacts(series.name, series.posterUrl),
                )
            }
            watchTap.sheet()
        },
        snackbarHostState = snackbar,
        scrollState = scrollState,
    )
}

/** A rating and an air date, as the loaded page has for an aired episode. */
private const val LOADING_STATS = 2

/** The episode as the template's plain values: the show's name and the episode's number over its name, as Binge's hero has them. */
@Composable
private fun episodeDetail(
    state: SeriesEpisodeUiState.Ready,
    actions: SeriesEpisodeActions,
): MediaDetail {
    val locale = LocalConfiguration.current.locales[0]
    val episode = state.episode
    val series = state.series
    val entries =
        listOf(
            DetailInfoEntry(Icons.Filled.Tv, stringResource(R.string.episode_fact_show), InfoValue.Link(series.name, actions.onOpenShow)),
            DetailInfoEntry(Icons.Filled.VideoLibrary, stringResource(R.string.episode_fact_season), seasonName(state)),
            DetailInfoEntry(
                Icons.Filled.CalendarMonth,
                stringResource(R.string.episode_fact_air_date),
                episode.airDate.toDisplayDate(locale),
            ),
            companyEntry(Icons.Filled.LiveTv, stringResource(R.string.series_fact_networks), series.networks, onOpenCompany = null),
        )
    return MediaDetail(
        title = episode.name,
        backdropUrl = episode.stillUrl ?: series.backdropUrl,
        posterUrl = series.posterUrl,
        genres = listOf(series.name, stringResource(R.string.episode_page_number, state.seasonNumber, episode.number)),
        stats = episodeStats(state, locale),
        overview = episode.overview,
        overviewHeading = stringResource(R.string.title_page_overview),
        info = DetailInfo(stringResource(R.string.title_page_details), entries),
    )
}

/** The rating with its votes, and the year it aired over the full date, as Binge's episode page shows them. */
@Composable
private fun episodeStats(
    state: SeriesEpisodeUiState.Ready,
    locale: Locale,
): List<DetailStat> {
    val episode = state.episode
    val aired =
        episode.airDate?.let { date ->
            val full = date.toDisplayDate(locale)
            val year = date.take(YEAR_LENGTH).takeIf { full != null }
            DetailStat(Icons.Filled.CalendarMonth, year ?: date, full ?: stringResource(R.string.episode_page_aired))
        }
    return listOfNotNull(ratingStat(episode.rating?.toDouble(), episode.voteCount, locale), aired)
}

private const val YEAR_LENGTH = 4

/**
 * The season's request, Watch or where it stands, decided from this season and not the show. Open, it is Request for this season,
 * filled, and opens the show's sheet with it ticked. In the library with somewhere to open, it is Watch. Held otherwise, it is the
 * season's status, tonal with its dot, and opens the status sheet over this page. With nothing held and nothing this viewer may ask
 * for here (the server takes whole shows, or the account cannot request), it opens the show's page, where the show's own actions are.
 */
@Composable
private fun SeasonPrimary(
    state: SeriesEpisodeUiState.Ready,
    watch: TitleWatch?,
    onWatch: () -> Unit,
    actions: SeriesEpisodeActions,
    modifier: Modifier,
) {
    val held = state.held.statusStyle()
    when {
        state.requestsFirst ->
            BingeStatusButton(
                // Only 4K still has this season open: the sheet opens on that version rather than the standard one, and the label says so.
                label = stringResource(seasonRequestLabel(state.onlyFourKOpen()), seasonName(state)),
                onClick = { actions.onRequest(state.onlyFourKOpen()) },
                sentiment = BingeSentiment.Neutral,
                modifier = modifier.fillMaxWidth(),
                icon = Icons.Filled.Add,
                emphasis = BingeStatusButtonEmphasis.Filled,
            )
        watch != null -> WatchPrimary(watch, onWatch, modifier)
        held != null ->
            BingeStatusButton(
                label = stringResource(held.label),
                onClick = actions.onOpenStatus,
                sentiment = held.sentiment,
                modifier = modifier.fillMaxWidth(),
            )
        else ->
            BingeStatusButton(
                label = stringResource(R.string.episode_page_view_show),
                onClick = actions.onOpenShow,
                sentiment = BingeSentiment.Neutral,
                modifier = modifier.fillMaxWidth(),
                icon = Icons.Filled.Tv,
            )
    }
}

internal fun seasonRequestLabel(fourKOnly: Boolean) = if (fourKOnly) R.string.episode_request_season_4k else R.string.episode_request_season

internal fun SeriesEpisodeUiState.Ready.onlyFourKOpen() = fourKOpen && !standardOpen

/** The previous and the next episode under the page, null where there is neither. */
private fun adjacentSections(
    state: SeriesEpisodeUiState.Ready,
    actions: SeriesEpisodeActions,
): (@Composable () -> Unit)? {
    if (state.previous == null && state.upNext == null) return null
    return {
        Column {
            state.previous?.let { AdjacentSection(R.string.episode_page_previous, it, actions.onOpenEpisode) }
            state.upNext?.let { AdjacentSection(R.string.episode_page_up_next, it, actions.onOpenEpisode) }
        }
    }
}

/** An episode beside this one, a row that opens its page, as Binge's Up next is. */
@Composable
private fun AdjacentSection(
    @StringRes title: Int,
    next: AdjacentEpisode,
    onOpenEpisode: (seasonNumber: Int, episodeNumber: Int) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column {
        SectionHeader(title = stringResource(title), horizontalPadding = readingInset())
        EpisodeListRow(
            episodeNumber = next.episode.number,
            name = next.episode.name,
            stillUrl = next.episode.stillUrl,
            onClick = { onOpenEpisode(next.seasonNumber, next.episode.number) },
            rating = next.episode.rating ?: 0f,
            airDate = next.episode.airDate.toDisplayDate(locale),
            modifier = Modifier.padding(horizontal = readingInset()),
        )
    }
}

/** This episode's season, named as the sheet and the season list name it. */
@Composable
private fun seasonName(state: SeriesEpisodeUiState.Ready): String =
    seasonLabel(
        state.seasonNumber,
        state.series.seasons
            .firstOrNull { it.number == state.seasonNumber }
            ?.name
            .orEmpty(),
    )
