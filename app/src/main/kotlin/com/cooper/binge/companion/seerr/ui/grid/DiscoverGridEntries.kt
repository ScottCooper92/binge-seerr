package com.cooper.binge.companion.seerr.ui.grid

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.NavMotionSpecs
import com.cooper.binge.companion.seerr.ui.discover.title.LocalOpenTitle
import com.cooper.binge.companion.seerr.ui.popIfTop
import com.cooper.binge.companion.seerr.ui.replaceTop
import com.cooper.binge.companion.seerr.ui.shell.SeerrTab
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The grid a "see all" opens. It has no pane metadata: it covers the tab bar, and Back returns to the hub it came from. */
internal fun EntryProviderScope<NavKey>.discoverGridEntries(
    backStack: NavBackStack<NavKey>,
    motion: NavMotionSpecs,
    tabStack: NavBackStack<NavKey>? = null,
) {
    entry<DiscoverGridRoute>(metadata = motion.detail) { route ->
        if (route.fromTab && tabStack != null) {
            // The copy a fold pushed: the tab's own grid, so it reads the tab's state and Back pops only this entry.
            DiscoverTabEntry(tabStack, onBack = { backStack.popIfTop(route) }, reselectKey = null)
        } else {
            DiscoverGridEntry(route, onBack = {
                backStack.popIfTop(route)
            }, backStack = backStack)
        }
    }
}

/** A card opens the title's page, or with the flag off the hand-off [LocalOpenTitle] falls back to. */
@Composable
internal fun DiscoverGridEntry(
    route: DiscoverGridRoute,
    onBack: (() -> Unit)?,
    backStack: NavBackStack<NavKey>,
    title: String? = route.title,
    reselectKey: Any? = null,
    modelKey: String = route.toString(),
    onQueryChanged: ((DiscoverFilters, DiscoverSort) -> Unit)? = null,
    onKindSwitched: () -> Unit = {},
    modelOwner: ViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current),
    gridState: LazyGridState? = null,
    filtersOpen: MutableState<Boolean>? = null,
) {
    val tomorrow = remember { LocalDate.now().plusDays(1).toString() }
    val model =
        hiltViewModel<DiscoverGridViewModel, DiscoverGridViewModel.Factory>(
            viewModelStoreOwner = modelOwner,
            key = modelKey,
            creationCallback = {
                it.create(route.kind, route.preset, route.title, tomorrow, route.filters, route.sort, route.keywordNames)
            },
        )
    val state by model.uiState.collectAsStateWithLifecycle()
    val controls = state.controls
    LaunchedEffect(controls.filters, controls.sort) {
        val sort = controls.sort
        if (sort != null) onQueryChanged?.invoke(controls.filters, sort)
    }
    val openTitle by rememberUpdatedState(LocalOpenTitle.current)
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is DiscoverGridEvent.Open -> openTitle(event.card.kind, event.card.tmdbId, event.card.webUrl)
            }
        }
    }
    DiscoverGridScreen(
        kind = route.kind,
        title = title,
        reselectKey = reselectKey,
        gridState = gridState,
        filtersOpen = filtersOpen ?: rememberSaveable { mutableStateOf(false) },
        state = state,
        actions =
            DiscoverGridActions(
                onBack = onBack,
                onClearFilter = model::onClearFilter,
                onClearGroup = model::onClearGroup,
                onRetry = model::onRetry,
                onLoadMore = model::onLoadMore,
                onOpenTitle = model::onOpenTitle,
                onApply = model::onApply,
                onSwitchKind = { kind, sort, filters ->
                    onKindSwitched()
                    backStack.replaceTop(route, route.carriedTo(kind, sort, filters, controls.vocabulary.keywordNames))
                },
                loads = FilterLoads(model::onProvidersNeeded, model::onKeywordQuery, model::onKeywordsNeeded, model::onFilterSheetOpened),
                onResetFilters = model::onResetFilters,
                onVisitEnded = model::onVisitEnded,
            ),
    )
}

/**
 * The Discover tab's grid, at the tab's root with no Back arrow, or as the copy a fold pushes above the shell with one ([onBack]).
 * The tab's stack holds the one route, and the Content choice in the filter sheet reopens it as the other kind in place, so the tab
 * picks Movies or TV shows as Binge's does. The route is kept in step with the order and filters chosen, wherever the grid is
 * shown, so a process that is killed reopens it as left. The grid's view model, and where it is scrolled, are [DiscoverTabState]'s
 * and the host's: the tab and the copy are one state, and a fold keeps the first visible cell where the column count differs.
 */
@Composable
internal fun DiscoverTabEntry(
    stack: NavBackStack<NavKey>,
    onBack: (() -> Unit)? = null,
    reselectKey: Any? = SeerrTab.Discover,
) {
    val route = stack.lastOrNull() as? DiscoverGridRoute ?: return
    val tab = LocalDiscoverTabState.current
    // Each place builds its own scroll state at the cell the other left: the column count is the window's, and a pixel offset in one
    // count is another cell in the next, so the offset is kept only where the count is the same. A grid with no cells reports nothing,
    // so a skeleton's zero does not replace the place.
    LaunchedEffect(tab) { snapshotFlow { tab.filtersOpen.value }.collect { tab.rememberFiltersOpen(it) } }
    val gridState = remember(tab.modelKey) { LazyGridState(tab.place.index, 0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(gridState) {
        val laidOut = snapshotFlow { gridState.currentPlace() }.filterNotNull().first()
        if (laidOut.columns == tab.place.columns && tab.place.offset > 0) gridState.scrollToItem(tab.place.index, tab.place.offset)
        snapshotFlow { gridState.currentPlace() }.filterNotNull().collect { tab.remember(it) }
    }
    DiscoverGridEntry(
        route,
        onBack = onBack,
        backStack = stack,
        title = null,
        reselectKey = reselectKey,
        modelKey = tab.modelKey,
        onKindSwitched = tab::kindSwitched,
        onQueryChanged = { filters, sort ->
            val current = stack.lastOrNull() as? DiscoverGridRoute
            if (current != null && (current.filters != filters || current.sort != sort)) {
                stack.replaceTop(current, current.copy(filters = filters, sort = sort))
            }
            // A new order or filter is a new list: it starts at the top, in either place. A fold only moves the same query.
            if (tab.queryChangedTo("$filters|$sort")) {
                tab.remember(GridPlace(0, 0, 0))
                scope.launch { gridState.scrollToItem(0) }
            }
        },
        modelOwner = LocalDiscoverTabModelOwner.current,
        gridState = gridState,
        filtersOpen = tab.filtersOpen,
    )
}

private fun LazyGridState.currentPlace(): GridPlace? =
    layoutInfo.takeIf { it.totalItemsCount > 0 }?.let { info ->
        GridPlace(firstVisibleItemIndex, firstVisibleItemScrollOffset, (info.visibleItemsInfo.maxOfOrNull { it.column } ?: 0) + 1)
    }
