package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.component.IncludeExcludeState
import com.binge.designsystem.tv.template.TvGridResults
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.GridEmptyReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val Labels = GridCategoryLabels("Sort by", "Genres", "Language") { it.value }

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

        assertEquals(listOf(CATEGORY_SORT, CATEGORY_GENRE, CATEGORY_LANGUAGE), categories.map { it.key })
        assertEquals(listOf("popularity.desc"), categories[0].values.filter { it.state == IncludeExcludeState.Include }.map { it.key })
        assertEquals(listOf("18"), categories[1].values.filter { it.state == IncludeExcludeState.Include }.map { it.key })
        assertTrue(categories[1].multiSelect)
        assertEquals(listOf("es"), categories[2].values.filter { it.state == IncludeExcludeState.Include }.map { it.key })
    }

    @Test
    fun aCategoryTheServerHasNoListForIsNotOffered() {
        val categories = gridCategories(TitleKind.Series, null, DiscoverFilters(), FilterVocabulary(), Labels)

        assertTrue("a list that takes no order and a server with no vocabulary leave the pane empty", categories.isEmpty())
    }

    @Test
    fun theSeriesOrdersAreTheShowsOwn() {
        val categories = gridCategories(TitleKind.Series, DiscoverSort.PopularityDesc, DiscoverFilters(), FilterVocabulary(), Labels)

        assertTrue(categories.single().values.any { it.key == DiscoverSort.FirstAirNewest.value })
        assertFalse(categories.single().values.any { it.key == DiscoverSort.ReleaseNewest.value })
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
    fun theFilterCountIsTheGenresAndTheLanguage() {
        assertEquals(0, DiscoverFilters().addedCount())
        assertEquals(3, DiscoverFilters(genres = setOf(1, 2), language = "es").addedCount())
    }
}
