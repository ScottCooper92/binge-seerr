package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.component.TvSideSheet
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.ui.ScopedViewModels
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageViewModel
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageViewModel
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage

/**
 * The open title's page as the shell's top layer, or null with none open: opened from a discovery card, over the bar. Each page has its own view models, cleared when it closes, so
 * a reopened page reads the title again and nothing piles up in the activity's store. Back closes the layer from the last page, and
 * shows the one beneath from a page opened over another, which has no closer of its own to wait on.
 */
internal fun tvTitleLayer(titles: TvOpenTitles): (@Composable (TvOverlayCloser) -> Unit)? {
    val ref = titles.top ?: return null
    return { closer ->
        key(ref.key) {
            ScopedViewModels("tv-title-${ref.key}") {
                TvTitleEntry(
                    ref = ref,
                    onOpenTitle = titles::open,
                    onClose = { if (titles.hasBelow) titles.closeTop() else closer.close() },
                )
            }
        }
    }
}

/** A title's page, a film's or a show's, over the phone's view model for it: loading, failed in place with Retry, or ready. */
@Composable
internal fun TvTitleEntry(
    ref: TvTitleRef,
    onOpenTitle: (TvTitleRef) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    when (ref.kind) {
        TitleKind.Series -> TvSeriesEntry(ref.tmdbId, onOpenTitle)
        else -> TvMovieEntry(ref.tmdbId, onOpenTitle)
    }
}

@Composable
private fun TvMovieEntry(
    tmdbId: Int,
    onOpenTitle: (TvTitleRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<TitlePageViewModel, TitlePageViewModel.Factory>(key = "tv-movie-$tmdbId", creationCallback = { it.create(tmdbId) })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionsFocus = remember { FocusRequester() }
    when (val current = state) {
        TitlePageUiState.Loading -> TvTitleLoadingPage(actionsFocus)
        is TitlePageUiState.Error -> TvSeerrErrorPage(current.error, viewModel::load, hosting = TvPageHosting.Overlay)
        is TitlePageUiState.Ready -> {
            TvTitlePage(
                view = current.toTvView(),
                actions = TvTitlePageActions(onRequest = { viewModel.requestFromSheet(it.fourK) }, onOpenTitle = onOpenTitle),
                actionsFocus = actionsFocus,
            )
            if (current.requestSheetOpen) {
                val movie = current.movie
                TvRequestOverlay(
                    target =
                        RequestSheetTarget(
                            kind = TitleKind.Movie,
                            tmdbId = movie.tmdbId,
                            title = movie.title,
                            standardOpen = movie.standard.mayRequest && !current.requestSheetFourK,
                            fourKOpen = movie.fourK?.mayRequest == true,
                            posterUrl = movie.posterUrl,
                            meta = movie.year,
                        ),
                    restoreTo = actionsFocus,
                    onClosed = { result -> if (result != null) viewModel.requested(result) else viewModel.closeRequestSheet() },
                )
            }
        }
    }
}

@Composable
private fun TvSeriesEntry(
    tmdbId: Int,
    onOpenTitle: (TvTitleRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<SeriesPageViewModel, SeriesPageViewModel.Factory>(key = "tv-series-$tmdbId", creationCallback = { it.create(tmdbId) })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionsFocus = remember { FocusRequester() }
    when (val current = state) {
        SeriesPageUiState.Loading -> TvTitleLoadingPage(actionsFocus)
        is SeriesPageUiState.Error -> TvSeerrErrorPage(current.error, viewModel::load, hosting = TvPageHosting.Overlay)
        is SeriesPageUiState.Ready -> {
            TvTitlePage(
                view = current.toTvView(),
                actions =
                    TvTitlePageActions(
                        onRequest = { viewModel.requestFromSheet(it.fourK) },
                        onOpenTitle = onOpenTitle,
                        onSelectSeason = viewModel::selectSeason,
                        onRetryEpisodes = viewModel::retryEpisodes,
                    ),
                actionsFocus = actionsFocus,
            )
            if (current.requestSheetOpen) {
                val series = current.series
                TvRequestOverlay(
                    target =
                        RequestSheetTarget(
                            kind = TitleKind.Series,
                            tmdbId = series.tmdbId,
                            title = series.name,
                            standardOpen = series.standard.mayRequest && !current.requestSheetFourK,
                            fourKOpen = series.fourK?.mayRequest == true,
                            seasonChoices = series.seasonChoices,
                            partialRequests = series.partialRequests,
                            posterUrl = series.posterUrl,
                            meta = series.firstAirYear,
                        ),
                    restoreTo = actionsFocus,
                    onClosed = { result -> if (result != null) viewModel.requested(result) else viewModel.closeRequestSheet() },
                )
            }
        }
    }
}

/**
 * The request's side sheet. It closes through its closer, so focus goes back to the page's primary, and says how it closed: with the
 * server's answer where the request was sent, or null where the viewer backed out.
 */
@Composable
private fun TvRequestOverlay(
    target: RequestSheetTarget,
    restoreTo: FocusRequester,
    onClosed: (RequestResult?) -> Unit,
) {
    var answer by remember { mutableStateOf<RequestResult?>(null) }
    val closer = rememberTvOverlayCloser(restoreTo = restoreTo, onClose = { onClosed(answer) })
    TvSideSheet(onDismissRequest = closer::close, closer = closer) { entryFocus ->
        TvTitleRequestSheet(
            target = target,
            entryFocus = entryFocus,
            onResult = {
                answer = it
                closer.close()
            },
        )
    }
}
