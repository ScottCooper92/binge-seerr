package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.component.IncludeExcludeState
import com.binge.designsystem.tv.component.TvFilterCategory
import com.binge.designsystem.tv.component.TvFilterValue
import com.binge.designsystem.tv.component.chosenIf
import com.binge.designsystem.tv.template.TV_FILTER_KEY_MATCH_ALL
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.grid.isSet
import com.cooper.binge.companion.seerr.ui.grid.DiscoverFilterSection
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.STATUS_CODES

/** The keys of the pane's categories; the keys the toggles come back with. The rest are the phone sheet's sections, by [categoryKey]. */
internal const val CATEGORY_SORT = "sort"
internal const val CATEGORY_GENRE = "genre"
internal const val CATEGORY_LANGUAGE = "language"
internal const val CATEGORY_RELEASE = "release"
internal const val CATEGORY_RATING = "rating"
internal const val CATEGORY_RUNTIME = "runtime"
internal const val CATEGORY_VOTES = "votes"
internal const val CATEGORY_WHERE = "wheretowatch"
internal const val CATEGORY_CERTIFICATION = "certification"
internal const val CATEGORY_KEYWORDS = "keywords"
internal const val CATEGORY_EXCLUDED_KEYWORDS = "excludekeywords"
internal const val CATEGORY_STATUS = "status"

/** The one value a range category carries: what it is set to, in words, so the category list can show it. */
private const val VALUE_SUMMARY = "summary"

/** The key a section's category has in the pane. */
internal fun DiscoverFilterSection.categoryKey(): String =
    when (this) {
        DiscoverFilterSection.Genres -> CATEGORY_GENRE
        DiscoverFilterSection.Language -> CATEGORY_LANGUAGE
        else -> name.lowercase()
    }

/** The section a pane category stands for, or null for the order. */
internal fun sectionOf(categoryKey: String): DiscoverFilterSection? =
    DiscoverFilterSection.entries.firstOrNull { it.categoryKey() == categoryKey }

/**
 * The pane's categories for [kind]: the order, then each filter the phone's sheet offers, in the sheet's order, each with what is
 * chosen now. A filter the server has no list or support for is not offered, as on the phone, but one that is in force always is, so a
 * grid opened with it shows it and Clear can drop it. A range category carries only [summaries]'s words for what it is set to: its
 * scale is the pane's own, from the ranges. [labels] words them.
 */
internal fun gridCategories(
    kind: TitleKind,
    sort: DiscoverSort?,
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
    summaries: (DiscoverFilterSection) -> String = { "" },
): List<TvFilterCategory> =
    buildList {
        if (sort != null) add(sortCategory(kind, sort, labels))
        DiscoverFilterSection.entries.forEach { section ->
            val category =
                when (section) {
                    DiscoverFilterSection.Genres -> genreCategory(filters, vocabulary, labels)
                    DiscoverFilterSection.Language -> languageCategory(filters, vocabulary, labels)
                    DiscoverFilterSection.Keywords ->
                        keywordsCategory(section, CATEGORY_KEYWORDS, filters.keywords, sort != null, vocabulary, labels)
                    DiscoverFilterSection.ExcludeKeywords ->
                        keywordsCategory(section, CATEGORY_EXCLUDED_KEYWORDS, filters.excludeKeywords, sort != null, vocabulary, labels)
                    DiscoverFilterSection.Status -> statusCategory(kind, sort != null, filters, vocabulary, labels)
                    DiscoverFilterSection.WhereToWatch -> whereCategory(kind, sort != null, filters, vocabulary, labels)
                    DiscoverFilterSection.Release,
                    DiscoverFilterSection.Rating,
                    DiscoverFilterSection.Runtime,
                    DiscoverFilterSection.Votes,
                    DiscoverFilterSection.Certification,
                    -> rangeCategory(section, kind, sort != null, filters, vocabulary, labels, summaries)
                    else -> null
                }
            if (category != null) add(category)
        }
    }

private fun sortCategory(
    kind: TitleKind,
    sort: DiscoverSort,
    labels: GridCategoryLabels,
) = TvFilterCategory(
    key = CATEGORY_SORT,
    label = labels.sort,
    values = DiscoverSort.sheetChoices(kind).map { TvFilterValue(it.value, labels.sortName(it), chosenIf(it == sort)) },
)

/** The genres, with the match-all switch pinned above them. A genre the grid opened with that the server's list lacks still shows. */
private fun genreCategory(
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
): TvFilterCategory? {
    val unlisted = filters.genres.filter { id -> vocabulary.genres.none { it.id.toIntOrNull() == id } }.sorted()
    if (vocabulary.genres.isEmpty() && unlisted.isEmpty()) return null
    return TvFilterCategory(
        key = CATEGORY_GENRE,
        label = labels.section(DiscoverFilterSection.Genres),
        values =
            vocabulary.genres.map { TvFilterValue(it.id, it.name, chosenIf(it.id.toIntOrNull() in filters.genres)) } +
                unlisted.map { TvFilterValue(it.toString(), it.toString(), IncludeExcludeState.Include) },
        multiSelect = true,
        pinnedOptions = listOf(TvFilterValue(TV_FILTER_KEY_MATCH_ALL, labels.matchAll, chosenIf(!filters.genresAny))),
    )
}

private fun languageCategory(
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
): TvFilterCategory? {
    val unlisted = filters.language?.takeIf { code -> vocabulary.languages.none { it.id == code } }
    if (vocabulary.languages.isEmpty() && unlisted == null) return null
    return TvFilterCategory(
        key = CATEGORY_LANGUAGE,
        label = labels.section(DiscoverFilterSection.Language),
        values =
            vocabulary.languages.map { TvFilterValue(it.id, it.name, chosenIf(it.id == filters.language)) } +
                listOfNotNull(unlisted?.let { TvFilterValue(it, it, IncludeExcludeState.Include) }),
    )
}

/**
 * The streaming services of the region the filters carry, or the server's, with their logos. A service the grid opened with that the
 * region's list has not loaded, or lacks, still shows, by its number, so it can be seen and cleared.
 */
private fun whereCategory(
    kind: TitleKind,
    refinable: Boolean,
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
): TvFilterCategory? {
    val section = DiscoverFilterSection.WhereToWatch
    if (!refinable || !(section.isOffered(vocabulary, kind) || filters.providers.isNotEmpty())) return null
    val listed = vocabulary.providers[filters.region ?: vocabulary.defaultRegion].orEmpty()
    val unlisted = filters.providers.filter { id -> listed.none { it.id.toIntOrNull() == id } }.sorted()
    return TvFilterCategory(
        key = CATEGORY_WHERE,
        label = labels.section(section),
        values =
            listed.map { TvFilterValue(it.id, it.name, chosenIf(it.id.toIntOrNull() in filters.providers), logoUrl = it.imageUrl) } +
                unlisted.map { TvFilterValue(it.toString(), it.toString(), IncludeExcludeState.Include) },
        multiSelect = true,
    )
}

/**
 * The keywords the grid is narrowed by, or left out by, to see and to take off. The pane has no text entry to search the server's
 * keywords with, so a row with none chosen is not offered, where the phone offers the search; one chosen is named from what the
 * server has answered, or by its number.
 */
private fun keywordsCategory(
    section: DiscoverFilterSection,
    key: String,
    chosen: Set<Int>,
    refinable: Boolean,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
): TvFilterCategory? {
    if (!refinable || chosen.isEmpty()) return null
    return TvFilterCategory(
        key = key,
        label = labels.section(section),
        values =
            chosen.sorted().map {
                TvFilterValue(it.toString(), vocabulary.keywordNames[it] ?: it.toString(), IncludeExcludeState.Include)
            },
        multiSelect = true,
    )
}

/** A show's status, any of which a title may have; offered where the phone offers it, or while one is set. */
private fun statusCategory(
    kind: TitleKind,
    refinable: Boolean,
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
): TvFilterCategory? {
    val section = DiscoverFilterSection.Status
    if (!refinable || !(section.isOffered(vocabulary, kind) || filters.status.isNotEmpty())) return null
    return TvFilterCategory(
        key = CATEGORY_STATUS,
        label = labels.section(section),
        values = STATUS_CODES.map { TvFilterValue(it.toString(), labels.statusName(it), chosenIf(it in filters.status)) },
        multiSelect = true,
    )
}

/** A filter picked on a scale: offered where the phone offers it, or while it is set, and with its words as the one chosen value. */
private fun rangeCategory(
    section: DiscoverFilterSection,
    kind: TitleKind,
    refinable: Boolean,
    filters: DiscoverFilters,
    vocabulary: FilterVocabulary,
    labels: GridCategoryLabels,
    summaries: (DiscoverFilterSection) -> String,
): TvFilterCategory? {
    val set = filters.isSet(section.group)
    if (!refinable || !(section.isOffered(vocabulary, kind) || set)) return null
    return TvFilterCategory(
        key = section.categoryKey(),
        label = labels.section(section),
        values = if (set) listOf(TvFilterValue(VALUE_SUMMARY, summaries(section), IncludeExcludeState.Include)) else emptyList(),
    )
}

/** The words the categories need from resources, so the mapping above stays a plain function. */
internal class GridCategoryLabels(
    val sort: String,
    val section: (DiscoverFilterSection) -> String,
    val sortName: (DiscoverSort) -> String,
    val matchAll: String,
    val statusName: (Int) -> String,
)
