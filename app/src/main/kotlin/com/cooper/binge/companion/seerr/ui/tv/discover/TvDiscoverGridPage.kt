package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import com.binge.designsystem.tv.component.TvPosterCell
import com.binge.designsystem.tv.focus.TvOverlayArrivalFocusEffect
import com.binge.designsystem.tv.template.TvFilterGridCopy
import com.binge.designsystem.tv.template.TvFilterGridPage
import com.binge.designsystem.tv.template.TvFilterPaneCopy
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.labelRes
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** What the grid page does with what the user does; the entry wires each to the view model. */
internal class TvDiscoverGridActions(
    val onApply: (DiscoverSort, DiscoverFilters) -> Unit,
    val onClearAll: () -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onOpenTitle: (HubCard) -> Unit,
)

/**
 * The "see all" grid on television: the design system's filter page, the pane of the order, genres and language beside the server's
 * filterable poster grid. Every pick applies at once and the grid starts again from its first page. The page claims first focus
 * for itself when it opens, since it is an overlay entry and not entered through the shell, and it draws a background, since the
 * filter page draws none of its own. The overlay surface is opaque too; the hub is composed beneath only during the fade. [defaultSort] is what Clear returns
 * the order to.
 */
@Composable
internal fun TvDiscoverGridPage(
    kind: TitleKind,
    state: DiscoverGridUiState,
    defaultSort: DiscoverSort,
    actions: TvDiscoverGridActions,
    modifier: Modifier = Modifier,
) {
    val controls = state.controls
    val sort = controls.sort ?: defaultSort
    val resources = LocalResources.current
    val labels =
        GridCategoryLabels(
            sort = stringResource(DiscoverR.string.grid_filters_sort),
            genre = stringResource(DiscoverR.string.grid_filter_genres),
            language = stringResource(DiscoverR.string.grid_filter_language),
            sortName = { resources.getString(it.labelRes()) },
        )
    val results = state.toTvResults(actions.onLoadMore)
    val entry = remember { FocusRequester() }
    TvOverlayArrivalFocusEffect(entry)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .focusRequester(entry)
                .focusGroup(),
    ) {
        TvFilterGridPage(
            categories = gridCategories(kind, controls.sort, controls.filters, controls.vocabulary, labels),
            paneCopy = paneCopy(),
            gridCopy =
                TvFilterGridCopy(
                    empty =
                        stringResource(
                            if (state.emptyIsFiltered()) DiscoverR.string.grid_empty_message else DiscoverR.string.grid_empty_plain_message,
                        ),
                    stale = stringResource(R.string.tv_grid_stale),
                    retry = stringResource(UiR.string.action_try_again),
                ),
            filterCount = controls.added.addedCount(),
            results = results,
            cell = { _, card -> card.toCell(actions.onOpenTitle) },
            listKey = controls.filters to sort,
            onClearAll = actions.onClearAll,
            onToggle = { category, value ->
                val (nextSort, nextFilters) = toggled(category, value, sort, controls.filters, kind)
                actions.onApply(nextSort, nextFilters)
            },
            onClearCategory = { category ->
                val (nextSort, nextFilters) = clearedCategory(category, sort, controls.filters, defaultSort, controls.added)
                actions.onApply(nextSort, nextFilters)
            },
            onRetry = actions.onRetry,
            loadingShell = state is DiscoverGridUiState.Loading && controls.vocabulary.genres.isEmpty() && controls.sort == null,
        )
    }
}

/** A title as the grid's poster: its art and name, and OK opens it. */
private fun HubCard.toCell(onOpen: (HubCard) -> Unit): TvPosterCell =
    TvPosterCell(imageUrl = artworkUrl, title = name, onClick = { onOpen(this) })

@Composable
private fun paneCopy(): TvFilterPaneCopy {
    val noFilters = stringResource(R.string.tv_grid_no_filters)
    val noneSelected = stringResource(R.string.tv_grid_none_selected)
    val clear = stringResource(DiscoverR.string.grid_filters_clear)
    val any = stringResource(DiscoverR.string.grid_filter_any)
    val excluded = stringResource(R.string.tv_grid_excluded)
    val minimum = stringResource(R.string.tv_grid_minimum)
    val maximum = stringResource(R.string.tv_grid_maximum)
    val resources = LocalResources.current
    val filterCounts = { count: Int -> resources.getQuantityString(R.plurals.tv_grid_filter_count, count, count) }
    val selectedCounts = { count: Int -> resources.getQuantityString(R.plurals.tv_grid_selected_count, count, count) }
    return remember(resources, noFilters, noneSelected, clear, any, excluded, minimum, maximum) {
        TvFilterPaneCopy(noFilters, filterCounts, noneSelected, selectedCounts, clear, any, excluded, minimum, maximum)
    }
}
