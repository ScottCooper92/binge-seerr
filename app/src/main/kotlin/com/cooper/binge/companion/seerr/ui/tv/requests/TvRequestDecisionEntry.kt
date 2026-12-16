package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.template.TvPageHosting
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailViewModel
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.TvLoadingPlate
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrErrorPage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestServerState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef

/** Whether the Requests hub opens this request's card on its decision sheet: a request still awaiting a decision. Every other card opens its title. */
internal fun RequestItem.opensDecision(): Boolean = status == SeerrRequestStatusCode.Pending

/** The title's page this request is for, opened on the request itself where [openRequest] says so. */
internal fun RequestItem.titleRef(openRequest: Boolean = false): TvTitleRef =
    TvTitleRef(
        kind = if (mediaType == RequestMediaType.Tv) TitleKind.Series else TitleKind.Movie,
        tmdbId = tmdbId,
        openRequestId = id.takeIf { openRequest },
    )

/**
 * A pending request's decision sheet over the Requests tab, over the request's own view model. [onOpenTitle] opens the request's title,
 * and the sheet closes first, so Back from the title lands where the card was.
 */
@Composable
internal fun TvRequestDecisionEntry(
    requestId: Int,
    closer: TvOverlayCloser,
    onOpenTitle: (RequestItem) -> Unit,
    server: TvRequestServerState = TvRequestServerState.Loading,
    viewModel: RequestDetailViewModel = requestViewModel(requestId),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val detail = (state as? RequestDetailUiState.Ready)?.detail
    TvRequestDecisionSheet(
        state = state,
        server = server,
        events = viewModel.events,
        closer = closer,
        actions =
            TvDecisionActions(
                onDismiss = closer::close,
                onRetry = viewModel::reload,
                onApprove = { viewModel.moderation.approve(requestId) },
                onDecline = { detail?.let { viewModel.moderation.decline(it.item, false) } },
                onOpenTitle = {
                    detail?.item?.let {
                        closer.close()
                        onOpenTitle(it)
                    }
                },
            ),
    )
}

/**
 * A link to one request, from a notification or a host's hand-off: it reads the request, and hands it to [onResolved] to open its title's
 * page on that request. A request that cannot be read fails in place, with a Retry, and Back closes it.
 */
@Composable
internal fun TvLinkedRequestEntry(
    requestId: Int,
    onResolved: (RequestItem) -> Unit,
    onDone: () -> Unit,
    viewModel: RequestDetailViewModel = requestViewModel(requestId),
) {
    BackHandler(onBack = onDone)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val resolved by rememberUpdatedState(onResolved)
    val item = (state as? RequestDetailUiState.Ready)?.detail?.item
    LaunchedEffect(item?.id) { item?.let { resolved(it) } }
    when (val current = state) {
        is RequestDetailUiState.Error -> TvSeerrErrorPage(current.error, viewModel::reload, hosting = TvPageHosting.Overlay)
        is RequestDetailUiState.Seeded ->
            current.error?.let { TvSeerrErrorPage(it, viewModel::reload, hosting = TvPageHosting.Overlay) }
                ?: TvLoadingPlate(modifier = Modifier.fillMaxSize(), hosting = TvPageHosting.Overlay)
        else -> TvLoadingPlate(modifier = Modifier.fillMaxSize(), hosting = TvPageHosting.Overlay)
    }
}

@Composable
private fun requestViewModel(requestId: Int): RequestDetailViewModel =
    hiltViewModel<RequestDetailViewModel, RequestDetailViewModel.Factory>(creationCallback = { factory -> factory.create(requestId) })
