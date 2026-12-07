package com.cooper.binge.companion.seerr.ui.search.title

import com.cooper.binge.companion.seerr.discover.StudioResult
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.seerr.SeerrError

/** The title search tab. [text] is what the field holds, which runs ahead of the query being searched. */
sealed interface TitleSearchUiState {
    val text: String

    /** The queries searched before, newest first, in every state: the television keeps its suggestions up while a query is typed. */
    val recents: List<String>

    /** What is trending, in every state, for the same reason. */
    val trending: Trending

    /** Nothing searched yet, or too little typed: the queries searched before, newest first, and what is trending. */
    data class Idle(
        override val text: String,
        override val recents: List<String>,
        override val trending: Trending = Trending.Loading,
    ) : TitleSearchUiState

    data class Loading(
        override val text: String,
        override val recents: List<String> = emptyList(),
        override val trending: Trending = Trending.Loading,
    ) : TitleSearchUiState

    data class Ready(
        override val text: String,
        val results: List<TitleResult>,
        /** The studios the search found, drawn on the Studios chip; empty where it found none. */
        val studios: List<StudioResult> = emptyList(),
        /** How many results have loaded in all, whatever type is chosen: it grows with every page, which [results] may not. */
        val loaded: Int,
        val type: SearchType,
        val counts: Map<SearchType, Int>,
        val genreNames: Map<Int, String>,
        val hasMore: Boolean,
        val appending: Boolean,
        val appendFailed: Boolean,
        /** Whether the server has the company search; the Studios chip is left out where it has not. */
        val hasStudios: Boolean = true,
        /** The query these results answer, which lags [text] while a newer one is typed and still loading. */
        val query: String? = null,
        /** Every title the search found, whatever [type] is chosen: each page of the pager lists its own type from this, not from [results]. */
        val pool: List<TitleResult> = results,
        override val recents: List<String> = emptyList(),
        override val trending: Trending = Trending.Loading,
    ) : TitleSearchUiState

    /**
     * The query found nothing. [type] is the chip still chosen, so the row of chips stays, each at zero. [browseAll] is whether
     * the server can filter the grid the Browse all row opens, as the hub asks.
     */
    data class NoResults(
        override val text: String,
        val query: String,
        val type: SearchType,
        val browseAll: Boolean = true,
        val hasStudios: Boolean = true,
        override val recents: List<String> = emptyList(),
        override val trending: Trending = Trending.Loading,
    ) : TitleSearchUiState

    data class Error(
        override val text: String,
        val error: SeerrError,
        override val recents: List<String> = emptyList(),
        override val trending: Trending = Trending.Loading,
    ) : TitleSearchUiState
}

/** The two trending rails under the recents. A failure leaves them out, as they are not what the user came for. */
sealed interface Trending {
    data object Loading : Trending

    data class Ready(
        val movies: List<TitleResult>,
        val series: List<TitleResult>,
    ) : Trending

    data object Unavailable : Trending
}
