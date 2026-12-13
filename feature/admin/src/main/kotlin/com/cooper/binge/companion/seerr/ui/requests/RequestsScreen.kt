package com.cooper.binge.companion.seerr.ui.requests

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.binge.designsystem.component.BingeBarIconAction
import com.binge.designsystem.component.BingeConfirmDialog
import com.binge.designsystem.component.FilterChipItem
import com.binge.designsystem.component.SnackbarMessageKind
import com.binge.designsystem.component.showSnackbar
import com.binge.designsystem.template.FilteredListScreen
import com.binge.designsystem.template.ScreenBar
import com.cooper.binge.companion.seerr.feature.admin.R
import com.cooper.binge.companion.seerr.ui.state.DialogMessage
import com.cooper.binge.companion.seerr.ui.state.ErrorScreen
import com.cooper.binge.companion.seerr.ui.state.LoadingScreen
import com.cooper.binge.companion.seerr.ui.state.MessageDialogHost
import com.cooper.binge.companion.seerr.ui.state.SortSheet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import com.cooper.binge.companion.seerr.core.ui.R as UiR

class RequestsActions(
    val onBack: () -> Unit,
    val onFilterChange: (RequestFilter) -> Unit,
    val onSortChange: (RequestSort) -> Unit,
    val onOpen: (RequestItem) -> Unit,
    val onRetryLoad: () -> Unit,
    /** A pull refreshed a list, so the chips re-read their counts. */
    val onRefreshCounts: () -> Unit,
    /** A moderation from a row's sheet finished, so the lists and counts are stale. */
    val onChanged: () -> Unit,
    /**
     * A request's actions sheet. A slot because it is the request's own detail view model that backs it,
     * so a row's sheet carries the same edit and media rows as the detail page's.
     */
    val detailSheet: @Composable (SiblingSheet) -> Unit,
    /** A row's poster, tapped: the title's own page. Null where discovery is off, so the poster is no target and the row opens the request. */
    val onOpenTitle: ((RequestItem) -> Unit)? = null,
    /**
     * Turns Discovery on, offered on the phone's empty own-requests list while it is off. Null where there is nothing to turn on: Discovery
     * is on, or the screen is the television's, which ignores the setting.
     */
    val onTurnOnDiscovery: (() -> Unit)? = null,
)

/**
 * The requests browser: a page of paged rows per filter, swiped between or picked from chips carrying the
 * server's totals. The ViewModel owns the selected filter; a chip's index is its filter's ordinal.
 *
 * @param shouldRefresh true at most once per list version per filter, so a freshly composed, current
 * page does not blank-refresh after a moderation elsewhere.
 * @param showBack false when the hub is showing beside this pane, where a back arrow to it is redundant.
 * @param pullState a still frame's resting pull for every page; null gives each page M3's own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsScreen(
    state: RequestsUiState,
    requestsFor: (RequestFilter) -> Flow<PagingData<RequestItem>>,
    shouldRefresh: (RequestFilter, Int) -> Boolean,
    actions: RequestsActions,
    showBack: Boolean = true,
    pullState: PullToRefreshState? = null,
) {
    var showSort by rememberSaveable { mutableStateOf(false) }
    // The request whose sheet was last opened, and whether it is up: dismissing keeps the id so a
    // moderation's result, which lands after the sheet closes, still reaches its snackbar and the list.
    var sheetId by rememberSaveable { mutableStateOf<Int?>(null) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var sheetItem by remember { mutableStateOf<RequestItem?>(null) }
    val ready = state as? RequestsUiState.Ready
    val snackbarHostState = remember { SnackbarHostState() }
    FilteredListScreen(
        bar = ScreenBar.Small,
        title = stringResource(R.string.hub_section_requests),
        onBack = actions.onBack.takeIf { showBack },
        // The console keeps its single-line bar and an opaque header; the default is the gallery's transparent collapsing bar.
        headerBackground = MaterialTheme.colorScheme.background,
        scrimFraction = 0f,
        filters =
            ready
                ?.let { loaded ->
                    RequestFilter.entries.map { FilterChipItem(label = stringResource(it.labelRes()), count = loaded.counts?.countFor(it)) }
                }.orEmpty(),
        selectedFilter = ready?.filter?.ordinal ?: 0,
        onFilterChange = { actions.onFilterChange(RequestFilter.entries[it]) },
        ready = ready != null,
        snackbarHostState = snackbarHostState,
        actions = { glassBackgroundAlpha ->
            if (ready != null) {
                BingeBarIconAction(
                    Icons.Filled.SwapVert,
                    stringResource(R.string.requests_sort_cd),
                    { showSort = true },
                    glassBackgroundAlpha = glassBackgroundAlpha,
                )
            }
        },
        notReady = { padding ->
            when (state) {
                is RequestsUiState.Error ->
                    ErrorScreen(error = state.error, modifier = Modifier.padding(padding), onRetry = actions.onRetryLoad)
                else -> LoadingScreen(Modifier.fillMaxSize().padding(padding))
            }
        },
    ) { page, contentPadding ->
        // `ready` is non-null whenever a page composes: the template shows notReady until it is.
        ready?.let { loaded ->
            RequestsPage(
                filter = RequestFilter.entries[page],
                state = loaded,
                requestsFor = requestsFor,
                shouldRefresh = shouldRefresh,
                actions = actions,
                onManage = { item ->
                    sheetId = item.id
                    sheetItem = item
                    sheetOpen = true
                },
                contentPadding = contentPadding,
                pullState = pullState,
            )
        }
    }
    if (showSort && ready != null) {
        SortSheet(
            choices = RequestSort.entries,
            selected = ready.sort,
            label = { stringResource(it.labelRes()) },
            icon = { it.icon() },
            onSelect = actions.onSortChange,
            onDismiss = { showSort = false },
        )
    }
    sheetId?.let { id ->
        actions.detailSheet(
            SiblingSheet(
                requestId = id,
                open = sheetOpen,
                snackbarHostState = snackbarHostState,
                onDismiss = { sheetOpen = false },
                onChanged = actions.onChanged,
                preview = sheetItem?.takeIf { it.id == id }?.let { RequestPreview(it, it.actions(ready?.scope ?: ModerationScope())) },
            ),
        )
    }
}

/**
 * One filter's page. The pager composes a page before the selection lands on it — the pages either side of
 * the selected one are kept composed — so a page collects its own [filter]'s rows and never the selected
 * one's. Refreshing is the selected page's alone: a neighbour or a page only swiped past must not spend the
 * list's one refresh for this version.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequestsPage(
    filter: RequestFilter,
    state: RequestsUiState.Ready,
    requestsFor: (RequestFilter) -> Flow<PagingData<RequestItem>>,
    shouldRefresh: (RequestFilter, Int) -> Boolean,
    actions: RequestsActions,
    onManage: (RequestItem) -> Unit,
    contentPadding: PaddingValues,
    pullState: PullToRefreshState?,
) {
    val lazyItems = requestsFor(filter).collectAsLazyPagingItems()
    val selected = filter == state.filter
    // A moderation bumps the version; a stale page refreshes once it is selected, anchored, keeping its scroll.
    LaunchedEffect(state.listVersion, selected) {
        if (selected && shouldRefresh(filter, state.listVersion)) lazyItems.refresh()
    }
    RequestsBody(
        filter = filter,
        lazyItems = lazyItems,
        lastRefresh = state.refreshes[filter],
        scope = state.scope,
        now = state.now,
        onOpen = actions.onOpen,
        onOpenTitle = actions.onOpenTitle,
        onTurnOnDiscovery = actions.onTurnOnDiscovery,
        onManage = onManage,
        onPull = actions.onRefreshCounts,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        pullState = pullState,
    )
}

/**
 * Each moderation outcome as a snackbar, but for one shown in place; a newer one supersedes the one still showing.
 * An outcome that explains a cause and a next step is a dialog instead (see [ModerationEvent.dialogMessage]), and a
 * half-done block offers [onRetryBlock] there, since only the block is left to do. [onNotNow] hears that the offer
 * was turned down, so a page that was kept open for the answer can leave.
 */
@Composable
fun ModerationSnackbarEffect(
    events: Flow<ModerationEvent>,
    snackbarHostState: SnackbarHostState,
    onRetryBlock: (RequestItem) -> Unit,
    onNotNow: () -> Unit,
) {
    val resources = LocalResources.current
    var dialog by remember { mutableStateOf<DialogMessage?>(null) }
    var retry by remember { mutableStateOf<BlockRetry?>(null) }
    MessageDialogHost(dialog) { dialog = null }
    retry?.let { pending ->
        BingeConfirmDialog(
            title = pending.message.title,
            message = pending.message.body,
            confirmLabel = stringResource(UiR.string.action_try_again),
            dismissLabel = stringResource(R.string.action_not_now),
            onConfirm = {
                retry = null
                onRetryBlock(pending.item)
            },
            onDismissRequest = {
                retry = null
                onNotNow()
            },
        )
    }
    LaunchedEffect(events) {
        events.collectLatest { event ->
            event.dialogMessage(resources)?.let { message ->
                snackbarHostState.currentSnackbarData?.dismiss()
                val item = event.blockToRetry()
                if (item != null) retry = BlockRetry(item, message) else dialog = message
                return@collectLatest
            }
            val message = event.messageRes() ?: return@collectLatest
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = resources.getString(message),
                kind = if (event.isError()) SnackbarMessageKind.Error else SnackbarMessageKind.Confirmation,
            )
        }
    }
}

/** A block that failed after its decline or removal landed, and the title a retry would block. */
private class BlockRetry(
    val item: RequestItem,
    val message: DialogMessage,
)

/** The request to block again for a half-done decline or removal; null for any other outcome. */
fun ModerationEvent.blockToRetry(): RequestItem? =
    when (this) {
        is ModerationEvent.DeclinedButBlockFailed -> item
        is ModerationEvent.RemovedButBlockFailed -> item
        else -> null
    }
