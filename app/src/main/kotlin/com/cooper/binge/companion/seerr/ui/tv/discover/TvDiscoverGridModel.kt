package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvGridResults
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.GridEmptyReason
import com.cooper.binge.companion.seerr.ui.state.toErrorKind

/** How near the end of what has loaded a cell is read before the next page is asked for. */
private const val PREFETCH_CELLS = 10

/**
 * The grid's state as the design system's results. A failed first page is a failure with Try again; a page that failed to append is
 * the stale line over the titles already loaded. [loadMore] is asked once a cell near the end is read, and not while a page is in
 * flight or after one failed, so a failing server is not asked again by every frame.
 */
internal fun DiscoverGridUiState.toTvResults(loadMore: () -> Unit): TvGridResults<HubCard> =
    when (this) {
        is DiscoverGridUiState.Loading -> TvGridResults.Loading
        is DiscoverGridUiState.Empty -> TvGridResults.Empty
        is DiscoverGridUiState.Error -> TvGridResults.Error(error.toErrorKind())
        is DiscoverGridUiState.Ready -> {
            val canLoadMore = hasMore && !appending && !appendFailed
            TvGridResults.Items(
                count = cards.size,
                key = { index -> cards[index].gridKey() },
                at = { index ->
                    if (canLoadMore && index >= cards.size - PREFETCH_CELLS) loadMore()
                    cards.getOrNull(index)
                },
                stale = appendFailed,
            )
        }
    }

/** A card's identity in the grid: a movie and a series can share a TMDB id. */
internal fun HubCard.gridKey(): String = "${kind.name}-$tmdbId"

/** Whether the empty result is the user's filters (which Clear all undoes) or the list itself. */
internal fun DiscoverGridUiState.emptyIsFiltered(): Boolean = (this as? DiscoverGridUiState.Empty)?.reason == GridEmptyReason.Filtered
