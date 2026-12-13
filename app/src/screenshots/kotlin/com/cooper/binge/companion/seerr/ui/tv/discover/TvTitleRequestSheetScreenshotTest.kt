package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetUiState
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows

private const val LONG_SERVER_NAME = "The Extended Home Media Server Of The Whole Family In The Upstairs Study"

/**
 * The TV request sheet as the viewer sees it: a film, a film with versions and destinations, a show with a season the server already
 * holds, a page of choices, the destinations loading and failed, a send that is going and one that failed, a long server name, and the
 * show at large text. The server's icon is the app's own mark, which is what stands in until the server's can be read.
 */
class TvTitleRequestSheetScreenshotTest {
    @Composable
    private fun Sheet(
        state: RequestSheetUiState.Ready,
        server: String? = "Home server",
        page: String = REQUEST_PAGE_ROOT,
    ) {
        Box(Modifier.fillMaxSize()) {
            TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) {
                TvRequestSheetPages(
                    target = state.target,
                    state = state,
                    server = TvRequestServerState.Ready(server, null),
                    page = page,
                    rows = TvSheetRows.None,
                    onOpen = {},
                    actions = TvRequestSheetActions.None,
                )
            }
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Film() = Sheet(previewRequestState())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun FilmWithVersionsAndDestination() = Sheet(previewRequestState(versions = true, destination = PreviewDestination.Ready))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ShowWithALockedSeason() = Sheet(previewRequestState(show = true, pickedSeasons = setOf(2)))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun ShowWithALockedSeasonLargeText() = Sheet(previewRequestState(show = true, pickedSeasons = setOf(2)))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ChoicePage() = Sheet(previewRequestState(versions = true, destination = PreviewDestination.Ready), page = PROFILE_ROW)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun VersionPage() = Sheet(previewRequestState(versions = true), page = VERSION_ROW)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun DestinationsLoading() = Sheet(previewRequestState(destination = PreviewDestination.LoadingServers))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ChoicesLoading() = Sheet(previewRequestState(destination = PreviewDestination.LoadingChoices))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ServersFailed() = Sheet(previewRequestState(destination = PreviewDestination.FailedServers))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ChoicesFailed() = Sheet(previewRequestState(destination = PreviewDestination.FailedChoices))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Sending() = Sheet(previewRequestState(versions = true, destination = PreviewDestination.Ready, submitting = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SendFailed() = Sheet(previewRequestState(failed = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun LongServerName() =
        Sheet(
            previewRequestState(title = "The Lord of the Rings: The Return of the King", meta = "2003 · 3h 21m"),
            server = LONG_SERVER_NAME,
        )
}
