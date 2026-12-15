package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.seeAll
import com.cooper.binge.companion.seerr.discover.sliders.seeAllList
import com.cooper.binge.companion.seerr.discover.sliders.tileGrid
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.TitleListRoute
import com.cooper.binge.companion.seerr.ui.hubs.HubViewModel
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasViewModel

/**
 * A discovery tab: the hub the phone's tab of the same kind shows, on its own view model per [tab], so the two load and refresh apart.
 * A card opens its title's page through [onOpenTitle], and a genre, studio or network tile, or the See all card ending a row, its filtered grid through [onOpenGrid]; all are
 * pages on the overlay stack over the shell, which owns Back and the return of focus to the card. Try again also asks the shell's hub to
 * re-check through [onRecheckHub], and [recoveries] counts the times the shell has seen the server answer again.
 */
@Composable
internal fun TvHubEntry(
    tab: HubTab,
    onRecheckHub: () -> Unit,
    recoveries: Int,
    onOpenTitle: (TvTitleRef) -> Unit,
    onOpenGrid: (DiscoverGridRoute) -> Unit,
    onOpenList: (TitleListRoute) -> Unit,
) {
    val model = hiltViewModel<HubViewModel, HubViewModel.Factory>(key = "tv-hub-$tab", creationCallback = { it.create(tab) })
    val state by model.uiState.collectAsStateWithLifecycle()
    // A page that failed while the server was down loads again once the shell has seen it answer, now or when the tab is next shown.
    LaunchedEffect(recoveries) { model.recovered(recoveries) }
    // Coming back to the app, or to this tab, reads again what failed while the server answered, and nothing else; no timer runs.
    LifecycleResumeEffect(model) {
        model.returned()
        onPauseOrDispose {}
    }
    // The hub's own extras cache, one per tab as the view model is, so the two tabs load and clear apart.
    val extrasModel = hiltViewModel<TitleExtrasViewModel>(key = "tv-hub-extras-$tab")
    val extras by extrasModel.uiState.collectAsStateWithLifecycle()
    TvDiscoverHub(
        tab = tab,
        state = state,
        onRetry = {
            model.refresh()
            // The account and the tabs the server decides ride the shell's hub, which failed with the same server.
            onRecheckHub()
        },
        onOpenTitle = { onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) },
        onOpenTile = { row, tile -> row.tileGrid(tile)?.let { onOpenGrid(DiscoverGridRoute(it.kind, it.preset, tile.name)) } },
        onSeeAll = { row, title ->
            row.seeAll()?.let { onOpenGrid(DiscoverGridRoute(it.kind, it.preset, title)) }
                ?: row.seeAllList()?.let { onOpenList(TitleListRoute(it.list, it.kind, title)) }
        },
        onLoadMore = model::loadMore,
        onRetryMore = model::retryMore,
        extras = extras,
        onNeedExtras = extrasModel::onNeedExtras,
    )
}
