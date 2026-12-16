package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.template.TvSearchCell
import com.binge.designsystem.tv.template.TvSearchPage
import com.binge.designsystem.tv.template.TvSearchSeededFocus
import com.binge.designsystem.tv.template.TvSearchState
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.toTmdbPosterUrl
import com.cooper.binge.companion.seerr.ui.search.title.SearchType
import com.cooper.binge.companion.seerr.ui.search.title.TitleSearchUiState
import com.cooper.binge.companion.seerr.ui.search.title.Trending
import com.cooper.binge.companion.seerr.ui.search.title.resultKey
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.titleRes
import com.cooper.binge.companion.seerr.ui.state.toErrorKind
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** What the television Search tab asks of its host: the phone Search's own actions, less what a television has no control for. */
internal class TvTitleSearchActions(
    val onQueryChange: (String) -> Unit,
    val onSubmit: () -> Unit,
    val onRecent: (String) -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onOpenTitle: (TitleResult) -> Unit,
)

/** How close to the end of the loaded results a focused cell asks for the next page. */
private const val LOAD_MORE_WITHIN = 6

/**
 * The Search tab: the design system's search page over the phone Search's state. Idle shows the trending titles as the grid; a query
 * shows the movies, series and people it found. The list under the field is the recent searches and the trending names in every state,
 * narrowed by what is typed ([tvSearchSuggestions]). A result is a poster and its kind and year.
 * A next page is asked for when focus gets within [LOAD_MORE_WITHIN] cells of the last one loaded, so it needs no timer.
 */
@Composable
internal fun TvTitleSearch(
    state: TitleSearchUiState,
    actions: TvTitleSearchActions,
    modifier: Modifier = Modifier,
    seededFocus: TvSearchSeededFocus = TvSearchSeededFocus(),
) {
    val results = state.titles()
    val cells = results.map { it.toCell(actions.onOpenTitle) }
    val more = (state as? TitleSearchUiState.Ready)?.takeIf { it.hasMore && !it.appending }
    TvSearchPage(
        query = state.text,
        queryRevision = 0,
        placeholder = stringResource(DiscoverR.string.title_search_placeholder),
        onQueryChange = actions.onQueryChange,
        onSubmit = actions.onSubmit,
        suggestions =
            remember(state.recents, state.trending, state.text) {
                tvSearchSuggestions(state.recents, state.trending.names(), state.text)
            },
        onSuggestionSelected = actions.onRecent,
        state = state.toTvState(actions.onRetry),
        cells = cells,
        modifier = modifier,
        seededFocus = seededFocus,
        onCellFocused = { key, _ ->
            val index = cells.indexOfFirst { it.key == key }
            if (more != null && index >= cells.size - LOAD_MORE_WITHIN) actions.onLoadMore()
        },
    )
}

/** The titles the grid draws: the trending ones before a query, then what the query found. */
private fun TitleSearchUiState.titles(): List<TitleResult> =
    when (this) {
        is TitleSearchUiState.Idle -> (trending as? Trending.Ready)?.let { it.movies + it.series }.orEmpty()
        is TitleSearchUiState.Ready -> pool.filter(SearchType.All::keeps)
        is TitleSearchUiState.NoResults -> emptyList()
        is TitleSearchUiState.Loading, is TitleSearchUiState.Error -> emptyList()
    }

@Composable
private fun TitleSearchUiState.toTvState(onRetry: () -> Unit): TvSearchState =
    when (this) {
        is TitleSearchUiState.Idle -> if (trending is Trending.Loading) TvSearchState.LoadingIdle else TvSearchState.Idle
        is TitleSearchUiState.Loading -> TvSearchState.LoadingResults
        is TitleSearchUiState.Ready -> TvSearchState.Results(query ?: text)
        is TitleSearchUiState.NoResults ->
            TvSearchState.Empty(
                query = query,
                headline = stringResource(DiscoverR.string.title_search_none_title, query),
                body = stringResource(DiscoverR.string.title_search_none_message),
            )
        is TitleSearchUiState.Error ->
            TvSearchState.Failed(
                kind = error.toErrorKind(),
                onRetry = onRetry,
                title = stringResource(error.titleRes()),
                message = stringResource(error.messageRes()),
            )
    }

@Composable
private fun TitleResult.toCell(onOpen: (TitleResult) -> Unit): TvSearchCell {
    val kindLabel = stringResource(kind.labelRes())
    return TvSearchCell(
        key = resultKey(),
        imageUrl = artworkPath?.toTmdbPosterUrl(),
        title = name,
        onClick = { onOpen(this) },
        subtitle = year?.let { stringResource(DiscoverR.string.title_search_kind_year, kindLabel, it) } ?: kindLabel,
        rating = cellRating(),
    )
}

/** The rating the cell's badge shows: the title's own, and none for a title or a person that has none, which draws no badge. */
internal fun TitleResult.cellRating(): Float? = rating?.toFloat()

private fun TitleKind.labelRes(): Int =
    when (this) {
        TitleKind.Movie -> DiscoverR.string.title_kind_movie
        TitleKind.Series -> DiscoverR.string.title_kind_series
        TitleKind.Person -> DiscoverR.string.title_kind_person
        TitleKind.Collection -> DiscoverR.string.title_kind_collection
    }
