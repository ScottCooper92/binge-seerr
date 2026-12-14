package com.cooper.binge.companion.seerr.ui.issues

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.binge.designsystem.component.BingeBarIconAction
import com.binge.designsystem.component.FilterChipItem
import com.binge.designsystem.template.FilteredListScreen
import com.binge.designsystem.template.ScreenBar
import com.cooper.binge.companion.seerr.feature.admin.R
import com.cooper.binge.companion.seerr.ui.state.ErrorScreen
import com.cooper.binge.companion.seerr.ui.state.LoadingScreen
import com.cooper.binge.companion.seerr.ui.state.SortSheet
import kotlinx.coroutines.flow.Flow

class IssuesActions(
    val onBack: () -> Unit,
    val onFilterChange: (IssueFilter) -> Unit,
    val onSortChange: (IssueSort) -> Unit,
    val onOpen: (IssueItem) -> Unit,
    val onRetryLoad: () -> Unit,
    /** A pull refreshed a list, so the chips re-read their counts. */
    val onRefreshCounts: () -> Unit,
)

/**
 * The issues browser: a page of cached, paged rows per filter, swiped between or picked from chips carrying
 * the server's totals. The ViewModel owns the selected filter; a chip's index is its filter's ordinal.
 *
 * @param showBack false when the hub is showing beside this pane, where a back arrow to it is redundant.
 * @param pullState a still frame's resting pull for every page; null gives each page M3's own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssuesScreen(
    state: IssuesUiState,
    issuesFor: (IssueFilter) -> Flow<PagingData<IssueItem>>,
    actions: IssuesActions,
    showBack: Boolean = true,
    pullState: PullToRefreshState? = null,
    /** True at most once per list version per filter: a list stale after a status change refreshes once it is selected, keeping its rows. */
    shouldRefresh: (IssueFilter, Int) -> Boolean = { _, _ -> false },
) {
    var showSort by rememberSaveable { mutableStateOf(false) }
    val ready = state as? IssuesUiState.Ready
    FilteredListScreen(
        bar = ScreenBar.Small,
        title = stringResource(R.string.hub_section_issues),
        onBack = actions.onBack.takeIf { showBack },
        // The console keeps its single-line bar and an opaque header; the default is the gallery's transparent collapsing bar.
        headerBackground = MaterialTheme.colorScheme.background,
        scrimFraction = 0f,
        filters =
            ready
                ?.let { loaded ->
                    IssueFilter.entries.map { FilterChipItem(label = stringResource(it.labelRes()), count = loaded.counts?.countFor(it)) }
                }.orEmpty(),
        selectedFilter = ready?.filter?.ordinal ?: 0,
        onFilterChange = { actions.onFilterChange(IssueFilter.entries[it]) },
        ready = ready != null,
        actions = { glassBackgroundAlpha ->
            if (ready != null) {
                BingeBarIconAction(
                    Icons.Filled.SwapVert,
                    stringResource(R.string.requests_sort_cd),
                    { showSort = true },
                    glassBackgroundAlpha = glassBackgroundAlpha,
                )
            }
        },
        notReady = { padding ->
            when (state) {
                is IssuesUiState.Error ->
                    ErrorScreen(error = state.error, modifier = Modifier.padding(padding), onRetry = actions.onRetryLoad)
                else -> LoadingScreen(Modifier.fillMaxSize().padding(padding))
            }
        },
    ) { page, contentPadding ->
        // Its own filter, never the selected one: the pager composes a page while it is swiped into view,
        // and keeps the pages either side of the selected one composed.
        val filter = IssueFilter.entries[page]
        ready?.let { loaded ->
            val lazyItems = issuesFor(filter).collectAsLazyPagingItems()
            val selected = filter == loaded.filter
            LaunchedEffect(loaded.listVersion, selected) {
                if (selected && shouldRefresh(filter, loaded.listVersion)) lazyItems.refresh()
            }
            IssuesBody(
                filter = filter,
                lazyItems = lazyItems,
                lastRefresh = loaded.refreshes[filter],
                now = loaded.now,
                onOpen = actions.onOpen,
                onPull = actions.onRefreshCounts,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                pullState = pullState,
            )
        }
    }
    if (showSort && ready != null) {
        SortSheet(
            choices = IssueSort.entries,
            selected = ready.sort,
            label = { stringResource(it.labelRes()) },
            icon = { it.icon() },
            onSelect = actions.onSortChange,
            onDismiss = { showSort = false },
        )
    }
}
