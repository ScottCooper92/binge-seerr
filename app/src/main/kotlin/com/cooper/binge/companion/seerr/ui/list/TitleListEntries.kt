package com.cooper.binge.companion.seerr.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.cooper.binge.companion.seerr.ui.NavMotionSpecs
import com.cooper.binge.companion.seerr.ui.TitleListRoute
import com.cooper.binge.companion.seerr.ui.discover.title.LocalOpenTitle
import com.cooper.binge.companion.seerr.ui.popIfTop

/** The plain list a Trending or Watchlist "See all" opens. Like the grid it covers the tab bar, and Back returns to where it came from. */
internal fun EntryProviderScope<NavKey>.titleListEntries(
    backStack: NavBackStack<NavKey>,
    motion: NavMotionSpecs,
) {
    entry<TitleListRoute>(metadata = motion.detail) { route -> TitleListEntry(route, onBack = { backStack.popIfTop(route) }) }
}

/** A card opens the title's page, or with the flag off the hand-off [LocalOpenTitle] falls back to. */
@Composable
internal fun TitleListEntry(
    route: TitleListRoute,
    onBack: (() -> Unit)?,
) {
    val model =
        hiltViewModel<TitleListViewModel, TitleListViewModel.Factory>(
            key = route.toString(),
            creationCallback = { it.create(route.list, route.kind) },
        )
    val state by model.uiState.collectAsStateWithLifecycle()
    val openTitle = LocalOpenTitle.current
    TitleListScreen(
        list = route.list,
        title = route.title,
        state = state,
        events = model.events,
        actions =
            TitleListActions(
                onBack = onBack,
                onChoose = model::onChoose,
                onRetry = model::onRetry,
                onLoadMore = model::onLoadMore,
                onOpenTitle = { card -> openTitle(card.kind, card.tmdbId, card.webUrl) },
                onRemove = model::onRemove,
                onVisitEnded = model::onVisitEnded,
            ),
    )
}
