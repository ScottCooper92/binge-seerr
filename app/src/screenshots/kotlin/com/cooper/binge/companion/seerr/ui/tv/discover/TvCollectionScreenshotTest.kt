package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.ErrorKind
import com.binge.designsystem.tv.component.TvFailure
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.nav.LocalTvHostedAsOverlay
import com.binge.designsystem.tv.template.TvCollectionPage
import com.binge.designsystem.tv.template.TvCollectionPageState
import com.cooper.binge.companion.seerr.preview.BACKDROP_HEIGHT_PX
import com.cooper.binge.companion.seerr.preview.BACKDROP_WIDTH_PX
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.WithPreviewArtwork

/**
 * A collection's page on television: with its backdrop, poster and overview, with each left out in turn and with all three, with no
 * films, loading, and failing in place with its retry. Each of the fullest and barest at the large text size, where the band clamps.
 */
class TvCollectionScreenshotTest {
    @Composable
    private fun Page(state: TvCollectionPageState) {
        val closer = rememberTvOverlayCloser(restoreTo = null, onClose = {})
        CompositionLocalProvider(LocalTvHostedAsOverlay provides true) {
            WithPreviewArtwork(BACKDROP_WIDTH_PX, BACKDROP_HEIGHT_PX) {
                TvCollectionPage(state = state, closer = closer, onPartClick = { _, _ -> }, extras = { null }, onNeedExtras = {})
            }
        }
    }

    private fun failedState() =
        TvCollectionPageState.Failed(TvFailure(ErrorKind.Network, "Can't reach the server", "Check the connection."), onRetry = {})

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Full() = Page(previewCollectionReady())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FullLargeText() = Page(previewCollectionReady())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoBackdrop() = Page(previewCollectionReady(withBackdrop = false))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoPoster() = Page(previewCollectionReady(withPoster = false))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoOverview() = Page(previewCollectionReady(withOverview = false))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun BareLargeText() = Page(previewCollectionReady(withBackdrop = false, withPoster = false, withOverview = false))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoFilms() = Page(previewCollectionReady(parts = emptyList()))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = Page(TvCollectionPageState.Loading)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = Page(failedState())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FailedLargeText() = Page(failedState())
}
