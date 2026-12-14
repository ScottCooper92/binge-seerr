package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.binge.companion.sdk.paging.ListRefresh
import com.binge.designsystem.template.PagedPhase
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.toSeerrError
import com.cooper.binge.companion.seerr.ui.state.rememberPagedPhase

/**
 * The pager's count, accessor and load states, in the form the boards take; still loading while there is no
 * pager. The refresh is the phone's [rememberPagedPhase], so the two never disagree on what an empty list is.
 */
@Composable
internal fun <T : Any> LazyPagingItems<T>?.toRows(
    lastRefresh: ListRefresh?,
    keyOf: (T) -> Any,
): TvPagedRows<T> {
    if (this == null) return TvPagedRows(count = 0, at = { null }, refresh = TvLoadPhase.Loading)
    // One snapshot gives the count and the keys, so they agree with each other. A list can shrink while the grid is on screen (a title taken
    // off), and the grid's key map then asks for the keys of the list it had: the paging items' own key lookup reads the live list, which is
    // shorter, and throws. The reads are guarded against the live list for the same reason.
    val snapshot = itemSnapshotList
    return TvPagedRows(
        count = snapshot.size,
        at = { index -> if (index in 0 until itemCount) this[index] else null },
        itemKey = { index -> snapshot.getOrNull(index)?.let(keyOf) ?: "$PLACEHOLDER_KEY_PREFIX$index" },
        refresh = rememberPagedPhase(lastRefresh).tvRefresh(),
        append = loadState.appendPhase(),
    )
}

/** The key of an item not loaded yet: a string, so it is saveable, and the index's own, so it is unique and cannot meet an item's key. */
private const val PLACEHOLDER_KEY_PREFIX = "paging-placeholder-"

/**
 * A [PagedPhase] as the boards' refresh. A board shows rows whenever there are any, so an idle refresh
 * with none is the empty plate and a loading one is the loading plate.
 */
internal fun PagedPhase.tvRefresh(): TvLoadPhase =
    when (this) {
        PagedPhase.Skeleton -> TvLoadPhase.Loading
        PagedPhase.Empty -> TvLoadPhase.Idle
        is PagedPhase.Rows -> {
            val failure = refreshError
            when {
                failure != null -> failure.toFailurePhase()
                refreshing -> TvLoadPhase.Loading
                else -> TvLoadPhase.Idle
            }
        }
        is PagedPhase.Failed -> error.toFailurePhase()
    }

private fun Throwable.toFailurePhase(): TvLoadPhase =
    if (toSeerrError() == SeerrError.LocalNetworkDenied) TvLoadPhase.Denied else TvLoadPhase.Failed

internal fun CombinedLoadStates.appendPhase(): TvLoadPhase = settle(mediator?.append, append).toPhase()

/** An error from either side wins, then a load in progress. */
private fun settle(
    remote: LoadState?,
    source: LoadState,
): LoadState {
    val states = listOfNotNull(remote, source)
    return states.firstOrNull { it is LoadState.Error } ?: states.firstOrNull { it is LoadState.Loading } ?: source
}

private fun LoadState.toPhase(): TvLoadPhase =
    when (this) {
        is LoadState.Loading -> TvLoadPhase.Loading
        is LoadState.Error -> error.toFailurePhase()
        is LoadState.NotLoading -> TvLoadPhase.Idle
    }
