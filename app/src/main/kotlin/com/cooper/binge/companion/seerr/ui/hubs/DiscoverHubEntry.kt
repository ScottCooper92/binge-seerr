package com.cooper.binge.companion.seerr.ui.hubs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.sliders.HubGrid
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.discover.title.LocalOpenTitle

/**
 * A hub in the tab bar. Each tab keeps its own view model, so Movies and TV load and refresh apart. A card opens the title's page, or with
 * the flag off the hand-off [LocalOpenTitle] falls back to. A refresh also runs [onRetryAccount], so the Settings avatar a failed read left
 * out comes back with the rows.
 */
@Composable
internal fun DiscoverHubEntry(
    tab: HubTab,
    onOpenGrid: (HubGrid, String) -> Unit,
    onOpenRequests: () -> Unit,
    onRetryAccount: () -> Unit,
    /** The tab could not reach the server: the account bar's backoff reads the account again, and the tab reads again when it answers. */
    onCouldNotReach: () -> Unit,
    /** How many times the account has loaded after failing; a hub showing its failure reads again on each. */
    recoveries: Int,
) {
    val model = hiltViewModel<HubViewModel, HubViewModel.Factory>(key = tab.name, creationCallback = { it.create(tab) })
    val state by model.uiState.collectAsStateWithLifecycle()
    val openTitle = LocalOpenTitle.current
    LaunchedEffect(recoveries) { model.recovered(recoveries) }
    val unreachable = state.couldNotReachServer()
    LaunchedEffect(unreachable) { if (unreachable) onCouldNotReach() }
    DiscoverHubScreen(
        tab = tab,
        state = state,
        onRefresh = {
            model.refresh()
            onRetryAccount()
        },
        onOpenTitle = { card -> openTitle(card.kind, card.tmdbId, card.webUrl) },
        onOpenGrid = onOpenGrid,
        onOpenRequests = onOpenRequests,
    )
}

/** The tab failed because the server could not be reached; a failure the server answered, such as a 500 from one list, is the tab's own. */
internal fun DiscoverHubUiState.couldNotReachServer(): Boolean = (this as? DiscoverHubUiState.Error)?.error == SeerrError.Unreachable
