package com.cooper.binge.companion.seerr.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.flags.LocalDiscoveryEnabled
import com.cooper.binge.companion.seerr.ui.discover.title.LocalOpenTitle
import com.cooper.binge.companion.seerr.ui.requests.EditRequestActions
import com.cooper.binge.companion.seerr.ui.requests.ManageMediaActions
import com.cooper.binge.companion.seerr.ui.requests.ModerationSnackbarEffect
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailScreen
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailViewModel
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.RequestManagementSheets
import com.cooper.binge.companion.seerr.ui.requests.RequestSheetPlaceholder
import com.cooper.binge.companion.seerr.ui.requests.RequestsActions
import com.cooper.binge.companion.seerr.ui.requests.RequestsScreen
import com.cooper.binge.companion.seerr.ui.requests.RequestsViewModel
import com.cooper.binge.companion.seerr.ui.requests.SheetDetailLoad
import com.cooper.binge.companion.seerr.ui.requests.SiblingSheet
import com.cooper.binge.companion.seerr.ui.settings.DiscoveryOfferViewModel

@Composable
internal fun RequestDetailEntry(
    requestId: Int,
    onBack: () -> Unit,
    onOpenUser: (Int) -> Unit,
    onOpenServices: () -> Unit,
    onOpenTitle: ((kind: TitleKind, tmdbId: Int) -> Unit)? = null,
    viewModel: RequestDetailViewModel =
        hiltViewModel<RequestDetailViewModel, RequestDetailViewModel.Factory>(creationCallback = { factory -> factory.create(requestId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val toTitle = onOpenTitle.takeIf { LocalDiscoveryEnabled.current }
    val loaded = state as? RequestDetailUiState.Ready
    if (toTitle != null && loaded != null) {
        // The request is a sheet over its title now: this page only reads which title, and hands over to it.
        LaunchedEffect(requestId) {
            toTitle(
                loaded.detail.item.mediaType
                    .toTitleKind(),
                loaded.detail.item.tmdbId,
            )
        }
        return
    }
    DisposableEffect(viewModel) {
        viewModel.setScreenVisible(true)
        onDispose { viewModel.setScreenVisible(false) }
    }
    RequestDetailScreen(
        state = state,
        events = viewModel.events,
        actions =
            viewModel.toActions(
                requestId = requestId,
                state = state,
                onBack = onBack,
                onOpenUser = onOpenUser,
                onOpenServices = onOpenServices,
                siblingSheet = { sheet -> SiblingRequestSheet(sheet, onOpenUser, onOpenServices) },
            ),
    )
}

/**
 * Another request's actions over the request page, backed by that request's own view model. Keyed by
 * the request so each one opened is fetched once and kept while the page stays, and so opening the
 * same one again is instant. The view model is held while [SiblingSheet.open] is false too, because
 * a moderation's result arrives after the sheet has closed and its snackbar and the page's reload
 * ride that result.
 */
@Composable
internal fun SiblingRequestSheet(
    sheet: SiblingSheet,
    onOpenUser: (Int) -> Unit,
    onOpenServices: () -> Unit,
) {
    val viewModel =
        hiltViewModel<RequestDetailViewModel, RequestDetailViewModel.Factory>(
            key = "request-detail-${sheet.requestId}",
            creationCallback = { factory -> factory.create(sheet.requestId) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val current by rememberUpdatedState(sheet)
    ModerationSnackbarEffect(viewModel.events, sheet.snackbarHostState, viewModel.moderation::blockTitle, onNotNow = {})
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            // The list hears of it through RequestChanges, sent by this view model (#3251).
            if (event.removesTheRequest) current.onDismiss()
        }
    }
    // Each opening, not only the first: the view model outlives a closed sheet, and with it the permissions it read (#1722).
    LaunchedEffect(viewModel, sheet.open) { if (sheet.open) viewModel.onManageOpened() }
    val page = state
    if (page is RequestDetailUiState.Ready || sheet.preview != null) {
        RequestManagementSheets(
            state = page as? RequestDetailUiState.Ready,
            actions =
                viewModel.toActions(
                    requestId = sheet.requestId,
                    state = page,
                    onBack = sheet.onDismiss,
                    onOpenUser = onOpenUser,
                    onOpenServices = onOpenServices,
                    siblingSheet = {},
                    fallbackItem = sheet.preview?.item,
                ),
            acting = sheet.open,
            onDismissActing = sheet.onDismiss,
            preview = sheet.preview,
            detailLoad = page.sheetDetailLoad(),
            onRetryDetail = viewModel::reload,
            titleRows = sheet.titleRows,
            titleState = sheet.titleState,
            titleBack = sheet.titleBack,
            scope = sheet.scope,
            cards = sheet.cards,
        )
    } else if (sheet.open) {
        RequestSheetPlaceholder(state = page, onRetry = viewModel::reload, onDismiss = sheet.onDismiss)
    }
}

/** Every callback a request's screen or sheet makes, bound to [this] view model's request. */
private fun RequestDetailViewModel.toActions(
    requestId: Int,
    state: RequestDetailUiState,
    onBack: () -> Unit,
    onOpenUser: (Int) -> Unit,
    onOpenServices: () -> Unit,
    siblingSheet: @Composable (SiblingSheet) -> Unit,
    fallbackItem: RequestItem? = null,
): RequestDetailActions =
    RequestDetailActions(
        onBack = onBack,
        onRetry = ::reload,
        onRefresh = ::refresh,
        onReportIssue = ::reportIssue,
        onDismissReport = ::dismissReport,
        onApprove = { moderation.approve(requestId) },
        onRetryRequest = { moderation.retry(requestId) },
        onDecline = { block ->
            ((state as? RequestDetailUiState.Ready)?.detail?.item ?: fallbackItem)?.let { moderation.decline(it, block) }
        },
        onRemove = { block ->
            ((state as? RequestDetailUiState.Ready)?.detail?.item ?: fallbackItem)?.let { moderation.remove(it, block) }
        },
        onBlockTitle = moderation::blockTitle,
        onStartEdit = ::startEdit,
        siblingSheet = siblingSheet,
        actionsLandedNow = ::actionsLandedNow,
        onOpenUser = onOpenUser,
        edit =
            EditRequestActions(
                onToggleSeason = editor::toggleSeason,
                onSelectAllSeasons = editor::selectAllSeasons,
                onSelectServer = editor::selectServer,
                onSelectProfile = editor::selectProfile,
                onSelectRootFolder = editor::selectRootFolder,
                onToggleTag = editor::toggleTag,
                onSave = editor::save,
                onDismiss = editor::cancel,
            ),
        media =
            ManageMediaActions(
                onSetStatus = { mediaId, status, is4k ->
                    val seasons =
                        (state as? RequestDetailUiState.Ready)
                            ?.detail
                            ?.seasons
                            ?.map { it.number }
                            .orEmpty()
                    moderation.setMediaStatus(requestId, mediaId, status, is4k, seasons)
                },
                onClearData = { mediaId -> moderation.clearMedia(requestId, mediaId) },
                onDeleteFiles = { mediaId, is4k, removeRequestIds ->
                    moderation.deleteMediaFiles(requestId, mediaId, is4k, removeRequestIds)
                },
                onOpenServices = {
                    forgetNoDefaultServer()
                    onOpenServices()
                },
            ),
        onManageOpened = ::onManageOpened,
    )

@Composable
internal fun RequestsEntry(
    onBack: () -> Unit,
    showBack: Boolean,
    onOpen: (Int) -> Unit,
    onOpenUser: (Int) -> Unit,
    onOpenServices: () -> Unit,
    viewModel: RequestsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val discovery = LocalDiscoveryEnabled.current
    val openTitle = LocalOpenTitle.current
    val discoveryOffer = hiltViewModel<DiscoveryOfferViewModel>()
    // The chip counts refetch on arrival, so a moderation elsewhere shows without a poll.
    DisposableEffect(viewModel) {
        viewModel.setScreenVisible(true)
        onDispose { viewModel.setScreenVisible(false) }
    }
    RequestsScreen(
        state = state,
        showBack = showBack,
        requestsFor = viewModel::requests,
        shouldRefresh = viewModel::shouldRefresh,
        actions =
            RequestsActions(
                onBack = onBack,
                onFilterChange = viewModel::setFilter,
                onSortChange = viewModel::setSort,
                onOpen = { item -> onOpen(item.id) },
                onRetryLoad = viewModel::retry,
                onRefreshCounts = viewModel::refreshCounts,
                onChanged = viewModel::listChanged,
                detailSheet = { sheet -> SiblingRequestSheet(sheet, onOpenUser, onOpenServices) },
                onOpenTitle = { item: RequestItem -> openTitle(item.mediaType.toTitleKind(), item.tmdbId, "") }.takeIf { discovery },
                onTurnOnDiscovery = discoveryOffer::turnOn.takeUnless { discovery },
            ),
    )
}

/** What a sheet opened from a preview says about the detail still behind it. */
internal fun RequestDetailUiState.sheetDetailLoad(): SheetDetailLoad =
    when (this) {
        is RequestDetailUiState.Ready -> SheetDetailLoad.Loaded
        RequestDetailUiState.Loading -> SheetDetailLoad.Loading
        is RequestDetailUiState.Seeded -> error?.let { SheetDetailLoad.Failed(it) } ?: SheetDetailLoad.Loading
        is RequestDetailUiState.Error -> SheetDetailLoad.Failed(error)
    }
