package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.component.TvSideSheetPanel
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.util.requestDetail
import com.cooper.binge.companion.seerr.util.requestItem

/**
 * A pending request's decision sheet: for a moderator, for a requester who may not decide it, and with a decision's answer showing in
 * place. Each at the standard size and at large text. The sheet's scrim and focus trap are the modal half and are not framed.
 */
class TvRequestDecisionSheetScreenshotTest {
    @Composable
    private fun Sheet(
        actions: RequestActions,
        status: SaveStatus = SaveStatus.Idle,
    ) {
        val detail = requestDetail(item = requestItem(status = SeerrRequestStatusCode.Pending), actions = actions)
        val run = remember { TvActionRun(status) }
        Box(Modifier.fillMaxSize()) {
            TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) {
                TvRequestDecisionPage(
                    nav = TvRequestPageNav.None,
                    state = RequestDetailUiState.Ready(detail),
                    run = run,
                    actions = TvDecisionActions(onDismiss = {}, onRetry = {}, onApprove = {}, onDecline = {}, onOpenTitle = {}),
                )
            }
        }
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AsModerator() = Sheet(RequestActions(canApprove = true, canDecline = true))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun AsModeratorLargeText() = Sheet(RequestActions(canApprove = true, canDecline = true))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AsRequester() = Sheet(RequestActions())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ApproveFailedInPlace() = Sheet(RequestActions(canApprove = true, canDecline = true), SaveStatus.Failed)
}
