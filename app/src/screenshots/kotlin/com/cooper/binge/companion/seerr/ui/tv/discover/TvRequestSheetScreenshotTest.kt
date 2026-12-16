package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvLargestFontScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.requests.DetailDownload
import com.cooper.binge.companion.seerr.ui.requests.ModerationEvent
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDestination
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestSummary
import com.cooper.binge.companion.seerr.ui.requests.SeasonState
import com.cooper.binge.companion.seerr.ui.requests.pendingDetail
import com.cooper.binge.companion.seerr.ui.requests.settledDetail
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestDetailActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPageName
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPageNav
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPages
import kotlinx.coroutines.flow.emptyFlow

private const val HOUR_MILLIS = 3_600_000L

/**
 * A title's request sheet: its root with no request, one and several, then one request's page as the moderator who decides it and as the
 * requester who may only edit or remove it. Each at the standard size and at large text. The sheet's scrim and focus trap are the modal
 * half and are not framed.
 */
class TvRequestSheetScreenshotTest {
    private fun request(
        id: Int,
        by: String,
        status: SeerrRequestStatusCode = SeerrRequestStatusCode.Pending,
        is4k: Boolean = false,
    ) = RequestSummary(id, status, by, System.currentTimeMillis() - id * HOUR_MILLIS, is4k, emptyList())

    private fun several() = listOf(request(3, "ben", is4k = true), request(2, "ana"), request(1, "cleo", SeerrRequestStatusCode.Approved))

    private fun facts(requests: List<RequestSummary>) =
        TvStatusFacts("Heat", TitleState.Requested, true, requests.size, false, false, false, requests)

    @Composable
    private fun Root(requests: List<RequestSummary>) {
        SheetFrame {
            TvTitleStatusSheet(
                facts(requests),
                TvSheetRows.None,
                onRow = {},
                onClose = {},
                server = TvRequestServerState.Ready("Jellyseerr", null),
            )
        }
    }

    @Composable
    private fun Page(actions: RequestActions) {
        val pending = pendingDetail()
        // Only the three plain facts, so the page is short enough for its action rows to be drawn: those are what tell the roles apart.
        val detail =
            pending.copy(
                item = pending.item.copy(id = 2),
                actions = actions,
                modifiedBy = null,
                destination = null,
                seasons = emptyList(),
                downloads = emptyList(),
                media = null,
            )
        SheetFrame {
            TvRequestPages(
                page = TvRequestPageName(2),
                nav = TvRequestPageNav.None,
                state = RequestDetailUiState.Ready(detail),
                events = emptyFlow<ModerationEvent>(),
                given =
                    TvRequestDetailActions(
                        onRetry = {},
                        onOpenInBinge = null,
                        onApprove = {},
                        onRetryRequest = {},
                        onDecline = {},
                        onRemove = {},
                        onBlock = {},
                        onSetMediaStatus = { _, _, _ -> },
                    ),
                run = TvActionRun(),
                onChanged = {},
            )
        }
    }

    /** A handled request with every fact, a season and a download, and long values where the sheet has the least room for them. */
    @Composable
    private fun HandledPage() {
        val handled =
            settledDetail().copy(
                item = settledDetail().item.copy(id = 2),
                actions = RequestActions(canRemove = true),
                destination =
                    RequestDestination(
                        serverName = "Sonarr, the family server in the upstairs study",
                        profileName = "Ultra-HD 2160p (Remux and WEB-DL, Dolby Vision)",
                        rootFolder = "/mnt/media/television/children/animated-series-with-a-very-long-folder-name",
                        tags = listOf("kids", "weekend", "do-not-delete", "rewatch"),
                    ),
                seasons = listOf(SeasonState(number = 1, name = null, episodeCount = 8, status = SeerrMediaStatusCode.Available)),
                downloads =
                    listOf(
                        DetailDownload("Severance S01E02 2160p WEB-DL", fraction = 0.42f, totalBytes = 4_500_000_000L, etaMinutes = 35),
                    ),
            )
        SheetFrame {
            TvRequestPages(
                page = TvRequestPageName(2),
                nav = TvRequestPageNav.None,
                state = RequestDetailUiState.Ready(handled),
                events = emptyFlow<ModerationEvent>(),
                given =
                    TvRequestDetailActions(
                        onRetry = {},
                        onOpenInBinge = null,
                        onApprove = {},
                        onRetryRequest = {},
                        onDecline = {},
                        onRemove = {},
                        onBlock = {},
                        onSetMediaStatus = { _, _, _ -> },
                    ),
                run = TvActionRun(),
                onChanged = {},
            )
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun PageHandledWithEveryFact() = HandledPage()

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun PageHandledWithEveryFactLargestText() = HandledPage()

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RootWithNoRequests() = Root(emptyList())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RootWithOneRequest() = Root(listOf(request(1, "ana")))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun RootWithSeveralRequests() = Root(several())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun RootWithSeveralRequestsLargeText() = Root(several())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun PageAsModerator() = Page(RequestActions(canApprove = true, canDecline = true, canBlock = true, canRemove = true))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun PageAsModeratorLargeText() = Page(RequestActions(canApprove = true, canDecline = true, canBlock = true, canRemove = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun PageAsRequester() = Page(RequestActions(canRemove = true))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun PageAsRequesterLargeText() = Page(RequestActions(canRemove = true))
}

@Composable
private fun SheetFrame(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd), content = content)
    }
}
