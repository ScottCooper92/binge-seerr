package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.component.TvOptionRow
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.binge.designsystem.tv.component.TvTextField
import com.cooper.binge.companion.seerr.handoff.TitleReportLink
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.handoff.ReportTitleUiState
import com.cooper.binge.companion.seerr.ui.handoff.ReportTitleViewModel
import com.cooper.binge.companion.seerr.ui.requests.IssueReport
import com.cooper.binge.companion.seerr.ui.requests.IssueType
import com.cooper.binge.companion.seerr.ui.requests.icon
import com.cooper.binge.companion.seerr.ui.requests.labelRes
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.tv.ArriveOnRows
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** The title a report is about: Seerr's media type for it and its TMDB id. */
internal class TvReportTarget(
    val mediaType: String,
    val tmdbId: Int,
)

/** The rows focus lands on: the message while the form is up, and Close or Try again where there is nothing to type into. */
private const val MESSAGE_ROW = "report-message"
private const val CLOSE_ROW = "report-close"
private const val RETRY_ROW = "report-retry"
private const val SEND_ROW = "report-send"

/**
 * Report an issue on a title, as a page of the status sheet, over the phone's report view model: the kind, a message typed with the remote,
 * and Send. A send that fails stays on the page with the cause, and the Send row is the retry, and a sent one says so in place with Close, so the page is never
 * left without a button to press. Where the server or the account does not take reports, the page says so.
 */
@Composable
internal fun ColumnScope.TvTitleReportPage(
    target: TvReportTarget,
    rows: TvSheetRows,
    onClose: () -> Unit,
) {
    val viewModel =
        hiltViewModel<ReportTitleViewModel, ReportTitleViewModel.Factory>(
            key = "tv-report-${target.mediaType}-${target.tmdbId}",
            creationCallback = { factory ->
                factory.create(TitleReportLink("", target.mediaType, target.tmdbId, is4k = false, ownServer = true))
            },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The view model belongs to the title's entry and outlives this page, so leaving the page, by Close, Back or the sheet closing,
    // is what comes back to an empty form for another report. A send still in flight is left alone.
    DisposableEffect(viewModel) { onDispose(viewModel::dismiss) }
    TvReportPageContent(state = state, rows = rows, onSend = viewModel::send, onRetry = viewModel::dismiss, onClose = onClose)
}

/** [TvTitleReportPage]'s body over a state, so a frame or a test can draw each. [onRetry] runs the check again where it failed. */
@Composable
internal fun ColumnScope.TvReportPageContent(
    state: ReportTitleUiState,
    rows: TvSheetRows,
    onSend: (IssueType, String) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    TvSideSheetTitle(stringResource(UiR.string.issue_report_title))
    when (state) {
        ReportTitleUiState.Loading -> TvSideSheetBody(stringResource(DiscoverR.string.report_title_checking))
        is ReportTitleUiState.Ready -> TvReportForm(state, rows, onSend, onClose)
        ReportTitleUiState.CannotReport -> TvReportNote(stringResource(DiscoverR.string.report_title_cannot_report), rows, onClose)
        is ReportTitleUiState.NotTracked ->
            TvReportNote(stringResource(DiscoverR.string.report_title_not_tracked, state.title), rows, onClose)
        is ReportTitleUiState.Error ->
            TvReportNote(stringResource(state.error.messageRes()), rows, onClose, onRetry = onRetry)
        // A session the server rejects reads as signed out here too; DifferentServer is a scanned code's case and cannot arise. Both close.
        is ReportTitleUiState.DifferentServer, ReportTitleUiState.SignedOut ->
            TvReportNote(stringResource(SeerrError.NotConnected.messageRes()), rows, onClose)
    }
}

@Composable
private fun ColumnScope.TvReportNote(
    message: String,
    rows: TvSheetRows,
    onClose: () -> Unit,
    onRetry: (() -> Unit)? = null,
) {
    TvSideSheetBody(message)
    TvSideSheetRows {
        onRetry?.let {
            TvSideSheetRow(label = stringResource(UiR.string.action_try_again), onClick = it, modifier = rows.modifier(RETRY_ROW))
        }
        TvSideSheetRow(label = stringResource(DiscoverR.string.report_title_close), onClick = onClose, modifier = rows.modifier(CLOSE_ROW))
    }
    ArriveOnRows(rows, if (onRetry != null) RETRY_ROW else CLOSE_ROW)
}

@Composable
private fun ColumnScope.TvReportForm(
    state: ReportTitleUiState.Ready,
    rows: TvSheetRows,
    onSend: (IssueType, String) -> Unit,
    onClose: () -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(IssueType.Video) }
    var message by rememberSaveable { mutableStateOf("") }
    val report = state.report
    val sent = report == IssueReport.Sent
    val sending = report == IssueReport.Sending
    TvSideSheetBody(if (state.is4k) stringResource(DiscoverR.string.report_title_version_4k, state.title) else state.title)
    TvSideSheetRows {
        IssueType.entries.forEach { candidate ->
            TvOptionRow(
                label = stringResource(candidate.labelRes()),
                selected = candidate == type,
                onClick = { if (!sent && !sending) type = candidate },
                icon = candidate.icon(),
            )
        }
        TvTextField(
            value = message,
            onValueChange = { message = it },
            label = stringResource(UiR.string.issue_report_message),
            placeholder = stringResource(UiR.string.issue_message_placeholder),
            enabled = !sent && !sending,
            fillWidth = true,
            modifier = rows.modifier(MESSAGE_ROW),
        )
    }
    // A send, not a change saved as it is made: the heading says so, and the Send row below is the retry. The failure and its cause
    // are pinned with the Send row, outside the scrolling rows, so a failed send always shows why at any font size.
    TvSaveStatus(
        status = if (report is IssueReport.Failed) SaveStatus.Failed else SaveStatus.Idle,
        onRetry = {},
        failedText = stringResource(UiR.string.issue_report_send_failed),
        showRetry = false,
    )
    if (report is IssueReport.Failed) TvSideSheetBody(stringResource(report.error.messageRes()))
    if (sent) TvSideSheetBody(stringResource(UiR.string.issue_report_sent))
    // The Send row (Close once sent) is pinned below the scrolling rows, so it is on screen at any font size and the kind and message
    // scroll above it.
    if (sent) {
        TvSideSheetRow(
            label = stringResource(DiscoverR.string.report_title_close),
            onClick = onClose,
            modifier = rows.modifier(CLOSE_ROW),
        )
    } else {
        // Kept focusable while it sends so focus is not dropped from under the press; the view model ignores a second send.
        // It says "Sending…" meanwhile, so a slow server does not look like a press that did nothing.
        TvSideSheetRow(
            label = stringResource(if (sending) UiR.string.issue_report_sending else UiR.string.issue_report_send),
            onClick = { onSend(type, message) },
            enabled = message.isNotBlank() || sending,
            modifier = rows.modifier(SEND_ROW),
        )
    }
    ArriveOnRows(rows, if (sent) CLOSE_ROW else MESSAGE_ROW)
}
