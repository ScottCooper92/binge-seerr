package com.cooper.binge.companion.seerr.ui.state

import androidx.compose.runtime.Composable
import androidx.paging.compose.LazyPagingItems
import com.binge.companion.sdk.paging.ListRefresh
import com.binge.designsystem.template.PagedPhase
import com.binge.designsystem.template.PagedRefresh

/**
 * The phase of the list on screen, by the rules in `PagedPhaseMapping.kt`. [lastRefresh] is the latest finished
 * refresh of this list from its view model; a list without a mediator passes null.
 */
@Composable
fun LazyPagingItems<*>.rememberPagedPhase(lastRefresh: ListRefresh?): PagedPhase =
    rememberPagedPhase(key = this, loadState = loadState, itemCount = itemCount, lastRefresh = lastRefresh?.toPagedRefresh())

/** This app's record of a refresh, as the phase reads it. */
fun ListRefresh.toPagedRefresh(): PagedRefresh = PagedRefresh(rowsWritten = rowsWritten, sequence = sequence)
