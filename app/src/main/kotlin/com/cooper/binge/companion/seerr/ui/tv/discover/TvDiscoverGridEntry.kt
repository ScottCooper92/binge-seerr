package com.cooper.binge.companion.seerr.ui.tv.discover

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
import com.cooper.binge.companion.seerr.ui.grid.DiscoverFilterSection
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridEvent
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridViewModel
import java.time.LocalDate

/**
 * The filterable grid behind a Movies or TV tile, over the hub: the phone's own [DiscoverGridViewModel], so the order, the filters and
 * the paging are the same ones. It is an entry on the overlay stack, so the view model is the entry's own and Back, which closes the grid
 * onto the tile that opened it, is the surface's. [onOpenTitle] hears a card's OK.
 */
@Composable
internal fun TvDiscoverGridEntry(
    route: DiscoverGridRoute,
    onOpenTitle: (HubCard) -> Unit,
) {
    val today = remember { LocalDate.now() }
    val upcomingFrom = remember { today.plusDays(1).toString() }
    val model =
        hiltViewModel<DiscoverGridViewModel, DiscoverGridViewModel.Factory>(
            key = "tv-grid-$route",
            creationCallback = {
                it.create(route.kind, route.preset, route.title, upcomingFrom, route.filters, route.sort, route.keywordNames)
            },
        )
    val state by model.uiState.collectAsStateWithLifecycle()
    val currentOpen by rememberUpdatedState(onOpenTitle)
    // The pane lists the services of one region, so they are asked for once the region is known and the server takes the filter, as the
    // phone's page asks only when its row is offered and opened.
    val vocabulary = state.controls.vocabulary
    val offered = DiscoverFilterSection.WhereToWatch.isOffered(vocabulary, route.kind)
    val region = (state.controls.filters.region ?: vocabulary.defaultRegion).takeIf { offered }
    LaunchedEffect(model, region) { region?.let(model::onProvidersNeeded) }
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is DiscoverGridEvent.Open -> currentOpen(event.card)
            }
        }
    }
    TvDiscoverGridPage(
        kind = route.kind,
        state = state,
        defaultSort = route.preset.startingSort(route.kind),
        heading = route.title,
        today = today,
        actions =
            TvDiscoverGridActions(
                onApply = model::onApply,
                onClearAll = model::onResetFilters,
                onClearGroup = model::onClearGroup,
                onRetry = model::onRetry,
                onLoadMore = model::onLoadMore,
                onOpenTitle = model::onOpenTitle,
                onVisitEnded = model::onVisitEnded,
            ),
    )
}
