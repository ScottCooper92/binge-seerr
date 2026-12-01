package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.component.IncludeExcludeState
import com.binge.designsystem.tv.component.TvFilterCategory
import com.binge.designsystem.tv.template.TV_FILTER_KEY_MATCH_ALL
import com.binge.designsystem.tv.template.TvGridResults
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.grid.FilterOption
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.grid.DiscoverFilterSection
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.GridEmptyReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val Labels = GridCategoryLabels("Sort by", { it.name }, { it.value }, "Match all genres") { "status$it" }

class TvDiscoverGridModelTest {
    private var loadMores = 0

    private fun items(state: DiscoverGridUiState) = state.toTvResults { loadMores++ } as TvGridResults.Items

    @Test
    fun theStatesMapToTheDesignSystemsResults() {
        assertEquals(TvGridResults.Loading, DiscoverGridUiState.Loading(gridControls()).toTvResults {})
        assertEquals(TvGridResults.Empty, DiscoverGridUiState.Empty(gridControls()).toTvResults {})
        assertTrue(DiscoverGridUiState.Error(gridControls(), SeerrError.Unreachable).toTvResults {} is TvGridResults.Error)
    }

    @Test
    fun cellsAreKeyedByKindAndId() {
        val results = items(gridReady())

        assertEquals(15, results.count)
        assertEquals("Movie-200", results.key(0))
        assertEquals(200, results.at(0)?.tmdbId)
        assertNull(results.at(99))
    }

    @Test
    fun readingACellNearTheEndAsksForTheNextPageOnlyWhileOneCanLoad() {
        val more = items(gridReady(hasMore = true))
        more.at(0)
        assertEquals("a cell far from the end asks for nothing", 0, loadMores)
        more.at(10)
        assertEquals(1, loadMores)

        items(gridReady(hasMore = false)).at(14)
        items(gridReady(hasMore = true, appendFailed = true)).at(14)
        assertEquals("the last page and a failed one do not ask again", 1, loadMores)
    }

    @Test
    fun aFailedAppendKeepsTheTitlesAndMarksThemStale() {
        assertTrue(items(gridReady(hasMore = true, appendFailed = true)).stale)
        assertFalse(items(gridReady(hasMore = true)).stale)
    }

    @Test
    fun theEmptyReasonSaysWhetherTheFiltersAreToBlame() {
        assertTrue(DiscoverGridUiState.Empty(gridControls(), GridEmptyReason.Filtered).emptyIsFiltered())
        assertFalse(DiscoverGridUiState.Empty(gridControls(), GridEmptyReason.Nothing).emptyIsFiltered())
    }

    @Test
    fun theCategoriesShowWhatIsChosen() {
        val controls = gridControls(DiscoverFilters(genres = setOf(18), language = "es"))

        val categories = gridCategories(TitleKind.Movie, controls.sort, controls.filters, controls.vocabulary, Labels)

        assertEquals(
            "the order, then the sheet's own order of filters",
            listOf(CATEGORY_SORT, CATEGORY_GENRE, CATEGORY_RELEASE, CATEGORY_RATING, CATEGORY_RUNTIME, CATEGORY_VOTES, CATEGORY_LANGUAGE),
            categories.map { it.key },
        )
        assertEquals(listOf("popularity.desc"), chosen(categories, CATEGORY_SORT))
        assertEquals(listOf("18"), chosen(categories, CATEGORY_GENRE))
        assertTrue(categories.category(CATEGORY_GENRE).multiSelect)
        assertEquals(listOf("es"), chosen(categories, CATEGORY_LANGUAGE))
    }

    private fun List<TvFilterCategory>.category(key: String) = first { it.key == key }

    private fun chosen(
        categories: List<TvFilterCategory>,
        key: String,
    ) = categories
        .first { it.key == key }
        .values
        .filter { it.state == IncludeExcludeState.Include }
        .map { it.key }

    @Test
    fun aServerThatTakesEveryFilterOffersEachInTheSheetsOrder() {
        val categories = gridCategories(TitleKind.Series, DiscoverSort.PopularityDesc, DiscoverFilters(), fullGridVocabulary(), Labels)

        assertEquals(
            listOf(
                CATEGORY_SORT,
                CATEGORY_GENRE,
                CATEGORY_RELEASE,
                CATEGORY_RATING,
                CATEGORY_RUNTIME,
                CATEGORY_VOTES,
                CATEGORY_LANGUAGE,
                CATEGORY_WHERE,
                CATEGORY_CERTIFICATION,
                CATEGORY_STATUS,
            ),
            categories.map { it.key },
        )
    }

    @Test
    fun theStatusIsAShowsAloneAndKeywordsAreOfferedOnlyWhileChosen() {
        val movie = gridCategories(TitleKind.Movie, DiscoverSort.PopularityDesc, DiscoverFilters(), fullGridVocabulary(), Labels)
        val named =
            gridCategories(
                TitleKind.Movie,
                DiscoverSort.PopularityDesc,
                DiscoverFilters(keywords = setOf(9, 7), excludeKeywords = setOf(42), status = setOf(3)),
                fullGridVocabulary(),
                Labels,
            )

        assertFalse("a movie has no status", movie.any { it.key == CATEGORY_STATUS })
        assertFalse("the pane cannot search for a keyword, so none chosen offers none", movie.any { it.key == CATEGORY_KEYWORDS })
        assertEquals(listOf("7", "9"), named.category(CATEGORY_KEYWORDS).values.map { it.key })
        assertEquals(listOf("Heist", "Dystopia"), named.category(CATEGORY_KEYWORDS).values.map { it.label })
        assertEquals(
            "a keyword the server has not named reads as its number",
            "42",
            named.category(CATEGORY_EXCLUDED_KEYWORDS).values.single().label,
        )
        assertEquals("a status set is shown even where it would not be offered", listOf("3"), chosen(named, CATEGORY_STATUS))
    }

    @Test
    fun aKeywordPickTakesItOffAndAStatusPickTogglesIt() {
        val start = DiscoverFilters(keywords = setOf(7, 9), excludeKeywords = setOf(5), status = setOf(0))
        val order = DiscoverSort.PopularityDesc

        assertEquals(setOf(9), toggled(CATEGORY_KEYWORDS, "7", order, start, TitleKind.Series).second.keywords)
        assertEquals(emptySet<Int>(), toggled(CATEGORY_EXCLUDED_KEYWORDS, "5", order, start, TitleKind.Series).second.excludeKeywords)
        assertEquals(setOf(0, 3), toggled(CATEGORY_STATUS, "3", order, start, TitleKind.Series).second.status)
        assertEquals(emptySet<Int>(), toggled(CATEGORY_STATUS, "0", order, start, TitleKind.Series).second.status)
    }

    @Test
    fun clearOnTheKeywordsKeepsWhatTheGridOpenedWith() {
        val filters = DiscoverFilters(keywords = setOf(7, 9), excludeKeywords = setOf(5), status = setOf(0))
        val order = DiscoverSort.PopularityDesc

        assertEquals(
            order to filters.copy(keywords = setOf(7)),
            clearedCategory(CATEGORY_KEYWORDS, order, filters, order, DiscoverFilters(keywords = setOf(9))),
        )
        assertEquals(
            order to filters.copy(excludeKeywords = emptySet()),
            clearedCategory(CATEGORY_EXCLUDED_KEYWORDS, order, filters, order, filters),
        )
        assertEquals(order to filters.copy(status = emptySet()), clearedCategory(CATEGORY_STATUS, order, filters, order, filters))
    }

    @Test
    fun theCategoryKeysAreTheSectionsOwn() {
        assertEquals(CATEGORY_RUNTIME, DiscoverFilterSection.Runtime.categoryKey())
        assertEquals(CATEGORY_VOTES, DiscoverFilterSection.Votes.categoryKey())
        assertEquals(CATEGORY_WHERE, DiscoverFilterSection.WhereToWatch.categoryKey())
        assertEquals(CATEGORY_CERTIFICATION, DiscoverFilterSection.Certification.categoryKey())
    }

    @Test
    fun theServicesAreTheRegionsWithTheirLogosAndOneNotListedStillShows() {
        val filters = DiscoverFilters(providers = setOf(8, 999), region = "GB")
        val vocabulary =
            fullGridVocabulary().let { it.copy(providers = mapOf("GB" to listOf(FilterOption("8", "Netflix", "logo.png")))) }

        val where =
            gridCategories(TitleKind.Movie, DiscoverSort.PopularityDesc, filters, vocabulary, Labels)
                .first { it.key == CATEGORY_WHERE }

        assertEquals(listOf("8", "999"), where.values.map { it.key })
        assertEquals("logo.png", where.values.first().logoUrl)
        assertEquals(listOf("8", "999"), chosen(listOf(where), CATEGORY_WHERE))
        assertTrue(where.multiSelect)
    }

    @Test
    fun aServicePickToggledItAndCarriesTheServersRegion() {
        val start = DiscoverFilters()

        val added = toggled(CATEGORY_WHERE, "8", DiscoverSort.PopularityDesc, start, TitleKind.Movie, "GB").second
        val removed = toggled(CATEGORY_WHERE, "8", DiscoverSort.PopularityDesc, added, TitleKind.Movie, "GB").second

        assertEquals(DiscoverFilters(providers = setOf(8), region = "GB"), added)
        assertEquals("with no service left the region means nothing", DiscoverFilters(), removed)
    }

    @Test
    fun clearOnTheServicesKeepsWhatTheGridOpenedWith() {
        val filters = DiscoverFilters(providers = setOf(8, 9), region = "GB")
        val order = DiscoverSort.PopularityDesc

        assertEquals(
            order to DiscoverFilters(providers = setOf(8), region = "GB"),
            clearedCategory(CATEGORY_WHERE, order, filters, order, DiscoverFilters(providers = setOf(9), region = "GB")),
        )
        assertEquals(order to DiscoverFilters(), clearedCategory(CATEGORY_WHERE, order, filters, order, filters))
    }

    @Test
    fun theGenresCarryTheMatchAllSwitchThatIsOnUntilAnyIsChosen() {
        val all = gridCategories(TitleKind.Movie, DiscoverSort.PopularityDesc, DiscoverFilters(genresAny = false), gridVocabulary(), Labels)
        val any = gridCategories(TitleKind.Movie, DiscoverSort.PopularityDesc, DiscoverFilters(genresAny = true), gridVocabulary(), Labels)

        assertEquals(IncludeExcludeState.Include, matchAllState(all))
        assertEquals(IncludeExcludeState.Neutral, matchAllState(any))
    }

    private fun matchAllState(categories: List<TvFilterCategory>) =
        categories
            .first { it.key == CATEGORY_GENRE }
            .pinnedOptions
            .single()
            .state

    @Test
    fun aRangeCategoryReadsAsItsWordsWhileItIsSetAndAsNothingWhileItIsNot() {
        val none = gridCategories(TitleKind.Movie, DiscoverSort.PopularityDesc, DiscoverFilters(), gridVocabulary(), Labels) { "words" }
        val set =
            gridCategories(
                TitleKind.Movie,
                DiscoverSort.PopularityDesc,
                DiscoverFilters(ratingMin = 7.0, releaseFrom = "2020-01-01"),
                gridVocabulary(),
                Labels,
            ) { "words" }

        assertTrue(none.category(CATEGORY_RATING).values.isEmpty())
        assertEquals(listOf("summary"), chosen(set, CATEGORY_RATING))
        val release = set.category(CATEGORY_RELEASE).values
        assertEquals("words", release.single().label)
    }

    @Test
    fun aFilterTheGridOpenedWithThatTheServersListLacksStillShows() {
        val categories =
            gridCategories(
                TitleKind.Movie,
                DiscoverSort.PopularityDesc,
                DiscoverFilters(genres = setOf(99), language = "xx"),
                FilterVocabulary(),
                Labels,
            )

        assertEquals(listOf("99"), chosen(categories, CATEGORY_GENRE))
        assertEquals(listOf("xx"), chosen(categories, CATEGORY_LANGUAGE))
    }

    @Test
    fun aCategoryTheServerHasNoListForIsNotOffered() {
        val categories = gridCategories(TitleKind.Series, null, DiscoverFilters(), FilterVocabulary(), Labels)

        assertTrue("a list that takes no order and a server with no vocabulary leave the pane empty", categories.isEmpty())
        assertTrue(
            "a list that takes no order has no filters to set, whatever it is opened with",
            gridCategories(TitleKind.Series, null, DiscoverFilters(ratingMin = 7.0), FilterVocabulary(), Labels).isEmpty(),
        )
    }

    @Test
    fun theSeriesOrdersAreTheShowsOwn() {
        val categories = gridCategories(TitleKind.Series, DiscoverSort.PopularityDesc, DiscoverFilters(), FilterVocabulary(), Labels)

        val orders = categories.category(CATEGORY_SORT).values
        assertTrue(orders.any { it.key == DiscoverSort.FirstAirNewest.value })
        assertFalse(orders.any { it.key == DiscoverSort.ReleaseNewest.value })
    }

    @Test
    fun aGenrePickTogglesItAndALanguagePickReplacesIt() {
        val start = DiscoverFilters(genres = setOf(18))

        val added = toggled(CATEGORY_GENRE, "28", DiscoverSort.PopularityDesc, start, TitleKind.Movie).second
        val removed = toggled(CATEGORY_GENRE, "18", DiscoverSort.PopularityDesc, added, TitleKind.Movie).second
        val language = toggled(CATEGORY_LANGUAGE, "es", DiscoverSort.PopularityDesc, start, TitleKind.Movie).second
        val languageAgain = toggled(CATEGORY_LANGUAGE, "es", DiscoverSort.PopularityDesc, language, TitleKind.Movie).second

        assertEquals(setOf(18, 28), added.genres)
        assertEquals(setOf(28), removed.genres)
        assertEquals("es", language.language)
        assertNull("the chosen language picked again clears it", languageAgain.language)
    }

    @Test
    fun anOrderPickChangesTheOrderAndKeepsTheFilters() {
        val start = DiscoverFilters(genres = setOf(18))

        val (sort, filters) = toggled(CATEGORY_SORT, DiscoverSort.RatingDesc.value, DiscoverSort.PopularityDesc, start, TitleKind.Movie)

        assertEquals(DiscoverSort.RatingDesc, sort)
        assertEquals(start, filters)
    }

    @Test
    fun clearOnACategoryResetsOnlyWhatTheUserAdded() {
        val filters = DiscoverFilters(genres = setOf(18, 28), genresAny = true, language = "es")
        val added = DiscoverFilters(genres = setOf(28), language = "es")
        val order = DiscoverSort.RatingDesc
        val default = DiscoverSort.PopularityDesc

        assertEquals(default to filters, clearedCategory(CATEGORY_SORT, order, filters, default, added))
        assertEquals(
            "the genre the grid opened with stays",
            order to filters.copy(genres = setOf(18), genresAny = false),
            clearedCategory(CATEGORY_GENRE, order, filters, default, added),
        )
        assertEquals(order to filters.copy(language = null), clearedCategory(CATEGORY_LANGUAGE, order, filters, default, added))
        assertEquals(
            "a language the grid opened with stays",
            order to filters,
            clearedCategory(CATEGORY_LANGUAGE, order, filters, default, DiscoverFilters(genres = setOf(28))),
        )
    }

    @Test
    fun theMatchAllSwitchFlipsHowTheGenresJoin() {
        val start = DiscoverFilters(genres = setOf(18))

        val any = toggled(CATEGORY_GENRE, TV_FILTER_KEY_MATCH_ALL, DiscoverSort.PopularityDesc, start, TitleKind.Movie).second
        val all = toggled(CATEGORY_GENRE, TV_FILTER_KEY_MATCH_ALL, DiscoverSort.PopularityDesc, any, TitleKind.Movie).second

        assertTrue(any.genresAny)
        assertEquals("the switch does not touch the genres", setOf(18), any.genres)
        assertFalse(all.genresAny)
    }

    @Test
    fun clearOnARangeDropsWhatTheUserSetAndKeepsWhatTheGridOpenedWith() {
        val filters = DiscoverFilters(ratingMin = 7.0, releaseFrom = "2024-01-01", releaseTo = "2024-12-31")
        val order = DiscoverSort.RatingDesc
        val default = DiscoverSort.PopularityDesc

        assertEquals(order to filters.copy(ratingMin = null), clearedCategory(CATEGORY_RATING, order, filters, default, filters))
        assertEquals(
            "a window the grid opened with stays, as the phone's chip clear keeps it",
            order to filters,
            clearedCategory(CATEGORY_RELEASE, order, filters, default, DiscoverFilters(ratingMin = 7.0)),
        )
        assertEquals(
            order to filters.copy(releaseFrom = null, releaseTo = null),
            clearedCategory(CATEGORY_RELEASE, order, filters, default, filters),
        )
    }

    @Test
    fun theFilterCountIsOnePerRowSet() {
        assertEquals(0, DiscoverFilters().addedCount())
        assertEquals(2, DiscoverFilters(genres = setOf(1, 2), language = "es").addedCount())
        assertEquals(3, DiscoverFilters(genres = setOf(1), ratingMin = 7.0, releaseTo = "2024-12-31").addedCount())
    }
}
