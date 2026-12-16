package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.template.TvFilterSeed
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverFilters
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.grid.ActiveFilterChip
import com.cooper.binge.companion.seerr.ui.grid.ChipKind
import com.cooper.binge.companion.seerr.ui.grid.DiscoverGridUiState
import com.cooper.binge.companion.seerr.ui.grid.FilterVocabulary
import com.cooper.binge.companion.seerr.ui.grid.GridControls
import com.cooper.binge.companion.seerr.ui.grid.GridEmptyReason
import com.cooper.binge.companion.seerr.ui.tv.PreviewTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvOverlaySurface
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount
import java.time.LocalDate

/**
 * The filterable grid behind a Movies tile: the pane beside the posters, with a genre chosen, mid-load, empty (by its filters and by
 * itself), failed, and with a page that failed to append. The large-text frames are the pane's wording at 1.5x.
 */
class TvDiscoverGridScreenshotTest {
    @Composable
    private fun Grid(
        state: DiscoverGridUiState,
        kind: TitleKind = TitleKind.Movie,
        seed: TvFilterSeed = TvFilterSeed(),
    ) {
        TvDiscoverGridPage(
            kind = kind,
            state = state,
            defaultSort = DiscoverSort.PopularityDesc,
            actions = TvDiscoverGridActions({ _, _ -> }, {}, {}, {}, {}, {}),
            today = TODAY,
            seed = seed,
        )
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Results() = Grid(gridReady())

    /** No filter set: every row of the pane reads Any. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ResultsWithNoFilters() = Grid(gridReady(controls = gridControls(DiscoverFilters(), vocabulary = fullGridVocabulary())))

    /** Every filter the pane offers set, so each row shows what it is set to. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ResultsWithEveryFilterSet() = Grid(gridReady(controls = everyFilter()), TitleKind.Series)

    /** The pane scrolled to its end with no filter set: the first row it shows fades under the "No filters" header rather than being cut by it. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun PaneScrolledNoFilters() = Grid(gridReady(controls = noFilters()), seed = SCROLLED)

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun PaneScrolledNoFiltersLargeText() = Grid(gridReady(controls = noFilters()), seed = SCROLLED)

    /** The same with every filter added, so the header is its taller state: the count and Clear. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun PaneScrolledFiltersSet() = Grid(gridReady(controls = everyFilterAdded()), TitleKind.Series, seed = SCROLLED)

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun PaneScrolledFiltersSetLargeText() = Grid(gridReady(controls = everyFilterAdded()), TitleKind.Series, seed = SCROLLED)

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun ResultsWithEveryFilterSetLargeText() = Grid(gridReady(controls = everyFilter()), TitleKind.Series)

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun ResultsWithNoFiltersLargeText() = Grid(gridReady(controls = gridControls(DiscoverFilters(), vocabulary = fullGridVocabulary())))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun ResultsLargeText() =
        Grid(
            gridReady(
                controls =
                    gridControls(
                        DiscoverFilters(genres = setOf(18, 28), language = "es"),
                        DiscoverFilters(genres = setOf(28), language = "es"),
                    ),
            ),
        )

    /** A studio opened from Home: the pane says its name alone, rather than a kind that cuts the name off. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun StudioWithALongName() =
        Grid(gridReady(controls = noFilters().copy(chip = ActiveFilterChip(ChipKind.Company, "Twentieth Century Fox Film"))))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun StudioWithALongNameLargeText() =
        Grid(gridReady(controls = noFilters().copy(chip = ActiveFilterChip(ChipKind.Company, "Twentieth Century Fox Film"))))

    /** Opened from a genre, before the lists the pane is built from have settled: the skeleton, not a pane that fills in piece by piece. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun GenreBeforeTheListsSettle() =
        Grid(DiscoverGridUiState.Loading(gridControls(vocabulary = fullGridVocabulary().copy(settled = false)).copy(chip = GENRE_CHIP)))

    /** The same grid once they have: the whole pane, with the genre named, and the titles still on their way. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun GenreAfterTheListsSettle() =
        Grid(DiscoverGridUiState.Loading(gridControls(vocabulary = fullGridVocabulary()).copy(chip = GENRE_CHIP)))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = Grid(DiscoverGridUiState.Loading(gridControls()))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun LoadingBeforeTheServerHasAnswered() =
        Grid(DiscoverGridUiState.Loading(GridControls(null, null, vocabulary = FilterVocabulary(settled = false))))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun EmptyByFilters() =
        Grid(
            DiscoverGridUiState.Empty(
                gridControls(DiscoverFilters(genres = setOf(18, 28)), DiscoverFilters(genres = setOf(28))),
                GridEmptyReason.Filtered,
            ),
        )

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun EmptyLargeText() = Grid(DiscoverGridUiState.Empty(gridControls(), GridEmptyReason.Nothing))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = Grid(DiscoverGridUiState.Error(gridControls(), SeerrError.Unreachable))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FailedLargeText() = Grid(DiscoverGridUiState.Error(gridControls(), SeerrError.Unreachable))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun LaterPageFailed() = Grid(gridReady(hasMore = true, appendFailed = true))

    /** A server whose lists took no order or filters: no categories to offer, the grid is one plain list. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun PlainList() = Grid(gridReady(controls = GridControls(null, null)))

    /**
     * The grid as the overlay host draws it, on its surface over the hub and under nothing of the shell's bar. The hub is composed beneath
     * here, as it is for the length of a fade, so nothing of it, its rows or its tiles, may show through: the surface is opaque, and this frame is
     * what notices when it is not.
     */
    @Composable
    private fun GridOverHub(state: DiscoverGridUiState) {
        PreviewTabShell(
            account = TvTopBarAccount(name = "Scott Cooper", avatarUrl = null),
            tabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Requests, TvTab.Issues),
            tab = TvTab.Movies,
        ) {
            Box {
                TvDiscoverHub(tab = HubTab.Movies, state = readyState(), onRetry = {}, onOpenTitle = {})
                TvOverlaySurface(onClose = {}) {
                    TvDiscoverGridPage(
                        kind = TitleKind.Movie,
                        state = state,
                        defaultSort = DiscoverSort.PopularityDesc,
                        actions = TvDiscoverGridActions({ _, _ -> }, {}, {}, {}, {}, {}),
                        today = TODAY,
                    )
                }
            }
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ResultsOverTheHub() = GridOverHub(gridReady())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun EmptyOverTheHub() = GridOverHub(DiscoverGridUiState.Empty(gridControls(), GridEmptyReason.Nothing))
}

/** The day the frames read a release window against, so a preset's words and a date do not move with the clock. */
private val TODAY: LocalDate = LocalDate.of(2026, 6, 1)

/**
 * Every filter the pane offers, set: the genres joined by any, a release window, a rating, a runtime, a vote count, two services,
 * a content rating range, a language, keywords to include and to leave out, and statuses. It is a show's grid, which is the one
 * that offers a status.
 */
private val EVERY_FILTER =
    DiscoverFilters(
        genres = setOf(18, 28),
        genresAny = true,
        releaseFrom = "2020-01-01",
        releaseTo = "2024-12-31",
        ratingMin = 7.0,
        ratingMax = 9.0,
        language = "es",
        runtimeMin = 90,
        runtimeMax = 150,
        voteCountMin = 1_000,
        providers = setOf(8, 337),
        region = "GB",
        certificationCountry = "GB",
        certificationGte = "PG",
        certificationLte = "15",
        keywords = setOf(7, 9),
        excludeKeywords = setOf(42),
        status = setOf(0, 3),
    )

private val SCROLLED = TvFilterSeed(scrolledToEnd = true)

private val GENRE_CHIP = ActiveFilterChip(ChipKind.Genre, "Drama")

private fun noFilters() = gridControls(DiscoverFilters(), vocabulary = fullGridVocabulary())

private fun everyFilterAdded() = gridControls(EVERY_FILTER, EVERY_FILTER, fullGridVocabulary())

private fun everyFilter() = gridControls(EVERY_FILTER, DiscoverFilters(), fullGridVocabulary())
