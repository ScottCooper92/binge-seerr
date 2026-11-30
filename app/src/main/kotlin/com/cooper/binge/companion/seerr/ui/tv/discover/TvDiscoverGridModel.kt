package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.component.IncludeExcludeState
import com.binge.designsystem.tv.component.TvFilterCategory
import com.binge.designsystem.tv.component.TvFilterValue
import com.binge.designsystem.tv.component.chosenIf
import com.binge.designsystem.tv.template.TvGridResults
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.sliders.HubCard
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.GridEmptyReason
import com.cooper.binge.companion.seerr.ui.state.toErrorKind

/** The pane's three categories; the keys the toggles come back with. */
internal const val CATEGORY_SORT = "sort"
internal const val CATEGORY_GENRE = "genre"
internal const val CATEGORY_LANGUAGE = "language"

/** How near the end of what has loaded a cell is read before the next page is asked for. */
private const val PREFETCH_CELLS = 10

/**
 * The grid's state as the design system's results. A failed first page is a failure with Try again; a page that failed to append is
 * the stale line over the titles already loaded. [loadMore] is asked once a cell near the end is read, and not while a page is in
 * flight or after one failed, so a failing server is not asked again by every frame.
 */
internal fun DiscoverGridUiState.toTvResults(loadMore: () -> Unit): TvGridResults<HubCard> =
    when (this) {
        is DiscoverGridUiState.Loading -> TvGridResults.Loading
        is DiscoverGridUiState.Empty -> TvGridResults.Empty
        is DiscoverGridUiState.Error -> TvGridResults.Error(error.toErrorKind())
        is DiscoverGridUiState.Ready -> {
            val canLoadMore = hasMore && !appending && !appendFailed
            TvGridResults.Items(
                count = cards.size,
                key = { index -> cards[index].gridKey() },
                at = { index ->
                    if (canLoadMore && index >= cards.size - PREFETCH_CELLS) loadMore()
                    cards.getOrNull(index)
                },
                stale = appendFailed,
            )
        }
    }

/** A card's identity in the grid: a movie and a series can share a TMDB id. */
internal fun HubCard.gridKey(): String = "${kind.name}-$tmdbId"

/** Whether the empty result is the user's filters (which Clear all undoes) or the list itself. */
internal fun DiscoverGridUiState.emptyIsFiltered(): Boolean = (this as? DiscoverGridUiState.Empty)?.reason == GridEmptyReason.Filtered

/**
 * The pane's categories for [kind]: the order, the genres and the original language, each with what is chosen now. The genres and
 * languages are the server's own lists, so a category with no list is not offered. [sortLabel] and [labels] word them.
 */
internal fun gridCategories(
    kind: TitleKind,
    sort: DiscoverSort?,
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
): List<TvFilterCategory> =
    buildList {
        if (sort != null) {
            add(
                TvFilterCategory(
                    key = CATEGORY_SORT,
                    label = labels.sort,
                    values = DiscoverSort.sheetChoices(kind).map { TvFilterValue(it.value, labels.sortName(it), chosenIf(it == sort)) },
                ),
            )
        }
        if (vocabulary.genres.isNotEmpty()) {
            add(
                TvFilterCategory(
                    key = CATEGORY_GENRE,
                    label = labels.genre,
                    values =
                        vocabulary.genres.map {
                            TvFilterValue(
                                it.id,
                                it.name,
                                if (it.id.toInt() in
                                    filters.genres
                                ) {
                                    IncludeExcludeState.Include
                                } else {
                                    IncludeExcludeState.Neutral
                                },
                            )
                        },
                    multiSelect = true,
                ),
            )
        }
        if (vocabulary.languages.isNotEmpty()) {
            add(
                TvFilterCategory(
                    key = CATEGORY_LANGUAGE,
                    label = labels.language,
                    values = vocabulary.languages.map { TvFilterValue(it.id, it.name, chosenIf(it.id == filters.language)) },
                ),
            )
        }
    }

/** The words the categories need from resources, so the mapping above stays a plain function. */
internal class GridCategoryLabels(
    val sort: String,
    val genre: String,
    val language: String,
    val sortName: (DiscoverSort) -> String,
)

/** How many filters the pane counts: each genre, and a language. The order is a choice, not a filter. */
internal fun DiscoverFilters.addedCount(): Int = genres.size + listOfNotNull(language).size

/** The order and filters after one pick in [categoryKey]; a pick of what is already chosen in a single-choice category clears it. */
internal fun toggled(
    categoryKey: String,
    valueKey: String,
    sort: DiscoverSort,
    filters: DiscoverFilters,
    kind: TitleKind,
): Pair<DiscoverSort, DiscoverFilters> =
    when (categoryKey) {
        CATEGORY_SORT -> (DiscoverSort.forKind(kind).firstOrNull { it.value == valueKey } ?: sort) to filters
        CATEGORY_GENRE -> {
            val id = valueKey.toIntOrNull()
            sort to
                if (id == null) filters else filters.copy(genres = if (id in filters.genres) filters.genres - id else filters.genres + id)
        }
        CATEGORY_LANGUAGE -> sort to filters.copy(language = valueKey.takeUnless { it == filters.language })
        else -> sort to filters
    }

/**
 * The order and filters after Clear on one category: the order returns to its default, and the genres and language the user added are
 * dropped. What the grid opened with ([DiscoverFilters] without [added]) stays, as the phone's clear keeps it.
 */
internal fun clearedCategory(
    categoryKey: String,
    sort: DiscoverSort,
    filters: DiscoverFilters,
    default: DiscoverSort,
    added: DiscoverFilters,
): Pair<DiscoverSort, DiscoverFilters> =
    when (categoryKey) {
        CATEGORY_SORT -> default to filters
        CATEGORY_GENRE -> sort to filters.copy(genres = filters.genres - added.genres, genresAny = false)
        CATEGORY_LANGUAGE -> sort to filters.copy(language = filters.language.takeIf { added.language == null })
        else -> sort to filters
    }
