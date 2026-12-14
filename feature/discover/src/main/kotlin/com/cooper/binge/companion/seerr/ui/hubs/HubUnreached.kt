package com.cooper.binge.companion.seerr.ui.hubs

import com.cooper.binge.companion.seerr.discover.sliders.HubRow
import com.cooper.binge.companion.seerr.seerr.SeerrError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * The rows of a hub whose last read failed because the server could not be reached. The loader leaves a failed row out and fails the hub only
 * when every row failed, so a hub with some rows would not otherwise know it is incomplete. A row is forgotten when it loads, comes back
 * empty or fails for any other reason, and when it is no longer wanted; only [SeerrError.Unreachable] counts.
 */
internal class HubUnreached {
    private val down = MutableStateFlow<Set<HubRow>>(emptySet())
    val rows: StateFlow<Set<HubRow>> = down

    fun record(
        row: HubRow,
        error: SeerrError?,
    ) {
        down.update { if (error == SeerrError.Unreachable) it + row else it - row }
    }

    fun keep(wanted: List<HubRow>) {
        down.update { held -> held.filterTo(HashSet()) { it in wanted } }
    }
}

/** A row that never asks the server: the fixed studios and networks always load, so they say nothing of whether it can be reached. */
internal fun HubRow.needsNoServer(): Boolean = this is HubRow.Studios || this is HubRow.Networks

/**
 * A hub that is Ready may still be missing what the server did not answer. If every row that loaded needs no server and the rest failed
 * as unreachable, it is the same hub as if every row had failed: the failure page. If some server rows loaded and others, or the hero,
 * failed as unreachable, it keeps what loaded and says [DiscoverHubUiState.Ready.unreachable], so the next recovery reads it again. Nothing
 * is said while rows are still loading, because a row that is still on its way may yet answer.
 */
internal fun DiscoverHubUiState.withReach(
    rows: Set<HubRow>,
    heroDown: Boolean,
): DiscoverHubUiState {
    if (this !is DiscoverHubUiState.Ready || pending > 0) return this
    return when {
        rows.isNotEmpty() && this.rows.all { it.row.needsNoServer() } -> DiscoverHubUiState.Error(SeerrError.Unreachable)
        rows.isNotEmpty() || heroDown -> copy(unreachable = true)
        else -> this
    }
}

/** The tab failed because the server could not be reached, or is showing what loaded while the rest could not be. */
fun DiscoverHubUiState.couldNotReachServer(): Boolean =
    (this as? DiscoverHubUiState.Error)?.error == SeerrError.Unreachable || (this as? DiscoverHubUiState.Ready)?.unreachable == true
