package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.hubs.HubViewModel

/**
 * A discovery tab: the hub the phone's tab of the same kind shows, on its own view model per [tab], so the two load and refresh apart. A card
 * opens its title's page over the shell, through [onOpenTitle].
 */
@Composable
internal fun TvHubEntry(
    tab: HubTab,
    onOpenTitle: (TvTitleRef) -> Unit,
) {
    val model = hiltViewModel<HubViewModel, HubViewModel.Factory>(key = "tv-hub-$tab", creationCallback = { it.create(tab) })
    val state by model.uiState.collectAsStateWithLifecycle()
    TvDiscoverHub(
        tab = tab,
        state = state,
        onRetry = model::refresh,
        onOpenTitle = { onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) },
        loadExtras = model::titleExtras,
    )
}
