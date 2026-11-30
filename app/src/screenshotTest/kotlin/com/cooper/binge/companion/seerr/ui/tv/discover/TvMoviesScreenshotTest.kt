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

/** The television Movies hub: the hero and rows at rest, a row focused, a late row, loading, empty and failed, under the app's top bar. */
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
