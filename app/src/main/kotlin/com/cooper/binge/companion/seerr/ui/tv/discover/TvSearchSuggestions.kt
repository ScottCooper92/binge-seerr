package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TvSearchSuggestion
import com.binge.designsystem.tv.template.TvSearchSuggestionSource
import com.cooper.binge.companion.seerr.ui.search.title.Trending

/** How many suggestions the list under the field holds. */
internal const val SUGGESTION_LIMIT = 8

/**
 * The list under the search field: the queries searched before first, then the names of what is trending. A blank [query] shows both.
 * A typed one keeps only what contains it, ignoring case, with what starts with it ahead of the rest and the history ahead of the
 * trending within each. A trending name the history already holds is shown once, as history. At most [limit] are returned.
 */
internal fun tvSearchSuggestions(
    recents: List<String>,
    trending: List<String>,
    query: String,
    limit: Int = SUGGESTION_LIMIT,
): List<TvSearchSuggestion> {
    val typed = query.trim()
    val history = recents.map { TvSearchSuggestion(it, TvSearchSuggestionSource.Recent) }
    val names = trending.map { TvSearchSuggestion(it, TvSearchSuggestionSource.Suggested) }
    val all = (history + names).distinctBy { it.text.lowercase() }
    if (typed.isEmpty()) return all.take(limit)
    val matching = all.filter { it.text.contains(typed, ignoreCase = true) }
    val (leading, inside) = matching.partition { it.text.startsWith(typed, ignoreCase = true) }
    return (leading + inside).take(limit)
}

/** The names of the trending titles, movies and then series, each once. */
internal fun Trending.names(): List<String> =
    when (this) {
        is Trending.Ready -> (movies + series).map { it.name }.distinct()
        is Trending.Loading, is Trending.Unavailable -> emptyList()
    }
