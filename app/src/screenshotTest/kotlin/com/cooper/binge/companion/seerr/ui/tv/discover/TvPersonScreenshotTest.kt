package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.ErrorKind
import com.binge.designsystem.tv.component.TvFailure
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.nav.LocalTvHostedAsOverlay
import com.binge.designsystem.tv.template.TvPersonPage
import com.binge.designsystem.tv.template.TvPersonPageState
import com.cooper.binge.companion.seerr.preview.PORTRAIT_HEIGHT_PX
import com.cooper.binge.companion.seerr.preview.PORTRAIT_WIDTH_PX
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.WithPreviewArtwork

/**
 * A person's page on television: with a portrait and a biography, with neither, with the credits failing in place, loading, and failing
 * as a whole with its retry. Each with the biography and the first row at the large text size, where the band clamps.
 */
class TvPersonScreenshotTest {
    @Composable
    private fun Page(state: TvPersonPageState) {
        val closer = rememberTvOverlayCloser(restoreTo = null, onClose = {})
        CompositionLocalProvider(LocalTvHostedAsOverlay provides true) {
            WithPreviewArtwork(PORTRAIT_WIDTH_PX, PORTRAIT_HEIGHT_PX) {
                TvPersonPage(state = state, closer = closer, onCreditClick = { _, _, _ -> })
            }
        }
    }

    private fun failedState() =
        TvPersonPageState.Failed(TvFailure(ErrorKind.Network, "Can't reach the server", "Check the connection."), onRetry = {})

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Full() = Page(previewPersonReady())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FullLargeText() = Page(previewPersonReady())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoBiography() = Page(previewPersonReady(withBiography = false))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun NeitherLargeText() = Page(previewPersonReady(withPortrait = false, withBiography = false))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoCredits() = Page(previewPersonReady(credits = emptyList()))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = Page(TvPersonPageState.Loading)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = Page(failedState())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FailedLargeText() = Page(failedState())
}
