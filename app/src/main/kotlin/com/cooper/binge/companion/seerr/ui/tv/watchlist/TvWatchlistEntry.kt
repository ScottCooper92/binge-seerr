package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.discover.title.requestMeta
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
                onRequested = viewModel::requested,
                onSheetClosed = viewModel::clearRemovalFailure,
                onOpenTitle = onOpenTitle,
                onBack = onBack,
            ),
    )
}

/** What the watchlist screen asks of its host. */
internal class TvWatchlistScreenActions(
    val onNeedFacts: (WatchlistEntry) -> Unit,
    val onRemove: (WatchlistEntry) -> Unit,
    val onRequested: (WatchlistEntry, RequestResult) -> Unit,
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
    TvWatchlistGrid(
        count = state.total,
        rows = rows,
        facts = { state.facts[it.key()] },
        onNeedFacts = actions.onNeedFacts,
        detailOpen = opened != null,
        onOpen = { opened = it },
        onRetryLoad = onRetryLoad,
        onBack = actions.onBack,
        now = now,
    )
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
            events.collect { event -> if (event is TvWatchlistEvent.Removed && event.key == key) closer.close() }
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
            requestTarget = entry.requestTarget(facts, watchlistRequestMeta(entry, facts)),
            actions =
                TvWatchlistSheetActions(
                    onDismiss = closer::close,
                    onView = { actions.onOpenTitle(entry.kind, entry.tmdbId) },
                    onRemove = { actions.onRemove(entry) },
                    onRequested = {
                        actions.onRequested(entry, it)
                        closer.close()
                    },
                ),
            now = now,
            closer = closer,
        )
    }
}

/** What the request sheet is for, where this title can be requested now by this account; null otherwise. */
internal fun WatchlistEntry.requestTarget(
    facts: WatchlistTitleFacts?,
    meta: String? = facts?.year,
): RequestSheetTarget? =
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
            meta = meta,
        )
    }

/** The line under the title in the request sheet from here: a film's year and runtime, as the title page's has them; a show's year. */
@Composable
private fun watchlistRequestMeta(
    entry: WatchlistEntry,
    facts: WatchlistTitleFacts?,
): String? = if (entry.kind == TitleKind.Movie) requestMeta(facts?.year, facts?.runtimeMinutes) else facts?.year
