package com.cooper.binge.companion.seerr.ui.list

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.component.BingeActionSheet
import com.binge.designsystem.component.OverflowItem
import com.binge.designsystem.template.GridChipRow
import com.binge.designsystem.template.GridChoiceChip
import com.binge.designsystem.template.GridItem
import com.binge.designsystem.template.PagedGridCallbacks
import com.binge.designsystem.template.PagedGridScreen
import com.binge.designsystem.template.PagedGridState
import com.cooper.binge.companion.seerr.discover.list.TitleListKind
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.feature.discover.R
import com.cooper.binge.companion.seerr.ui.discover.title.cardStatus
import com.cooper.binge.companion.seerr.ui.grid.gridKey
import com.cooper.binge.companion.seerr.ui.state.rememberErrorReporter
import com.cooper.binge.companion.seerr.ui.state.toErrorKind
import kotlinx.coroutines.flow.Flow

/** What the screen does with what the user does; the entry wires each to the view model. */
class TitleListActions(
    val onBack: (() -> Unit)?,
    val onChoose: (ListChoice) -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onOpenTitle: (HubCard) -> Unit,
    val onRemove: (HubCard) -> Unit,
    val onVisitEnded: (deepestIndex: Int?) -> Unit = {},
)

/**
 * Trending or a watchlist as a plain list: the design system's paged grid with its one row of choices and no filter pill. On a
 * watchlist a title opens a small sheet to view it or take it off the list; on trending a title opens at once. [title] is the row's
 * name, else the list's own.
 */
@Composable
fun TitleListScreen(
    list: TitleListKind,
    title: String?,
    state: TitleListUiState,
    events: Flow<TitleListEvent>,
    actions: TitleListActions,
    firstVisibleIndex: Int = 0,
    gridState: LazyGridState? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val reporter = rememberErrorReporter(snackbarHostState)
    var acting by remember { mutableStateOf<HubCard?>(null) }
    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is TitleListEvent.RemoveFailed -> reporter.report(event.error)
            }
        }
    }
    val cards = (state as? TitleListUiState.Ready)?.cards.orEmpty()
    val onTap = { card: HubCard -> if (list == TitleListKind.Watchlist) acting = card else actions.onOpenTitle(card) }
    PagedGridScreen(
        title = title ?: stringResource(if (list == TitleListKind.Watchlist) R.string.hubs_row_watchlist else R.string.hubs_row_trending),
        state = state.toPagedGridState(list),
        callbacks =
            PagedGridCallbacks(
                onOpenItem = { key -> cards.firstOrNull { it.gridKey() == key }?.let(onTap) },
                onLoadMore = actions.onLoadMore,
                onRetry = actions.onRetry,
                onBack = actions.onBack,
                onSelectChip = { key -> ListChoice.entries.firstOrNull { it.name == key }?.let(actions.onChoose) },
            ),
        snackbarHostState = snackbarHostState,
        chipRow = state.choices.toChipRow(),
        firstVisibleIndex = firstVisibleIndex,
        gridState = gridState,
        onVisitEnded = actions.onVisitEnded,
        loadingLabel = stringResource(R.string.grid_loading),
        moreFailedLabel = stringResource(R.string.grid_more_failed),
    )
    acting?.let { card ->
        BingeActionSheet(
            onDismissRequest = { acting = null },
            items =
                listOf(
                    OverflowItem(
                        stringResource(R.string.list_action_view),
                        Icons.Filled.Info,
                        onClick = { actions.onOpenTitle(card) },
                    ),
                    OverflowItem(
                        stringResource(R.string.title_page_watchlist_remove),
                        Icons.Filled.BookmarkRemove,
                        onClick = { actions.onRemove(card) },
                        destructive = true,
                    ),
                ),
        )
    }
}

@Composable
private fun TitleListUiState.toPagedGridState(list: TitleListKind): PagedGridState =
    when (this) {
        is TitleListUiState.Loading -> PagedGridState.Loading
        is TitleListUiState.Ready ->
            PagedGridState.Ready(
                items = cards.map { it.toGridItem() },
                hasMore = hasMore,
                appending = appending,
                appendFailed = appendFailed,
            )
        is TitleListUiState.Empty ->
            if (list == TitleListKind.Watchlist) {
                PagedGridState.Empty(
                    title = stringResource(R.string.grid_empty_watchlist_title),
                    message = stringResource(R.string.grid_empty_watchlist_message),
                    icon = Icons.Filled.BookmarkBorder,
                )
            } else {
                PagedGridState.Empty(
                    title = stringResource(R.string.grid_empty_title),
                    message = stringResource(R.string.grid_empty_plain_message),
                    icon = Icons.Filled.SearchOff,
                )
            }
        is TitleListUiState.Error -> PagedGridState.Failed(kind = error.toErrorKind())
    }

@Composable
private fun HubCard.toGridItem(): GridItem =
    GridItem(
        key = gridKey(),
        posterUrl = artworkUrl,
        title = name,
        rating = rating,
        status = availability.cardStatus(LocalResources.current),
    )

/** The choices as the design system's one row of chips, or null where there are none to offer. */
@Composable
private fun ListChoices.toChipRow(): GridChipRow? =
    options.takeIf { it.isNotEmpty() }?.let { shown ->
        GridChipRow(shown.map { GridChoiceChip(it.name, stringResource(it.labelRes())) }, selectedKey = selected?.name)
    }

private fun ListChoice.labelRes(): Int =
    when (this) {
        ListChoice.Today -> R.string.list_choice_today
        ListChoice.ThisWeek -> R.string.list_choice_week
        ListChoice.All -> R.string.list_choice_all
        ListChoice.Movies -> R.string.hubs_title_movies
        ListChoice.Shows -> R.string.hubs_title_tv
    }
