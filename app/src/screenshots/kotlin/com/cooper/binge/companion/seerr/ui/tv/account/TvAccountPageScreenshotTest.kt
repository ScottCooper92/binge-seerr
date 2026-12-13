package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.nav.LocalTvHostedAsOverlay
import com.binge.designsystem.tv.template.TvProfilePage
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrError

/**
 * The signed-in user's page on television: every section, each left out in turn (the quota, the watchlist, Recently watched, Your
 * settings), a row that could not be read, loading, and failing in place with its retry. The fullest at the large text size.
 */
class TvAccountPageScreenshotTest {
    @Composable
    private fun Page(
        state: TvAccountState,
        rows: TvAccountRows? = previewAccountRows(),
    ) {
        val closer = rememberTvOverlayCloser(restoreTo = null, onClose = {})
        CompositionLocalProvider(LocalTvHostedAsOverlay provides true) {
            TvProfilePage(
                state = state.toProfileState(rows, TvAccountActions(onOpenSettings = {}, onRetry = {})),
                closer = closer,
                onItemClick = { _, _, _ -> },
                extras = { null },
                onNeedExtras = {},
            )
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Full() = Page(TvAccountState.Ready(previewAccountView()))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FullLargeText() = Page(TvAccountState.Ready(previewAccountView()))

    /** The server meters neither type, so both meters read Unlimited with no bar. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Unlimited() = Page(TvAccountState.Ready(previewAccountView(metered = false)))

    /** An account that may not open a watchlist and sees no Plays: no Watchlist row or count. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoWatchlist() =
        Page(TvAccountState.Ready(previewAccountView(withWatchlist = false, withPlays = false, withRecentlyWatched = false)))

    /** An account the server does not let edit its own settings: no button in the header, so the first row takes focus. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NoSettings() = Page(TvAccountState.Ready(previewAccountView(canEditSettings = false)))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RequestsRowFailed() = Page(TvAccountState.Ready(previewAccountView()), rows = previewAccountRows(requestsFailed = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() = Page(TvAccountState.Loading)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = Page(TvAccountState.Failed(SeerrError.Unreachable))
}
