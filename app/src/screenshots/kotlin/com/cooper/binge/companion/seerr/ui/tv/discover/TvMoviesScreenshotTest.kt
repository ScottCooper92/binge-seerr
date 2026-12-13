package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.discover.title.TitleRatings
import com.cooper.binge.companion.seerr.preview.BACKDROP_HEIGHT_PX
import com.cooper.binge.companion.seerr.preview.BACKDROP_WIDTH_PX
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.WithPreviewArtwork
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.TitleExtrasState
import com.cooper.binge.companion.seerr.ui.hubs.titleExtrasKey
import com.cooper.binge.companion.seerr.ui.tv.PreviewTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvHubSkeleton
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount

/**
 * The television Movies hub under the app's top bar: the hero and rows at rest and a row focused, with every field and with only names,
 * a late row, loading, empty and failed. The hero's own extras are seeded, so its title is drawn. The focused card's synopsis and age rating load
 * after the first frame, so a frame cannot show them.
 */
class TvMoviesScreenshotTest {
    @Composable
    private fun Hub(
        state: DiscoverHubUiState,
        focusedRow: String? = null,
        bare: Boolean = false,
        answers: TitleExtrasState = TitleExtrasState(),
    ) {
        PreviewTabShell(
            account = TvTopBarAccount(name = "Scott Cooper", avatarUrl = null),
            tabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Requests, TvTab.Issues),
            tab = TvTab.Movies,
        ) {
            WithPreviewArtwork(BACKDROP_WIDTH_PX, BACKDROP_HEIGHT_PX) {
                TvDiscoverHub(
                    tab = HubTab.Movies,
                    state = state,
                    onRetry = {},
                    onOpenTitle = {},
                    initialFocusedKey = focusedRow,
                    extras = answers,
                    initialExtras = if (focusedRow == null) previewHeroExtras(state, HubTab.Movies, bare) else emptyMap(),
                )
            }
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HeroAndRows() = Hub(readyState())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun HeroAndRowsLargeText() = Hub(readyState())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowFocused() = Hub(readyState(), focusedRow = "slider-1")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RowFocusedLargeText() = Hub(readyState(), focusedRow = "slider-1")

    /** A hero with a pending status and all three scores. */
    private fun richHero() =
        hero(availability = TitleAvailability.Pending, ratings = TitleRatings(criticsPercent = 94, audiencePercent = 88, imdbScore = 8.2))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HeroWithStatusScores() = Hub(readyState(hero = listOf(richHero())))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun TileRowsFocused() = Hub(readyState(hero = emptyList(), manyTiles = true), focusedRow = "slider-2")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun HeroWithStatusScoresLargeText() = Hub(readyState(hero = listOf(richHero())))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun TileRowsFocusedLargeText() = Hub(readyState(hero = emptyList(), manyTiles = true), focusedRow = "slider-2")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HeroWithStatusOnly() = Hub(readyState(hero = listOf(hero(availability = TitleAvailability.Available))))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun HeroWithStatusOnlyLargeText() = Hub(readyState(hero = listOf(hero(availability = TitleAvailability.Available))))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowsWithMarks() = Hub(readyState(marked = true))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RowsWithMarksLargeText() = Hub(readyState(marked = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowFocusedWithMarks() = Hub(readyState(marked = true), focusedRow = "slider-1")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RowFocusedWithMarksLargeText() = Hub(readyState(marked = true), focusedRow = "slider-1")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun StudioTileRowFocused() = Hub(readyState(hero = emptyList(), manyTiles = true), focusedRow = "slider-4")

    /** Every title has only its name: no year, score, synopsis, genres or backdrop, and the hero has no genres, score or rank. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HeroAndRowsNoFields() = Hub(readyState(hero = listOf(bareHero()), bare = true), bare = true)

    /**
     * An open card whose list gave it only a name and a poster, drawn from the title's own details: the backdrop and synopsis its list
     * lacks, beside the rating, with the card's key and size as they were.
     */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowFocusedFilledFromDetails() {
        val key = titleExtrasKey(TitleKind.Movie, POPULAR_FIRST)
        Hub(
            readyState(hero = emptyList(), bare = true),
            focusedRow = "slider-1",
            answers =
                TitleExtrasState(
                    mapOf(
                        key to previewCardDetails(),
                    ),
                ),
        )
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowFocusedNoFields() = Hub(readyState(hero = emptyList(), bare = true), focusedRow = "slider-1")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowsWithoutHeroAndOneLoading() = Hub(readyState(hero = emptyList(), pending = 1))

    /** The app's first frame on television, before the hub is known: the hub's own skeleton, so the hub fills it in place. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ColdStart() = TvHubSkeleton()

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = Hub(DiscoverHubUiState.Loading())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Empty() = Hub(DiscoverHubUiState.Empty)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = Hub(DiscoverHubUiState.Error(SeerrError.Unreachable))
}
