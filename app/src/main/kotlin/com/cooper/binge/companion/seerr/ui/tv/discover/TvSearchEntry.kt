package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchEvent
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchViewModel

/**
 * The Search tab: the phone Search's view model, on its own instance so the two keep their own query. A title's page is not on
 * television for a person or a collection, so a result of those kinds does nothing. A movie or a series opens through
 * [onOpenTitle], the entry the hub cards use. #2903 moves that onto Navigation 3 routes, which changes the host's callback
 * and not this page.
 */
@Composable
internal fun TvSearchEntry(onOpenTitle: (TvTitleRef) -> Unit) {
    val model = hiltViewModel<TitleSearchViewModel>(key = TV_SEARCH_KEY)
    val state by model.uiState.collectAsStateWithLifecycle()
    val open by rememberUpdatedState(onOpenTitle)
    LaunchedEffect(model) {
        model.events.collect { event ->
            if (event is TitleSearchEvent.Open && event.card.kind.hasTitlePage()) {
                open(TvTitleRef(event.card.kind, event.card.tmdbId))
            }
        }
    }
    TvTitleSearch(
        state = state,
        actions =
            TvTitleSearchActions(
                onQueryChange = model::onQueryChange,
                onSubmit = model::onSubmit,
                onRecent = model::onRecent,
                onRetry = model::onRetry,
                onLoadMore = model::onLoadMore,
                onOpenTitle = model::onOpenTitle,
            ),
    )
}

private const val TV_SEARCH_KEY = "tv-search"

private fun TitleKind.hasTitlePage() = this == TitleKind.Movie || this == TitleKind.Series
