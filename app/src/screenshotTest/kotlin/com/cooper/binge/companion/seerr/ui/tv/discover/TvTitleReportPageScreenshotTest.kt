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
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.handoff.ReportTitleUiState
import com.cooper.binge.companion.seerr.ui.requests.IssueReport
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows

/**
 * The report page of a title's status sheet, drawn from its state without the view model: the form, a send in flight, a send that
 * failed, a sent report, and the notes that stand where the account or the server cannot take one.
 */
class TvTitleReportPageScreenshotTest {
    private fun ready(report: IssueReport = IssueReport.Idle) =
        ReportTitleUiState.Ready(title = "Hero Movie", is4k = false, mediaId = 5, report = report)

    @Composable
    private fun Page(state: ReportTitleUiState) {
        Box(Modifier.fillMaxSize()) {
            TvSideSheetPanel(modifier = Modifier.align(Alignment.CenterEnd)) {
                ReportPage(state)
            }
        }
    }

    @Composable
    private fun ColumnScope.ReportPage(state: ReportTitleUiState) {
        TvReportPageContent(state = state, rows = TvSheetRows.None, onSend = { _, _ -> }, onRetry = {}, onClose = {})
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Form() = Page(ready())

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FormLargeText() = Page(ready())

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Checking() = Page(ReportTitleUiState.Loading)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Sending() = Page(ready(IssueReport.Sending))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() = Page(ready(IssueReport.Failed(SeerrError.Unreachable)))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun FailedLargeText() = Page(ready(IssueReport.Failed(SeerrError.Unreachable)))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Sent() = Page(ready(IssueReport.Sent))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun CannotReport() = Page(ReportTitleUiState.CannotReport)

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun NotTracked() = Page(ReportTitleUiState.NotTracked("Hero Movie"))

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Error() = Page(ReportTitleUiState.Error(SeerrError.Unreachable))

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun ErrorLargeText() = Page(ReportTitleUiState.Error(SeerrError.Unreachable))

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun FormLargestText() = Page(ready())

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun FailedLargestText() = Page(ready(IssueReport.Failed(SeerrError.Unreachable)))

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun SentLargestText() = Page(ready(IssueReport.Sent))

    @PreviewTest
    @SeerrTvLargestFontScreenPreviews
    @Composable
    fun ErrorLargestText() = Page(ReportTitleUiState.Error(SeerrError.Unreachable))
}
