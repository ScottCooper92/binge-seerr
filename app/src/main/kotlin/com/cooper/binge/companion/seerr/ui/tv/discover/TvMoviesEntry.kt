package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.hubs.HubViewModel

/**
 * The Movies tab: the hub the phone's Movies tab shows, on its own view model, so the two load and refresh apart. A card opens its title's
 * page over the shell, through [onOpenTitle].
 */
@Composable
internal fun TvMoviesEntry(onOpenTitle: (TvTitleRef) -> Unit) {
    val model = hiltViewModel<HubViewModel, HubViewModel.Factory>(key = TV_MOVIES_KEY, creationCallback = { it.create(HubTab.Movies) })
    val state by model.uiState.collectAsStateWithLifecycle()
    TvDiscoverHub(
        tab = HubTab.Movies,
        state = state,
        onRetry = model::refresh,
        onOpenTitle = { onOpenTitle(TvTitleRef(it.kind, it.tmdbId)) },
        loadExtras = model::titleExtras,
    )
}

private const val TV_MOVIES_KEY = "tv-movies"
