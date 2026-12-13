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
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.tv.toRows

/**
 * The watchlist screen's entry on the overlay stack: the view model's list as a grid, and the sheet of the card that was pressed. [onOpenTitle]
 * opens the title's page above the screen; [onBack] is what Back calls once no sheet is open.
 */
@Composable
internal fun TvWatchlistEntry(
    onOpenTitle: (TitleKind, Int) -> Unit,
    onBack: () -> Unit,
    viewModel: TvWatchlistViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val items = viewModel.entries.collectAsLazyPagingItems()
    var opened by remember { mutableStateOf<WatchlistEntry?>(null) }
    val now = remember { System.currentTimeMillis() }
    TvWatchlistGrid(
        count = state.total,
        rows = items.toRows(null) { it.key() },
        facts = { state.facts[it.key()] },
        onNeedFacts = viewModel::onNeedFacts,
        detailOpen = opened != null,
        onOpen = { opened = it },
        onRetryLoad = { items.retry() },
        onBack = onBack,
        now = now,
    )
    opened?.let { entry ->
        val key = entry.key()
        val closer =
            rememberTvOverlayCloser(restoreTo = null, onClose = {
                opened = null
                viewModel.clearRemovalFailure()
            })
        LaunchedEffect(viewModel) {
            viewModel.events.collect { event -> if (event is TvWatchlistEvent.Removed && event.key == key) closer.close() }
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
                    onView = { onOpenTitle(entry.kind, entry.tmdbId) },
                    onRemove = { viewModel.remove(entry) },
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
