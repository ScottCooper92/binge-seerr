package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.sliders.tileGrid
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.ScopedViewModels
import com.cooper.binge.companion.seerr.ui.hubs.HubViewModel
import com.cooper.binge.companion.seerr.ui.tv.TvPageWithOverlay
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/**
 * The Movies tab: the hub the phone's Movies tab shows, on its own view model, so the two load and refresh apart. A genre or studio
 * tile opens its filtered grid over the hub, and Back returns to the same tile. A title's page is not on television yet, so a card
 * does nothing.
 */
@Composable
internal fun TvMoviesEntry() {
    val model = hiltViewModel<HubViewModel, HubViewModel.Factory>(key = TV_MOVIES_KEY, creationCallback = { it.create(HubTab.Movies) })
    val state by model.uiState.collectAsStateWithLifecycle()
    var grid by rememberSaveable(stateSaver = GridRouteSaver) { mutableStateOf<DiscoverGridRoute?>(null) }
    TvPageWithOverlay(
        overlay =
            grid?.let { route ->
                {
                    ScopedViewModels("tv-grid-$route") {
                        TvDiscoverGridEntry(route = route, onOpenTitle = {}, onDone = { grid = null })
                    }
                }
            },
    ) {
        TvDiscoverHub(
            tab = HubTab.Movies,
            state = state,
            onRetry = model::refresh,
            onOpenTitle = {},
            onOpenTile = { row, tile -> row.tileGrid(tile)?.let { grid = DiscoverGridRoute(it.kind, it.preset, tile.name) } },
            overlayOpen = grid != null,
            loadExtras = model::titleExtras,
        )
    }
}

private const val TV_MOVIES_KEY = "tv-movies"

/** An open grid survives a rotation as its route, which the app already serialises for the phone's back stack. */
private val GridRouteSaver: Saver<DiscoverGridRoute?, String> =
    Saver(
        save = { route -> route?.let { Json.encodeToString(serializer<DiscoverGridRoute>(), it) } },
        restore = { Json.decodeFromString(serializer<DiscoverGridRoute>(), it) },
    )
