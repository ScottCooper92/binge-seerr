package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.preview.BACKDROP_HEIGHT_PX
import com.cooper.binge.companion.seerr.preview.BACKDROP_WIDTH_PX
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.WithPreviewArtwork
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.tv.PreviewTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount

/**
 * The television TV hub under the app's top bar, the Movies hub's frames for series: the hero and rows at rest and a row focused, with
 * every field and with only names, loading, empty and failed. The focused card's synopsis and age rating load after the first frame, so
 * a frame cannot show them.
 */
class TvSeriesScreenshotTest {
    @Composable
    private fun Hub(
        state: DiscoverHubUiState,
        focusedRow: String? = null,
        bare: Boolean = false,
    ) {
        PreviewTabShell(
            account = TvTopBarAccount(name = "Scott Cooper", avatarUrl = null),
            tabs = listOf(TvTab.Search, TvTab.Tv, TvTab.Requests, TvTab.Issues),
            tab = TvTab.Tv,
        ) {
            WithPreviewArtwork(BACKDROP_WIDTH_PX, BACKDROP_HEIGHT_PX) {
                TvDiscoverHub(
                    tab = HubTab.Series,
                    state = state,
                    onRetry = {},
                    onOpenTitle = {},
                    initialFocusedKey = focusedRow,
                    initialExtras = if (focusedRow == null) previewHeroExtras(state, HubTab.Series, bare) else emptyMap(),
                )
            }
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HeroAndRows() = Hub(readyState(hero = listOf(hero(HubTab.Series)), tab = HubTab.Series))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun HeroAndRowsLargeText() = Hub(readyState(hero = listOf(hero(HubTab.Series)), tab = HubTab.Series))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowFocused() = Hub(readyState(hero = listOf(hero(HubTab.Series)), tab = HubTab.Series), focusedRow = "slider-1")

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RowFocusedLargeText() = Hub(readyState(hero = listOf(hero(HubTab.Series)), tab = HubTab.Series), focusedRow = "slider-1")

    /** Every title has only its name: no year, score, synopsis, genres or backdrop, and the hero has no genres, score or rank. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HeroAndRowsNoFields() = Hub(readyState(hero = listOf(bareHero(HubTab.Series)), bare = true, tab = HubTab.Series), bare = true)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowFocusedNoFields() = Hub(readyState(hero = emptyList(), bare = true, tab = HubTab.Series), focusedRow = "slider-1")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RowsWithoutHeroAndOneLoading() = Hub(readyState(hero = emptyList(), pending = 1, tab = HubTab.Series))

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
