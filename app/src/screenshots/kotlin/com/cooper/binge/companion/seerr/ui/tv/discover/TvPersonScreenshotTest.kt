package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.nav.LocalTvHostedAsOverlay
import com.cooper.binge.companion.seerr.preview.PORTRAIT_HEIGHT_PX
import com.cooper.binge.companion.seerr.preview.PORTRAIT_WIDTH_PX
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.WithPreviewArtwork
import com.cooper.binge.companion.seerr.seerr.SeerrError

/**
 * A person's page on television, on the design system's detail page: at rest on its tabs, open onto the biography with its facts, open onto
 * the credits with the chips and one list, a person known only by name, credits that failed in place, and loading. The photo is a portrait, so
 * the frames draw the page with and without one. Each at rest also at the large text size, where the copy over the tabs clamps.
 */
class TvPersonScreenshotTest {
    @Composable
    private fun Page(
        view: TvPersonView,
        expanded: Boolean = false,
        tab: String? = null,
        filter: TvCreditsFilter = TvCreditsFilter.All,
    ) {
        CompositionLocalProvider(LocalTvHostedAsOverlay provides true) {
            WithPreviewArtwork(PORTRAIT_WIDTH_PX, PORTRAIT_HEIGHT_PX) {
                TvPersonPage(view = view, onOpenCredit = {}, initialExpanded = expanded, initialTabKey = tab, initialFilter = filter)
            }
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AtRest() = Page(previewPersonView())

    /** None of the person's credits has a backdrop, so the page is as it was before the backdrop: the portrait over the flat page. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AtRestNoBackdrop() = Page(previewPersonView(withBackdrop = false))

    /** The credits are still loading: the copy and the tabs are in place and the art area is the plain page, so the art does not pop in later. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AtRestCreditsLoading() = Page(previewPersonView(credits = TvPersonCredits.Loading))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun AtRestLargeText() = Page(previewPersonView())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun BiographyOpen() = Page(previewPersonView(), expanded = true, tab = "biography")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun CreditsOpen() = Page(previewPersonView(), expanded = true, tab = "credits")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun CreditsOpenOnShows() = Page(previewPersonView(), expanded = true, tab = "credits", filter = TvCreditsFilter.Series)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoPortraitNoBiography() = Page(previewPersonView(withPortrait = false, withBiography = false))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun KnownOnlyByNameLargeText() =
        Page(previewPersonView(withPortrait = false, bare = true, credits = TvPersonCredits.Ready(emptyList())))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun CreditsFailed() =
        Page(previewPersonView(credits = TvPersonCredits.Failed(SeerrError.Unreachable, onRetry = {})), expanded = true, tab = "credits")

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = WithPreviewArtwork(PORTRAIT_WIDTH_PX, PORTRAIT_HEIGHT_PX) { TvPersonLoadingPage() }
}
