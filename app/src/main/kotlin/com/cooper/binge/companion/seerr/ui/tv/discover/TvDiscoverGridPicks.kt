package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.tv.template.TV_FILTER_KEY_MATCH_ALL
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.grid.setGroups

/** How many filters the pane counts: each filter the phone's sheet counts, one per row. The order is a choice, not a filter. */
internal fun DiscoverFilters.addedCount(): Int = setGroups().size

/**
 * The order and filters after one pick in [categoryKey]; a pick of what is already chosen in a single-choice category clears it. The
 * ranges are not here: the pane hands each pick of a scale straight to its range. A service picked is read in [region], the server's
 * own unless the filters carry one.
 */
internal fun toggled(
    categoryKey: String,
    valueKey: String,
    sort: DiscoverSort,
    filters: DiscoverFilters,
    kind: TitleKind,
    region: String? = null,
): Pair<DiscoverSort, DiscoverFilters> =
    when (categoryKey) {
        CATEGORY_SORT -> (DiscoverSort.forKind(kind).firstOrNull { it.value == valueKey } ?: sort) to filters
        CATEGORY_GENRE -> sort to filters.afterGenrePick(valueKey)
        CATEGORY_LANGUAGE -> sort to filters.copy(language = valueKey.takeUnless { it == filters.language })
        CATEGORY_WHERE -> sort to filters.afterServicePick(valueKey, region)
        CATEGORY_KEYWORDS -> sort to filters.copy(keywords = filters.keywords.without(valueKey))
        CATEGORY_EXCLUDED_KEYWORDS -> sort to filters.copy(excludeKeywords = filters.excludeKeywords.without(valueKey))
        CATEGORY_STATUS -> sort to filters.copy(status = valueKey.toIntOrNull()?.let { filters.status.flipped(it) } ?: filters.status)
        else -> sort to filters
    }

/** A keyword picked is taken off: the pane lists only the ones chosen, as it has no way to search for more. */
private fun Set<Int>.without(valueKey: String): Set<Int> = valueKey.toIntOrNull()?.let { this - it } ?: this

private fun Set<Int>.flipped(id: Int): Set<Int> = if (id in this) this - id else this + id

private fun DiscoverFilters.afterServicePick(
    valueKey: String,
    region: String?,
): DiscoverFilters {
    val id = valueKey.toIntOrNull() ?: return this
    val next = if (id in providers) providers - id else providers + id
    return copy(providers = next, region = if (next.isEmpty()) null else this.region ?: region)
}

private fun DiscoverFilters.afterGenrePick(valueKey: String): DiscoverFilters {
    if (valueKey == TV_FILTER_KEY_MATCH_ALL) return copy(genresAny = !genresAny)
    val id = valueKey.toIntOrNull() ?: return this
    return copy(genres = if (id in genres) genres - id else genres + id)
}
