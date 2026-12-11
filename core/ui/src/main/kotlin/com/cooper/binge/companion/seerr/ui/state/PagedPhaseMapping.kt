package com.cooper.binge.companion.seerr.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import com.binge.designsystem.template.PagedPhase
import com.binge.designsystem.template.PagedRefresh

/**
 * The phase for one frame of a paged list. A list with no rows is empty only when nothing is loading on either side
 * and [cacheBehind] is false, since a refresh may have written rows the cache has not shown yet. The source's own
 * refresh counts as loading.
 */
fun pagedPhase(
    loadState: CombinedLoadStates,
    itemCount: Int,
    cacheBehind: Boolean = false,
): PagedPhase {
    val source = loadState.source.refresh
    val remote = loadState.mediator?.refresh
    val error = (remote as? LoadState.Error ?: source as? LoadState.Error)?.error
    return when {
        itemCount > 0 -> PagedPhase.Rows(refreshing = (remote ?: source) is LoadState.Loading, refreshError = error)
        error != null -> PagedPhase.Failed(error)
        remote is LoadState.Loading || source is LoadState.Loading -> PagedPhase.Skeleton
        cacheBehind -> PagedPhase.Skeleton
        else -> PagedPhase.Empty
    }
}

/**
 * Follows one list from frame to frame to work out [pagedPhase]'s `cacheBehind`. A mediator list is behind its cache
 * until a refresh has finished, then only while that refresh wrote rows none of which have shown yet. A list with
 * no mediator is never behind. A mediator list must record a [PagedRefresh] even when `initialize()` skips its first
 * refresh, or an empty cache stays on the skeleton. [phase] writes the tracker's fields during composition, so it
 * stays idempotent for a repeated frame.
 */
class PagedPhaseTracker {
    private var refresh: PagedRefresh? = null
    private var shownSinceRefresh = false

    fun phase(
        loadState: CombinedLoadStates,
        itemCount: Int,
        lastRefresh: PagedRefresh?,
    ): PagedPhase {
        if (lastRefresh != refresh) {
            refresh = lastRefresh
            shownSinceRefresh = false
        }
        if (itemCount > 0) shownSinceRefresh = true
        val cacheBehind =
            loadState.mediator != null &&
                (lastRefresh == null || lastRefresh.rowsWritten > 0 && !shownSinceRefresh)
        return pagedPhase(loadState, itemCount, cacheBehind)
    }
}

/**
 * The phase of the list on screen, from a count and load states rather than `LazyPagingItems`. [key] is the list's
 * identity; [lastRefresh] is null without a mediator (see [PagedPhaseTracker]).
 */
@Composable
fun rememberPagedPhase(
    key: Any?,
    loadState: CombinedLoadStates,
    itemCount: Int,
    lastRefresh: PagedRefresh? = null,
): PagedPhase {
    val tracker = remember(key) { PagedPhaseTracker() }
    return tracker.phase(loadState, itemCount, lastRefresh)
}

/** One paged source of a merged list: its load states, its row count and its recorded refresh. */
@Immutable
data class PagedSourceState(
    val loadState: CombinedLoadStates,
    val itemCount: Int,
    val lastRefresh: PagedRefresh? = null,
)

/**
 * The one phase for a list built from several paged sources, such as a grid merging movies and shows. Rows win over
 * every other arm, and the flags of the sources with rows are combined. With no rows anywhere a failed source makes
 * the list failed, otherwise empty. [holdUntilAllResolved] holds the list on the skeleton until every source has
 * resolved once, which the caller says through [resolved]; false shows rows as soon as any source has them.
 */
fun mergedPagedPhase(
    phases: List<PagedPhase>,
    holdUntilAllResolved: Boolean = true,
    resolved: Boolean = false,
): PagedPhase {
    val withRows = phases.filterIsInstance<PagedPhase.Rows>()
    val loading = phases.any { it == PagedPhase.Skeleton }
    val holding = holdUntilAllResolved && !resolved
    return when {
        loading && (holding || withRows.isEmpty()) -> PagedPhase.Skeleton
        withRows.isNotEmpty() ->
            PagedPhase.Rows(
                refreshing = loading || withRows.any { it.refreshing },
                refreshError = withRows.firstNotNullOfOrNull { it.refreshError },
            )
        else -> phases.filterIsInstance<PagedPhase.Failed>().firstOrNull() ?: PagedPhase.Empty
    }
}

/**
 * [rememberPagedPhase] for a list merged from several sources: each is tracked on its own, then [mergedPagedPhase]
 * combines them. Changing [key] or the number of [sources] starts every tracker and the hold afresh.
 */
@Composable
fun rememberMergedPagedPhase(
    key: Any?,
    sources: List<PagedSourceState>,
    holdUntilAllResolved: Boolean = true,
): PagedPhase {
    val trackers = remember(key, sources.size) { List(sources.size) { PagedPhaseTracker() } }
    val resolvedOnce = remember(key, sources.size) { booleanArrayOf(false) }
    val phases = sources.mapIndexed { index, source -> trackers[index].phase(source.loadState, source.itemCount, source.lastRefresh) }
    if (phases.none { it == PagedPhase.Skeleton }) resolvedOnce[0] = true
    return mergedPagedPhase(phases, holdUntilAllResolved, resolved = resolvedOnce[0])
}
