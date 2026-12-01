package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.tv.PreviewTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount

/**
 * The television Movies hub under the app's top bar: the hero and rows at rest and a row focused, with every field and with only names,
 * a late row, loading, empty and failed. The focused card's synopsis and age rating load after the first frame, so a frame cannot show them.
 */
class TvMoviesScreenshotTest {
    @Composable
    private fun Hub(
        state: DiscoverHubUiState,
        focusedRow: String? = null,
    ) {
        PreviewTabShell(
            account = TvTopBarAccount(name = "Scott Cooper", avatarUrl = null),
            tabs = listOf(TvTab.Search, TvTab.Movies, TvTab.Requests, TvTab.Issues),
            tab = TvTab.Movies,
        ) {
            TvDiscoverHub(tab = HubTab.Movies, state = state, onRetry = {}, onOpenTitle = {}, initialFocusedKey = focusedRow)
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

    /** Every title has only its name: no year, score, synopsis, genres or backdrop, and the hero has no genres, score or rank. */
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
    fun HeroAndRowsNoFields() = Hub(readyState(hero = listOf(bareHero()), bare = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowFocusedNoFields() = Hub(readyState(hero = emptyList(), bare = true), focusedRow = "slider-1")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowsWithoutHeroAndOneLoading() = Hub(readyState(hero = emptyList(), pending = 1))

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
