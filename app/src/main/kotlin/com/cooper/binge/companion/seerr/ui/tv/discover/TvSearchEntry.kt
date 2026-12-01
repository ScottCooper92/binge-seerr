package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchEvent
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchViewModel

/**
 * The Search tab: the phone Search's view model, on its own instance so the two keep their own query. A movie or a series opens through
 * [onOpen], which the overlay stack answers: a person has a page of their own. A collection has no page on television,
 * so its result does nothing.
 */
@Composable
internal fun TvSearchEntry(onOpen: (NavKey) -> Unit) {
    val model = hiltViewModel<TitleSearchViewModel>(key = TV_SEARCH_KEY)
    val state by model.uiState.collectAsStateWithLifecycle()
    val open by rememberUpdatedState(onOpen)
    LaunchedEffect(model) {
        model.events.collect { event ->
            if (event is TitleSearchEvent.Open) {
                val card = event.card
                card.kind.tvPage(card.tmdbId)?.let { open(it) }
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
