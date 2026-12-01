package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.component.TvSideSheetStepFocus
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.discover.title.isInLibrary
import com.cooper.binge.companion.seerr.ui.discover.title.labelRes
import com.cooper.binge.companion.seerr.ui.discover.title.noteRes
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** What a title's status sheet offers beyond saying where the title stands, in the order the rows are drawn. */
internal enum class TvStatusRow { RequestRemaining, RequestFourK, Unblock }

/** Everything the status sheet says: the title, where it stands, and what its account may still ask of it. */
internal class TvStatusFacts(
    val title: String,
    val state: TitleState,
    val canRequest: Boolean,
    val requestCount: Int,
    val fourKOpen: Boolean,
    val remainingOpen: Boolean,
    val mayUnblock: Boolean,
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
    )

/**
 * Where a title stands, as a side sheet: its state in words, the reason a request is or is not on offer, and a row for each thing the
 * account may do about it. Close is always there, so the sheet never opens with nothing to press.
 */
@Composable
internal fun ColumnScope.TvTitleStatusSheet(
    facts: TvStatusFacts,
    entryFocus: FocusRequester,
    onRow: (TvStatusRow) -> Unit,
    onClose: () -> Unit,
) {
    val rows = facts.rows()
    TvSideSheetTitle(facts.title)
    TvSideSheetBody(stringResource(facts.state.labelRes(facts.canRequest)))
    facts.note()?.let { TvSideSheetBody(stringResource(it)) }
    if (facts.requestCount > 1) TvSideSheetBody(stringResource(DiscoverR.string.title_sheet_requests, facts.requestCount))
    TvSideSheetRows {
        rows.forEachIndexed { index, row ->
            TvSideSheetRow(
                label = stringResource(row.labelRes()),
                onClick = { onRow(row) },
                modifier = if (index == 0) Modifier.focusRequester(entryFocus) else Modifier,
            )
        }
        TvSideSheetRow(
            label = stringResource(R.string.tv_sheet_close),
            onClick = onClose,
            modifier = if (rows.isEmpty()) Modifier.focusRequester(entryFocus) else Modifier,
        )
    }
    TvSideSheetStepFocus(entryFocus)
}

private fun TvStatusRow.labelRes() =
    when (this) {
        TvStatusRow.RequestRemaining -> DiscoverR.string.title_sheet_request_remaining
        TvStatusRow.RequestFourK -> DiscoverR.string.request_sheet_submit_4k
        TvStatusRow.Unblock -> UiR.string.blocklist_unblock
    }

/** The status sheet's one page. */
private const val STATUS_PAGE_ROOT = "status"

/**
 * The status sheet over the page. It closes through its closer, so focus goes back to the page's primary, and Back closes it and nothing
 * under it. A request row hands the page to the request sheet, which closes this one itself; Unblock closes it through the closer.
 */
@Composable
internal fun TvStatusOverlay(
    facts: TvStatusFacts,
    restoreTo: FocusRequester,
    onRow: (TvStatusRow) -> Unit,
    onClosed: () -> Unit,
) {
    val closer = rememberTvOverlayCloser(restoreTo = restoreTo, onClose = onClosed)
    TvSideSheetStack(root = STATUS_PAGE_ROOT, onDismissRequest = closer::close, closer = closer) {
        val entryFocus = remember { FocusRequester() }
        TvTitleStatusSheet(
            facts = facts,
            entryFocus = entryFocus,
            onRow = { row ->
                // Unblock changes the page through the view model, which drops this sheet by state; closing through the closer first is
                // what hands focus back to the primary. The request rows hand over to the request sheet, which restores it itself.
                if (row == TvStatusRow.Unblock) closer.close()
                onRow(row)
            },
            onClose = closer::close,
        )
    }
}
