package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.ui.TitleListRoute
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.GridControls
import com.cooper.binge.companion.seerr.ui.list.TitleListUiState
import com.cooper.binge.companion.seerr.ui.list.TitleListViewModel

/**
 * Trending's "See all" on television: the same list the phone's screen reads, drawn by the grid page with no filters and the row's name
 * for its heading, as the page has always drawn a list that takes none. The watchlist has its own management screen instead.
 */
@Composable
internal fun TvTitleListEntry(
    route: TitleListRoute,
    onOpenTitle: (HubCard) -> Unit,
) {
    val model =
        hiltViewModel<TitleListViewModel, TitleListViewModel.Factory>(
            key = "tv-list-$route",
            creationCallback = { it.create(route.list, route.kind) },
        )
    val state by model.uiState.collectAsStateWithLifecycle()
    TvDiscoverGridPage(
        kind = route.kind ?: TitleKind.Movie,
        state = state.toGridState(),
        defaultSort = DiscoverSort.PopularityDesc,
        heading = route.title,
        actions =
            TvDiscoverGridActions(
                onApply = { _, _ -> },
                onClearAll = {},
                onClearGroup = {},
                onRetry = model::onRetry,
                onLoadMore = model::onLoadMore,
                onOpenTitle = onOpenTitle,
                onVisitEnded = model::onVisitEnded,
            ),
    )
}

/** The list's state as the grid page reads it: no order and no filters, so the page draws the poster grid alone. */
internal fun TitleListUiState.toGridState(): DiscoverGridUiState {
    val controls = GridControls(sort = null, chip = null)
    return when (this) {
        is TitleListUiState.Loading -> DiscoverGridUiState.Loading(controls)
        is TitleListUiState.Ready -> DiscoverGridUiState.Ready(controls, cards, hasMore, appending, appendFailed)
        is TitleListUiState.Empty -> DiscoverGridUiState.Empty(controls)
        is TitleListUiState.Error -> DiscoverGridUiState.Error(controls, error)
    }
}
