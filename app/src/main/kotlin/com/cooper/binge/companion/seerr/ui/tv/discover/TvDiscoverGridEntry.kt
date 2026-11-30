package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.grid.startingSort
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridEvent
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridViewModel
import java.time.LocalDate

/**
 * The filterable grid behind a Movies or TV tile, over the hub: the phone's own [DiscoverGridViewModel], so the order, the filters and
 * the paging are the same ones, in a view model keyed by the route so each grid is its own and Back drops it. Back closes the grid and
 * hands focus to the hub, which still holds the card the user opened it from. [onOpenTitle] hears a card's OK.
 */
@Composable
internal fun TvDiscoverGridEntry(
    route: DiscoverGridRoute,
    onOpenTitle: (HubCard) -> Unit,
    onDone: () -> Unit,
) {
    val tomorrow = remember { LocalDate.now().plusDays(1).toString() }
    val model =
        hiltViewModel<DiscoverGridViewModel, DiscoverGridViewModel.Factory>(
            key = "tv-grid-$route",
            creationCallback = { it.create(route.kind, route.preset, route.title, tomorrow, route.filters, route.sort) },
        )
    val state by model.uiState.collectAsStateWithLifecycle()
    val currentOpen by rememberUpdatedState(onOpenTitle)
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is DiscoverGridEvent.Open -> currentOpen(event.card)
            }
        }
    }
    BackHandler(onBack = onDone)
    TvDiscoverGridPage(
        kind = route.kind,
        state = state,
        defaultSort = route.preset.startingSort(route.kind),
        actions =
            TvDiscoverGridActions(
                onApply = model::onApply,
                onClearAll = model::onResetFilters,
                onRetry = model::onRetry,
                onLoadMore = model::onLoadMore,
                onOpenTitle = model::onOpenTitle,
            ),
    )
}
