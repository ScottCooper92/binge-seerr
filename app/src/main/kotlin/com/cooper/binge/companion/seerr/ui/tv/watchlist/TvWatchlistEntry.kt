package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.tv.TvPagedRows
import com.cooper.binge.companion.seerr.ui.tv.toRows
import kotlinx.coroutines.flow.Flow

/**
 * The watchlist screen's entry on the overlay stack: the view model's list and state as the screen. [onOpenTitle] opens the title's
 * page above the screen; [onBack] is what Back calls once no sheet is open.
 */
@Composable
internal fun TvWatchlistEntry(
    onOpenTitle: (TitleKind, Int) -> Unit,
    onBack: () -> Unit,
    viewModel: TvWatchlistViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val items = viewModel.entries.collectAsLazyPagingItems()
    TvWatchlistScreen(
        state = state,
        rows = items.toRows(null) { it.key() },
        events = viewModel.events,
        onRetryLoad = { items.retry() },
        actions =
            TvWatchlistScreenActions(
                onNeedFacts = viewModel::onNeedFacts,
                onRemove = viewModel::remove,
                onSheetClosed = viewModel::clearRemovalFailure,
                onOpenTitle = onOpenTitle,
                onBack = onBack,
            ),
    )
}

private data class OpenedCard(
    val index: Int,
    val count: Int,
)

/** [index] is the card the grid arrives on when it is made again for [generation]; null leaves it to the grid. */
private data class GridArrival(
    val generation: Int,
    val index: Int?,
)

/** What the watchlist screen asks of its host. */
internal class TvWatchlistScreenActions(
    val onNeedFacts: (WatchlistEntry) -> Unit,
    val onRemove: (WatchlistEntry) -> Unit,
    val onSheetClosed: () -> Unit,
    val onOpenTitle: (TitleKind, Int) -> Unit,
    val onBack: () -> Unit,
)

/**
 * The grid of watchlist cards and the sheet of the card that was pressed, from the screen's [state] and [rows]. Pressing a card opens its
 * sheet and closing it returns focus to that card; a removal that lands ([events]) closes the sheet and focus goes on from where the card was.
 * A test or a frame draws this with its own state and rows.
 */
@Composable
internal fun TvWatchlistScreen(
    state: TvWatchlistUiState,
    rows: TvPagedRows<WatchlistEntry>,
    events: Flow<TvWatchlistEvent>,
    onRetryLoad: () -> Unit,
    actions: TvWatchlistScreenActions,
    now: Long = remember { System.currentTimeMillis() },
) {
    var opened by remember { mutableStateOf<WatchlistEntry?>(null) }
    // Where the pressed card sat and how many were loaded, so a removal knows whether it was the last one.
    var openedAt by remember { mutableStateOf(OpenedCard(0, 0)) }
    // Past the last card there is none to land on, so the grid is made again on the one before it and arrives there once.
    var arrival by remember { mutableStateOf(GridArrival(0, null)) }
    // Index keys, so a card taken off leaves the grid's memory on the card that slides into its place instead of retiring it.
    val indexed = TvPagedRows(rows.count, rows.at, itemKey = { it }, refresh = rows.refresh, append = rows.append)
    key(arrival.generation) {
        TvWatchlistGrid(
            count = state.total,
            rows = indexed,
            facts = { state.facts[it.key()] },
            onNeedFacts = actions.onNeedFacts,
            detailOpen = opened != null,
            onOpen = { pressed ->
                openedAt =
                    OpenedCard(index = (0 until rows.count).firstOrNull { rows.at(it)?.key() == pressed.key() } ?: 0, count = rows.count)
                opened = pressed
            },
            onRetryLoad = onRetryLoad,
            onBack = actions.onBack,
            now = now,
            initialFocusedIndex = arrival.index,
        )
    }
    opened?.let { entry ->
        val key = entry.key()
        val closer =
            rememberTvOverlayCloser(
                restoreTo = null,
                onClose = {
                    opened = null
                    actions.onSheetClosed()
                },
            )
        LaunchedEffect(events) {
            events.collect { event ->
                if (event is TvWatchlistEvent.Removed && event.key == key) {
                    val last = openedAt.index == openedAt.count - 1 && openedAt.count > 1
                    if (last) arrival = GridArrival(arrival.generation + 1, openedAt.index - 1)
                    closer.close()
                }
            }
        }
        val facts = state.facts[key]
        TvWatchlistSheet(
            entry = entry,
            facts = facts,
            removal =
                when {
                    state.removing == key -> TvWatchlistRemoval.Removing
                    state.removalFailed == key -> TvWatchlistRemoval.Failed
                    else -> TvWatchlistRemoval.Idle
                },
            requestTarget = entry.requestTarget(facts),
            actions =
                TvWatchlistSheetActions(
                    onDismiss = closer::close,
                    onView = { actions.onOpenTitle(entry.kind, entry.tmdbId) },
                    onRemove = { actions.onRemove(entry) },
                    onRequested = { closer.close() },
                ),
            now = now,
            closer = closer,
        )
    }
}

/** What the request sheet is for, where this title can be requested now by this account; null otherwise. */
internal fun WatchlistEntry.requestTarget(facts: WatchlistTitleFacts?): RequestSheetTarget? =
    facts?.takeIf { it.requestable }?.let {
        RequestSheetTarget(
            kind = kind,
            tmdbId = tmdbId,
            title = it.name,
            standardOpen = it.standard.mayRequest,
            fourKOpen = it.fourK?.mayRequest == true,
            seasonChoices = it.seasonChoices,
            partialRequests = it.partialRequests,
            posterUrl = it.posterUrl,
            meta = it.year,
        )
    }
