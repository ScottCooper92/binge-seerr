package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.grid.FilterGroup
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private val TODAY: LocalDate = LocalDate.of(2026, 6, 1)

/**
 * The grid page on its own under a real D-pad: it takes focus when it opens, OK on a title hands it up, a pick in the pane reaches the
 * view model as one change, and a failed grid offers a focusable retry. Back and the return of focus to the tile are the overlay host's,
 * which `TvOverlayHostFocusTest` runs through the real shell.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvDiscoverGridFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<Int>()
    private val applied = mutableListOf<Pair<DiscoverSort, DiscoverFilters>>()
    private val clearedGroups = mutableListOf<FilterGroup>()
    private var retries = 0
    private val visits = mutableListOf<Int?>()
    private var shown by mutableStateOf(true)
    private var grid: DiscoverGridUiState by mutableStateOf(gridReady())
    private var kind = TitleKind.Movie

    private var heading: String? = null

    private fun setGrid() {
        composeTestRule.setContent {
            BingeTvTheme {
                if (shown) {
                    TvDiscoverGridPage(
                        kind = kind,
                        state = grid,
                        defaultSort = DiscoverSort.PopularityDesc,
                        today = TODAY,
                        actions =
                            TvDiscoverGridActions(
                                onApply = { sort, filters -> applied += sort to filters },
                                onClearAll = {},
                                onClearGroup = { clearedGroups += it },
                                onRetry = { retries++ },
                                onLoadMore = {},
                                onOpenTitle = { opened += it.tmdbId },
                                onVisitEnded = { visits += it },
                            ),
                        heading = heading,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun theGridTakesFocusWhenItOpensAndOkOnATitleHandsItUp() {
        setGrid()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(GRID_FIRST), opened)
    }

    @Test
    fun leavingTheGridReportsTheVisitOnceToTheViewModel() {
        setGrid()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        assertEquals("nothing is reported while the page is open", emptyList<Int?>(), visits)

        shown = false
        composeTestRule.waitForIdle()

        assertEquals(1, visits.size)
    }

    @Test
    fun aPickInThePaneReachesTheViewModelAsOneChange() {
        setGrid()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("one pick is one change", 1, applied.size)
        assertEquals(DiscoverSort.PopularityDesc, applied.single().first)
        assertEquals("the pick adds a genre to the one the grid opened with", setOf(18, 28), applied.single().second.genres)
    }

    @Test
    fun aFailedGridOffersARetryThatIsFocusable() {
        grid = DiscoverGridUiState.Error(gridControls(), SeerrError.Unreachable)
        setGrid()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.onNode(hasText(string(UiR.string.action_try_again))).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun theMatchAllSwitchIsTheRowAboveTheGenresAndOkFlipsIt() {
        setGrid()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(true), applied.map { it.second.genresAny })
        assertEquals("the switch leaves the genres as they were", setOf(18), applied.single().second.genres)
    }

    @Test
    fun aReleaseYearIsPickedOnItsScaleAndAppliedAsTheWholeYear() {
        setGrid()

        openCategory(DiscoverR.string.grid_filter_release)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("the first step is the newest year, set as the window's start", "2036-01-01", applied.single().second.releaseFrom)
    }

    @Test
    fun anAnyOnTheScaleClearsTheBoundAndBackLeavesTheCategory() {
        grid = gridReady(controls = gridControls(DiscoverFilters(releaseFrom = "2036-01-01")))
        setGrid()

        openCategory(DiscoverR.string.grid_filter_release)
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertNull(applied.single().second.releaseFrom)

        pressBack()
        composeTestRule.onNode(hasText(string(DiscoverR.string.grid_filter_rating))).assertIsDisplayed()
    }

    @Test
    fun aRatingIsPickedOnItsScale() {
        setGrid()

        openCategory(DiscoverR.string.grid_filter_rating)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("the first step is half a point, set as the minimum", 0.5, applied.single().second.ratingMin)
    }

    @Test
    fun aFilterTheGridOpenedWithIsInTheListAndReadsAsSet() {
        grid = gridReady(controls = gridControls(DiscoverFilters(ratingMin = 7.0)))
        setGrid()

        composeTestRule.onNode(hasText(string(DiscoverR.string.grid_filter_rating))).assertIsDisplayed()
        composeTestRule.onNode(hasText(string(DiscoverR.string.grid_filter_rating_value, "7"))).assertIsDisplayed()
    }

    @Test
    fun aRuntimeIsPickedOnItsScaleInQuarterHours() {
        setGrid()

        openCategory(DiscoverR.string.grid_filter_runtime)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("the first step is a quarter hour, set as the minimum", 15, applied.single().second.runtimeMin)
    }

    @Test
    fun aVoteCountIsPickedOnItsScale() {
        setGrid()

        openCategory(DiscoverR.string.grid_filter_votes)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("the first stop is ten votes, set as the minimum", 10, applied.single().second.voteCountMin)
    }

    @Test
    fun aServiceIsUntickedAndItsCountRowClearsWhatTheUserAdded() {
        val set = DiscoverFilters(providers = setOf(8), region = "GB")
        grid = gridReady(controls = gridControls(set, added = set, vocabulary = fullGridVocabulary()))
        setGrid()

        openCategory(DiscoverR.string.grid_filter_where)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK on the ticked service takes it off", emptySet<Int>(), applied.single().second.providers)

        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("the count row's Clear hands the services group to the view model", listOf(FilterGroup.Where), clearedGroups)
    }

    @Test
    fun aContentRatingIsPickedOnItsScaleAndCarriesItsRegion() {
        grid = gridReady(controls = gridControls(vocabulary = fullGridVocabulary()))
        setGrid()

        openCategory(DiscoverR.string.grid_filter_cert)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("U", applied.single().second.certificationGte)
        assertEquals("GB", applied.single().second.certificationCountry)
    }

    @Test
    fun aKeywordTheGridOpenedWithIsTakenOffAndBackLeavesTheCategory() {
        val set = DiscoverFilters(keywords = setOf(7))
        grid = gridReady(controls = gridControls(set, added = set, vocabulary = fullGridVocabulary()))
        setGrid()

        openCategory(DiscoverR.string.grid_filter_keywords)
        composeTestRule.onNode(hasText("Heist")).assertIsDisplayed()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK on the keyword takes it off", emptySet<Int>(), applied.single().second.keywords)

        pressBack()
        composeTestRule.onAllNodesWithText("Heist").assertCountEquals(0)
    }

    @Test
    fun anExcludedKeywordIsClearedFromItsCountRow() {
        val set = DiscoverFilters(excludeKeywords = setOf(9))
        grid = gridReady(controls = gridControls(set, added = set, vocabulary = fullGridVocabulary()))
        setGrid()

        openCategory(DiscoverR.string.grid_filter_keywords_exclude)
        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(FilterGroup.ExcludedKeywords), clearedGroups)
        assertEquals("Clear applies nothing itself", emptyList<Any>(), applied)
    }

    @Test
    fun aStatusIsTickedOnAShowsGridAndItsCountRowClearsIt() {
        kind = TitleKind.Series
        val set = DiscoverFilters(status = setOf(3))
        grid = gridReady(controls = gridControls(set, added = set, vocabulary = fullGridVocabulary()))
        setGrid()

        openCategory(DiscoverR.string.grid_filter_status)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("the first status is ticked beside the one set", setOf(0, 3), applied.single().second.status)

        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("the count row's Clear hands the status group to the view model", listOf(FilterGroup.Status), clearedGroups)
    }

    /** Moves down the category list to the row named [label] and opens it. */
    private fun openCategory(label: Int) {
        val order =
            listOf(
                DiscoverR.string.grid_filters_sort,
                DiscoverR.string.grid_filter_genres,
                DiscoverR.string.grid_filter_release,
                DiscoverR.string.grid_filter_rating,
                DiscoverR.string.grid_filter_runtime,
                DiscoverR.string.grid_filter_votes,
                DiscoverR.string.grid_filter_language,
                DiscoverR.string.grid_filter_where,
                DiscoverR.string.grid_filter_cert,
                DiscoverR.string.grid_filter_keywords,
                DiscoverR.string.grid_filter_keywords_exclude,
                DiscoverR.string.grid_filter_status,
            )
        // The pane has no keyword rows while none is chosen, so what follows them moves up.
        val filters = grid.controls.filters
        val shown =
            order.filter {
                when (it) {
                    DiscoverR.string.grid_filter_keywords -> filters.keywords.isNotEmpty()
                    DiscoverR.string.grid_filter_keywords_exclude -> filters.excludeKeywords.isNotEmpty()
                    else -> true
                }
            }
        repeat(shown.indexOf(label)) { composeTestRule.pressOnRoot(Key.DirectionDown) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    /** Back as the host sends it, to the activity's dispatcher, where the pane's handler takes it. A synthetic key never reaches it. */
    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    /** A list with no filters to offer, such as the watchlist: it has a heading, and the first title takes focus whichever way it was opened. */
    @Test
    fun aGridWithNoFiltersHasItsHeadingAndFirstFocusOnTheFirstTitle() {
        heading = "Watchlist"
        grid = gridReady(controls = gridControls(filters = DiscoverFilters(), vocabulary = FilterVocabulary()).copy(sort = null))
        setGrid()

        composeTestRule.onAllNodesWithText("Watchlist").assertCountEquals(1)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(GRID_FIRST), opened)
    }
}
