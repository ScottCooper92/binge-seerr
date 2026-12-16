package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.discover.title.BlocklistStep
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageViewModel
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageUiState
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageViewModel
import com.cooper.binge.companion.seerr.ui.discover.title.TitleSheet
import com.cooper.binge.companion.seerr.ui.discover.title.requestMeta
import com.cooper.binge.companion.seerr.ui.discover.title.titleActionsModel
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage

/**
 * A title's page, a film's or a show's, over the phone's view model for it: loading, failed in place with Retry, or ready. It is an entry
 * on the overlay stack, so its view models are the entry's own and end with it, and Back is the surface's.
 */
@Composable
internal fun TvTitleEntry(
    ref: TvTitleRef,
    onOpenTitle: (TvTitleRef) -> Unit,
    onOpenPerson: (TvPersonRef) -> Unit,
    onOpenCollection: (TvCollectionRef) -> Unit,
    onOpenGrid: (DiscoverGridRoute) -> Unit,
    onOpenCrew: (TvCrewRef) -> Unit,
) {
    when (ref.kind) {
        TitleKind.Series -> TvSeriesEntry(ref.tmdbId, ref.openRequestId, onOpenTitle, onOpenPerson, onOpenGrid, onOpenCrew)
        else -> TvMovieEntry(ref.tmdbId, ref.openRequestId, onOpenTitle, onOpenPerson, onOpenCollection, onOpenGrid, onOpenCrew)
    }
}

@Composable
private fun TvMovieEntry(
    tmdbId: Int,
    openRequestId: Int?,
    onOpenTitle: (TvTitleRef) -> Unit,
    onOpenPerson: (TvPersonRef) -> Unit,
    onOpenCollection: (TvCollectionRef) -> Unit,
    onOpenGrid: (DiscoverGridRoute) -> Unit,
    onOpenCrew: (TvCrewRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<TitlePageViewModel, TitlePageViewModel.Factory>(key = "tv-movie-$tmdbId", creationCallback = { it.create(tmdbId) })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionsFocus = remember { FocusRequester() }
    val statusFocus = remember { FocusRequester() }
    var statusFromRow by rememberSaveable { mutableStateOf(false) }
    var failure by remember { mutableStateOf<TvCallFailure?>(null) }
    LaunchedEffect(viewModel) { viewModel.events.collect { failure = it.toFailure(failure) } }
    when (val current = state) {
        TitlePageUiState.Loading -> TvTitleLoadingPage(actionsFocus)
        // Held on the skeleton until the extras and the collection have answered, so no tab pops in; a part that failed just leaves its tab out.
        is TitlePageUiState.Ready if !current.settled -> TvTitleLoadingPage(actionsFocus)
        is TitlePageUiState.Error -> TvSeerrErrorPage(current.error, viewModel::load, hosting = TvPageHosting.Overlay)
        is TitlePageUiState.Ready -> {
            val notice =
                failure.toNotice(
                    onReload = {
                        failure = null
                        viewModel.reload()
                    },
                    onUnblock = {
                        failure = null
                        viewModel.blocklist(BlocklistStep.Unblock)
                    },
                    onWatchlist = {
                        failure = null
                        viewModel.toggleWatchlist()
                    },
                    onBlock = {
                        failure = null
                        viewModel.blocklist(BlocklistStep.Block)
                    },
                )
            val view = current.toTvView(tvDetailLinks(TitleKind.Movie, onOpenGrid))
            val titleWatch = rememberTvTitleWatch(view.watch)
            TvTitlePage(
                view = view,
                rows = rememberTvRowExtras("tv-movie-extras-$tmdbId"),
                actions =
                    TvTitlePageActions(
                        onRequest = { viewModel.requestFromSheet(it.fourK) },
                        onOpenTitle = onOpenTitle,
                        onOpenPerson = onOpenPerson,
                        onStatus = viewModel::onPrimary,
                        onOpenRequestStatus = {
                            statusFromRow = true
                            viewModel.openStatusSheet()
                        },
                        onOpenCollection = onOpenCollection,
                        onSeeAllCrew = { onOpenCrew(TvCrewRef(TitleKind.Movie, tmdbId)) },
                        onToggleWatchlist = {
                            failure = null
                            viewModel.toggleWatchlist()
                        },
                        onBlock = { viewModel.blocklist(BlocklistStep.Ask) },
                        onWatch = titleWatch.open,
                    ),
                actionsFocus = actionsFocus,
                notice = notice,
                statusFocus = statusFocus,
            )
            OpenRequestOnce(openRequestId) { viewModel.openStatusSheet() }
            if (titleWatch.asking) view.watch?.let { TvWatchChoiceOverlay(it, actionsFocus, titleWatch.dismiss) }
            // Focus goes back to the status action when the sheet came from it and the action is still there, else to the row's entry.
            val statusRestoreTo = if (statusFromRow && view.hasStatusButton) statusFocus else actionsFocus
            TvMovieSheets(current, viewModel, actionsFocus, statusRestoreTo, openRequestId) { statusFromRow = false }
        }
    }
}

/** The sheets a film's page opens: where it stands, its request and Block's confirm. The first two hand focus back to the primary as they close. */
@Composable
private fun TvMovieSheets(
    current: TitlePageUiState.Ready,
    viewModel: TitlePageViewModel,
    actionsFocus: FocusRequester,
    statusRestoreTo: FocusRequester,
    openRequestId: Int?,
    onStatusClosed: () -> Unit,
) {
    val movie = current.movie
    val actionsModel = titleActionsModel(movie.standard, movie.fourK, movie.requests, movie.mayReport)
    val server by hiltViewModel<TvRequestServerViewModel>().uiState.collectAsStateWithLifecycle()
    if (current.blockConfirmOpen) {
        TvBlockConfirm(
            title = movie.title,
            onBlock = { viewModel.blocklist(BlocklistStep.Block) },
            onCancel = { viewModel.blocklist(BlocklistStep.Cancel) },
        )
    }
    if (current.statusSheetOpen || current.manageSheetOpen) {
        TvStatusOverlay(
            facts =
                TvStatusFacts(
                    title = movie.title,
                    state = actionsModel.primary.state,
                    canRequest = movie.canRequest,
                    requestCount = movie.requests.size,
                    requests = rememberStatusRequests(movie.requests),
                    fourKOpen = movie.fourK?.mayRequest == true,
                    remainingOpen = false,
                    mayUnblock = movie.mayUnblock,
                    report =
                        reportTarget("movie", movie.tmdbId, reportsFourK(movie.standard, movie.fourK), server)
                            .takeIf { actionsModel.canReport },
                    meta = movie.requestMeta(),
                ),
            server = server,
            restoreTo = statusRestoreTo,
            onRow = { row -> viewModel.onStatusRow(row) },
            onChanged = viewModel::reload,
            startRequestId = openRequestId,
            onClosed = {
                onStatusClosed()
                viewModel.closeSheet(TitleSheet.Status)
                viewModel.closeSheet(TitleSheet.Manage)
            },
        )
    }
    if (current.requestSheetOpen) {
        TvRequestOverlay(
            target =
                RequestSheetTarget(
                    kind = TitleKind.Movie,
                    tmdbId = movie.tmdbId,
                    title = movie.title,
                    standardOpen = movie.standard.mayRequest && !current.requestSheetFourK,
                    fourKOpen = movie.fourK?.mayRequest == true,
                    posterUrl = movie.posterUrl,
                    meta = movie.requestMeta(),
                ),
            restoreTo = actionsFocus,
            onClosed = { result -> if (result != null) viewModel.requested(result) else viewModel.closeRequestSheet() },
        )
    }
}

@Composable
private fun TvSeriesEntry(
    tmdbId: Int,
    openRequestId: Int?,
    onOpenTitle: (TvTitleRef) -> Unit,
    onOpenPerson: (TvPersonRef) -> Unit,
    onOpenGrid: (DiscoverGridRoute) -> Unit,
    onOpenCrew: (TvCrewRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<SeriesPageViewModel, SeriesPageViewModel.Factory>(key = "tv-series-$tmdbId", creationCallback = { it.create(tmdbId) })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actionsFocus = remember { FocusRequester() }
    val episodesFocus = remember { FocusRequester() }
    val statusFocus = remember { FocusRequester() }
    var statusFromRow by rememberSaveable { mutableStateOf(false) }
    var requestFromEpisode by rememberSaveable { mutableStateOf(false) }
    var failure by remember { mutableStateOf<TvCallFailure?>(null) }
    LaunchedEffect(viewModel) { viewModel.events.collect { failure = it.toFailure(failure) } }
    when (val current = state) {
        SeriesPageUiState.Loading -> TvTitleLoadingPage(actionsFocus)
        is SeriesPageUiState.Ready if !current.settled -> TvTitleLoadingPage(actionsFocus)
        is SeriesPageUiState.Error -> TvSeerrErrorPage(current.error, viewModel::load, hosting = TvPageHosting.Overlay)
        is SeriesPageUiState.Ready -> {
            val notice =
                failure.toNotice(
                    onReload = {
                        failure = null
                        viewModel.reload()
                    },
                    onUnblock = {
                        failure = null
                        viewModel.blocklist(BlocklistStep.Unblock)
                    },
                    onWatchlist = {
                        failure = null
                        viewModel.toggleWatchlist()
                    },
                    onBlock = {
                        failure = null
                        viewModel.blocklist(BlocklistStep.Block)
                    },
                )
            val view = current.toTvView(tvDetailLinks(TitleKind.Series, onOpenGrid))
            val titleWatch = rememberTvTitleWatch(view.watch)
            TvTitlePage(
                view = view,
                rows = rememberTvRowExtras("tv-series-extras-$tmdbId"),
                actions =
                    TvTitlePageActions(
                        onRequest = {
                            requestFromEpisode = false
                            viewModel.requestFromSheet(it.fourK)
                        },
                        onRequestFromEpisode = {
                            requestFromEpisode = true
                            viewModel.requestFromSheet(it.fourK)
                        },
                        onOpenTitle = onOpenTitle,
                        onOpenPerson = onOpenPerson,
                        onSeeAllCrew = { onOpenCrew(TvCrewRef(TitleKind.Series, tmdbId)) },
                        onSelectSeason = viewModel::selectSeason,
                        onRetryEpisodes = viewModel::retryEpisodes,
                        onStatus = viewModel::onPrimary,
                        onOpenRequestStatus = {
                            statusFromRow = true
                            viewModel.openStatusSheet()
                        },
                        onToggleWatchlist = {
                            failure = null
                            viewModel.toggleWatchlist()
                        },
                        onBlock = { viewModel.blocklist(BlocklistStep.Ask) },
                        onWatch = titleWatch.open,
                    ),
                actionsFocus = actionsFocus,
                notice = notice,
                episodesFocus = episodesFocus,
                statusFocus = statusFocus,
            )
            OpenRequestOnce(openRequestId) { viewModel.openStatusSheet() }
            if (titleWatch.asking) view.watch?.let { TvWatchChoiceOverlay(it, actionsFocus, titleWatch.dismiss) }
            val requestRestoreTo = if (requestFromEpisode) episodesFocus else actionsFocus
            val statusRestoreTo = if (statusFromRow && view.hasStatusButton) statusFocus else actionsFocus
            TvSeriesSheets(current, viewModel, statusRestoreTo, openRequestId, requestRestoreTo, { statusFromRow = false }) {
                requestFromEpisode = false
            }
        }
    }
}

/** The sheets a show's page opens: where it stands, its request and Block's confirm. The first two hand focus back to the primary as they close. */
@Composable
private fun TvSeriesSheets(
    current: SeriesPageUiState.Ready,
    viewModel: SeriesPageViewModel,
    statusRestoreTo: FocusRequester,
    openRequestId: Int?,
    requestRestoreTo: FocusRequester,
    onStatusClosed: () -> Unit,
    onRequestClosed: () -> Unit,
) {
    val series = current.series
    val actionsModel = titleActionsModel(series.standard, series.fourK, series.requests, series.mayReport)
    val server by hiltViewModel<TvRequestServerViewModel>().uiState.collectAsStateWithLifecycle()
    if (current.blockConfirmOpen) {
        TvBlockConfirm(
            title = series.name,
            onBlock = { viewModel.blocklist(BlocklistStep.Block) },
            onCancel = { viewModel.blocklist(BlocklistStep.Cancel) },
        )
    }
    if (current.statusSheetOpen || current.manageSheetOpen) {
        TvStatusOverlay(
            facts =
                TvStatusFacts(
                    title = series.name,
                    state = actionsModel.primary.state,
                    canRequest = series.canRequest,
                    requestCount = series.requests.size,
                    requests = rememberStatusRequests(series.requests),
                    fourKOpen = series.fourK?.mayRequest == true,
                    remainingOpen = series.standard.mayRequest,
                    mayUnblock = series.mayUnblock,
                    report =
                        reportTarget("tv", series.tmdbId, reportsFourK(series.standard, series.fourK), server)
                            .takeIf { actionsModel.canReport },
                    meta = series.firstAirYear,
                ),
            server = server,
            restoreTo = statusRestoreTo,
            onRow = { row -> viewModel.onStatusRow(row) },
            onChanged = viewModel::reload,
            startRequestId = openRequestId,
            onClosed = {
                onStatusClosed()
                viewModel.closeSheet(TitleSheet.Status)
                viewModel.closeSheet(TitleSheet.Manage)
            },
        )
    }
    if (current.requestSheetOpen) {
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
            restoreTo = requestRestoreTo,
            onClosed = { result ->
                // The hand-back to an episode belongs to the one sheet an episode opened, not to the next one opened another way.
                onRequestClosed()
                if (result != null) viewModel.requested(result) else viewModel.closeRequestSheet()
            },
        )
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
    TvSideSheetStack(root = REQUEST_PAGE_ROOT, onDismissRequest = closer::close, closer = closer) { nav ->
        TvTitleRequestSheet(
            target = target,
            nav = nav,
            onResult = {
                answer = it
                closer.close()
            },
        )
    }
}

/**
 * Opens the page's request sheet once when the page was opened for the request [id], and not again after a rotation. The sheet is the one
 * the status sheet, opened directly rather than through the primary, which can be the request form, and it opens on that request's page.
 */
@Composable
private fun OpenRequestOnce(
    id: Int?,
    open: () -> Unit,
) {
    var done by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (id != null && !done) {
            done = true
            open()
        }
    }
}
