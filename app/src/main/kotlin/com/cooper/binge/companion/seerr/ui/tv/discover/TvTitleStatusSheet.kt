package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.formatRanges
import com.binge.designsystem.formatRelativeOrAbsolute
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.component.TvSideSheetStep
import com.binge.designsystem.tv.component.rememberTvSideSheetStackState
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.title.TitleRequest
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.discover.title.isInLibrary
import com.cooper.binge.companion.seerr.ui.discover.title.labelRes
import com.cooper.binge.companion.seerr.ui.discover.title.noteRes
import com.cooper.binge.companion.seerr.ui.requests.LocalRequestDetail
import com.cooper.binge.companion.seerr.ui.requests.RequestSummary
import com.cooper.binge.companion.seerr.ui.state.labelRes
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.requests.TvReportOnPhoneStep
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPageName
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPageNav
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPagesBound
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestRuns
import com.cooper.binge.companion.seerr.ui.tv.toSheetRows
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** What a title's status sheet offers beyond saying where the title stands, in the order the rows are drawn. */
internal enum class TvStatusRow { RequestRemaining, RequestFourK, Unblock, Report }

/** Everything the status sheet says: the title, where it stands, and what its account may still ask of it. */
internal class TvStatusFacts(
    val title: String,
    val state: TitleState,
    val canRequest: Boolean,
    val requestCount: Int,
    val fourKOpen: Boolean,
    val remainingOpen: Boolean,
    val mayUnblock: Boolean,
    /** The title's requests, as the sheet lists them: newest first, each opening its own page. Empty draws no rows. */
    val requests: List<RequestSummary> = emptyList(),
    /** The title as a report names it, where the account may report on it; null draws no Report row. */
    val report: TvReportTarget? = null,
    /** The line under the title in the header, the one the request sheet shows for the same title. */
    val meta: String? = null,
)

/**
 * The sentence under the state, or null where there is none to say. A pending title with a request on file opens this sheet from the
 * primary, and the phone's "another user requested this title" would then be wrong of the viewer's own request, so it says nothing there.
 */
internal fun TvStatusFacts.note(): Int? = if (state == TitleState.Requested && requestCount > 0) null else state.noteRes(canRequest)

/**
 * The rows the sheet holds, as the phone's status sheet offers them: more seasons or 4K only once the title is in the library, and Unblock
 * only on a blocklisted title the account may unblock. Empty is a sheet that says where the title stands and offers nothing.
 */
internal fun TvStatusFacts.rows(): List<TvStatusRow> =
    listOfNotNull(
        TvStatusRow.RequestRemaining.takeIf { remainingOpen && state.isInLibrary() },
        TvStatusRow.RequestFourK.takeIf { fourKOpen && state.isInLibrary() },
        TvStatusRow.Unblock.takeIf { mayUnblock && state == TitleState.Blocklisted },
        TvStatusRow.Report.takeIf { report != null },
    )

/**
 * Where a title stands, as a side sheet: the header the request sheet starts with, its state in words, the reason a request is or is not on
 * offer, and a row for each thing the account may do about it. Back closes the sheet, so Close is a row only where nothing else can take
 * focus: no request to open and nothing to do.
 */
@Composable
internal fun ColumnScope.TvTitleStatusSheet(
    facts: TvStatusFacts,
    rows: TvSheetRows,
    onRow: (TvStatusRow) -> Unit,
    onClose: () -> Unit,
    onOpenRequest: (RequestSummary) -> Unit = {},
    server: TvRequestServerState = TvRequestServerState.Loading,
) {
    val offered = facts.rows()
    val needsClose = offered.isEmpty() && facts.requests.isEmpty()
    TvTitleSheetHeader(facts.title, facts.meta, server)
    TvSideSheetBody(stringResource(facts.state.labelRes(facts.canRequest)))
    facts.note()?.let { TvSideSheetBody(stringResource(it)) }
    if (facts.requestCount > 1 && facts.requests.isEmpty()) {
        TvSideSheetBody(stringResource(DiscoverR.string.title_sheet_requests, facts.requestCount))
    }
    TvSideSheetRows {
        val now = remember { System.currentTimeMillis() }
        facts.requests.sortedByDescending { it.id }.forEach { request ->
            TvSideSheetRow(
                label = request.requestedBy ?: stringResource(UiR.string.requests_requester_unknown),
                icon = Icons.Filled.Person,
                supportingText = request.line(now),
                onClick = { onOpenRequest(request) },
                modifier = rows.modifier(requestRowKey(request.id)),
                opensPage = true,
            )
        }
        offered.forEach { row ->
            TvSideSheetRow(
                label = stringResource(row.labelRes()),
                icon = row.icon(),
                onClick = { onRow(row) },
                modifier = rows.modifier(row.name),
                opensPage = row == TvStatusRow.Report,
            )
        }
        if (needsClose) {
            TvSideSheetRow(
                label = stringResource(R.string.tv_sheet_close),
                onClick = onClose,
                modifier = rows.modifier(CLOSE_ROW),
            )
        }
    }
    KeepFocusWhenCloseToggles(needsClose, rows)
}

/**
 * Rows that arrive or leave while the sheet is open swap Close for them or back, and the row that held focus leaves with it. Focus then
 * goes to the page's first row again; a page that opens, or is returned to, is left to the stack.
 */
@Composable
private fun KeepFocusWhenCloseToggles(
    needsClose: Boolean,
    rows: TvSheetRows,
) {
    var drawnWithClose by remember { mutableStateOf(needsClose) }
    LaunchedEffect(needsClose) {
        if (needsClose != drawnWithClose) {
            drawnWithClose = needsClose
            rows.focusEntry()
        }
    }
}

/**
 * The title's requests as the sheet lists them. The newest one's page names who asked and when for the others too; a request it does not
 * name, as one the title has since lost does not appear, is listed by what the title itself says, and one the title no longer holds is not.
 */
@Composable
internal fun rememberStatusRequests(requests: List<TitleRequest>): List<RequestSummary> {
    val newest = requests.maxOfOrNull { it.id }
    val known =
        newest
            ?.let { LocalRequestDetail.current(it) }
            ?.summaries()
            .orEmpty()
            .associateBy { it.id }
    return requests.map { known[it.id] ?: RequestSummary(it.id, it.status, it.requestedBy, it.requestedAtMillis, it.is4k, emptyList()) }
}

/** The key of a request's row, which is also the name of the page it opens. */
internal fun requestRowKey(requestId: Int): String = TvRequestPageName(requestId).name

/** What a request's row says under who asked: where it stands, its version and seasons, and when it was made. */
@Composable
private fun RequestSummary.line(now: Long): String? =
    listOfNotNull(
        status?.let { stringResource(it.labelRes()) },
        stringResource(UiR.string.settings_service_4k).takeIf { is4k },
        seasonNumbers.takeIf { it.isNotEmpty() }?.let { pluralStringResource(UiR.plurals.requests_seasons, it.size, it.formatRanges()) },
        formatRelativeOrAbsolute(requestedAtMillis, now),
    ).joinToString(stringResource(UiR.string.hub_meta_separator)).ifBlank { null }

private fun TvStatusRow.icon() =
    when (this) {
        TvStatusRow.RequestRemaining, TvStatusRow.RequestFourK -> Icons.Filled.Add
        TvStatusRow.Unblock -> Icons.Filled.LockOpen
        TvStatusRow.Report -> Icons.Filled.ReportProblem
    }

private fun TvStatusRow.labelRes() =
    when (this) {
        TvStatusRow.RequestRemaining -> DiscoverR.string.title_sheet_request_remaining
        TvStatusRow.RequestFourK -> DiscoverR.string.request_sheet_submit_4k
        TvStatusRow.Unblock -> UiR.string.blocklist_unblock
        TvStatusRow.Report -> UiR.string.issue_report_title
    }

/** The Close row's key: the page's only row when there is nothing to open and nothing to do. */
private const val CLOSE_ROW = "close"

/** The status sheet's root page, and the report page that Report opens over it. */
private const val STATUS_PAGE_ROOT = "status"
private const val REPORT_PAGE = "report"

/**
 * The status sheet over the page, and the pages of its requests. It closes through its closer, so focus goes back to the page's primary,
 * and Back from the list closes it and nothing under it; Back from a request's page returns to its row. Unblock closes it through the
 * closer. [onChanged] runs when a request's moderation has answered, so the title can read what it now holds. [requestPage] draws a
 * request's pages, over its own view model. [runs] is held above the stack, so a status outlives the page that started it.
 */
@Composable
internal fun TvStatusOverlay(
    facts: TvStatusFacts,
    restoreTo: FocusRequester,
    onRow: (TvStatusRow) -> Unit,
    onClosed: () -> Unit,
    onChanged: () -> Unit = {},
    /** The request whose page the sheet opens on, where the title holds it: a link to one request. Null opens the list. */
    startRequestId: Int? = null,
    runs: TvRequestRuns = remember { TvRequestRuns() },
    requestPage: @Composable ColumnScope.(page: TvRequestPageName, nav: TvRequestPageNav) -> Unit = { page, nav ->
        TvRequestPagesBound(page, nav, runs, onChanged)
    },
    /** What the header says of the server, and where the report code is written: read once for the title's sheets. */
    server: TvRequestServerState = TvRequestServerState.Loading,
) {
    val closer = rememberTvOverlayCloser(restoreTo = restoreTo, onClose = onClosed)
    val start =
        startRequestId
            ?.takeIf { id -> facts.requests.any { it.id == id } }
            ?.let {
                listOf(TvSideSheetStep(STATUS_PAGE_ROOT), TvSideSheetStep(requestRowKey(it), openedBy = requestRowKey(it)))
            }.orEmpty()
    val stackState = rememberTvSideSheetStackState(STATUS_PAGE_ROOT, start)
    TvSideSheetStack(state = stackState, onDismissRequest = closer::close, closer = closer) { nav ->
        val request = TvRequestPageName.parse(nav.page)
        if (nav.page == REPORT_PAGE && facts.report != null) {
            TvReportOnPhoneStep(
                webUrl = facts.report.code,
                serverName = facts.report.serverName,
                title = facts.title,
                is4k = facts.report.is4k,
                rows = nav.toSheetRows(),
            )
        } else if (request != null) {
            requestPage(request, TvRequestPageNav(nav.toSheetRows(), nav::push, nav::pop))
        } else {
            TvTitleStatusSheet(
                facts = facts,
                rows = nav.toSheetRows(),
                onRow = { row ->
                    if (row == TvStatusRow.Report) {
                        nav.push(REPORT_PAGE, openedBy = TvStatusRow.Report.name)
                    } else {
                        // Unblock changes the page through the view model, which drops this sheet by state; closing through the closer first
                        // is what hands focus back to the primary.
                        if (row == TvStatusRow.Unblock) closer.close()
                        onRow(row)
                    }
                },
                onClose = closer::close,
                server = server,
                onOpenRequest = { nav.push(requestRowKey(it.id), openedBy = requestRowKey(it.id)) },
            )
        }
    }
}
