package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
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
    return TvPagedRows(
        count = itemCount,
        at = { index -> this[index] },
        itemKey = itemKey(keyOf),
        refresh = rememberPagedPhase(lastRefresh).tvRefresh(),
        append = loadState.appendPhase(),
    )
}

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

/**
 * The refresh of a list whose view model keeps no record of its own: once the mediator's refresh has finished and nothing is in the list,
 * the server answered with no rows. Without it a mediator list with no rows reads as still behind its cache, and an account with no
 * requests never leaves the loading page (#3028). A list with rows, or one still refreshing or failed, has no such answer.
 */
internal fun LazyPagingItems<*>.settledRefresh(): ListRefresh? =
    ListRefresh(rowsWritten = 0, sequence = 0).takeIf {
        itemCount == 0 && loadState.mediator?.refresh is LoadState.NotLoading && loadState.refresh is LoadState.NotLoading
    }
