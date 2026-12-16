package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.formatRelativeOrAbsolute
import com.binge.designsystem.tv.component.TvInfoCard
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetReadout
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.requests.ModerationEvent
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.isError
import com.cooper.binge.companion.seerr.ui.requests.labelRes
import com.cooper.binge.companion.seerr.ui.requests.statusChip
import com.cooper.binge.companion.seerr.ui.tv.SaveStatusLine
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestServerState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleSheetHeader
import com.cooper.binge.companion.seerr.ui.tv.rememberTvActionRun
import com.cooper.binge.companion.seerr.ui.tv.toSheetRows
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/** What the decision sheet may ask of its host: close, read the request again, decide it, and open its title. */
internal class TvDecisionActions(
    val onDismiss: () -> Unit,
    val onRetry: () -> Unit,
    val onApprove: () -> Unit,
    val onDecline: () -> Unit,
    val onOpenTitle: () -> Unit,
)

private const val PAGE_DECISION = "decision"
private const val PAGE_DECLINE = "decline"
private const val PAGE_WAITING = "waiting"
private const val ROW_APPROVE = "approve"
private const val ROW_OPEN_TITLE = "open-title"
private const val ROW_DECLINE = "decline"
private const val ROW_CONFIRM = "confirm"
private const val ROW_KEEP = "keep"
private const val ROW_RETRY = "retry"

/**
 * A pending request's decision, as a small side sheet over the Requests tab: who asked and when on a details card, then Approve, Open title and Decline.
 * Decline asks first, on a page of the sheet, and the answer to either decision stands in place under the title until the user acts again;
 * nothing is said in a snackbar. What the viewer may decide is the request's own `actions`, as the request's page reads them.
 * [initialStatus] is a status already showing, for a frame.
 */
@Composable
internal fun TvRequestDecisionSheet(
    state: RequestDetailUiState,
    actions: TvDecisionActions,
    modifier: Modifier = Modifier,
    events: Flow<ModerationEvent> = emptyFlow(),
    closer: TvOverlayCloser? = null,
    initialStatus: SaveStatus = SaveStatus.Idle,
    server: TvRequestServerState = TvRequestServerState.Loading,
) {
    val run = rememberTvActionRun(events, initialStatus) { settle(failed = it.isError()) }
    val ready = state as? RequestDetailUiState.Ready
    // Held here, not in the decision page, which the Decline page replaces and returns to. It is the actions a decision was made against.
    val refocus = remember { mutableStateOf<RequestActions?>(null) }
    val failed = state is RequestDetailUiState.Error || (state is RequestDetailUiState.Seeded && state.error != null)
    TvSideSheetStack(
        root = if (ready != null) PAGE_DECISION else PAGE_WAITING,
        onDismissRequest = actions.onDismiss,
        modifier = modifier,
        closer = closer,
    ) { nav ->
        val pages = TvRequestPageNav(nav.toSheetRows(), nav::push, nav::pop)
        when {
            ready == null -> TvDecisionWaiting(pages, failed, actions.onRetry)
            nav.page == PAGE_DECLINE -> TvDecisionDeclineAsk(pages, ready.detail.actions, run, actions, refocus)
            else -> TvRequestDecisionPage(pages, ready, run, actions, refocus, server)
        }
    }
}

@Composable
private fun ColumnScope.TvDecisionWaiting(
    nav: TvRequestPageNav,
    failed: Boolean,
    onRetry: () -> Unit,
) {
    TvSideSheetTitle(stringResource(AdminR.string.request_open_title))
    if (failed) {
        TvSideSheetRows {
            TvSideSheetRow(
                label = stringResource(UiR.string.action_try_again),
                icon = Icons.Filled.Refresh,
                onClick = onRetry,
                modifier = nav.rows.modifier(ROW_RETRY),
            )
        }
    } else {
        TvSideSheetRows {
            TvSideSheetReadout(label = stringResource(DesR.string.cd_list_item_loading), icon = Icons.Filled.Schedule)
        }
    }
}

/** The decision page: who asked and when on a card, then Approve, Open title and Decline. The card is not a row: the page opens on Approve. A frame draws it alone, with [TvRequestPageNav.None]. */
@Composable
internal fun ColumnScope.TvRequestDecisionPage(
    nav: TvRequestPageNav,
    state: RequestDetailUiState.Ready,
    run: TvActionRun,
    actions: TvDecisionActions,
    refocus: MutableState<RequestActions?> = remember { mutableStateOf(null) },
    server: TvRequestServerState = TvRequestServerState.Loading,
) {
    val detail = state.detail
    val item = detail.item
    // A decision that lands takes its own row away with the request's permission to decide it, and the focus that row held with it (#801).
    val latestNav by rememberUpdatedState(nav)
    LaunchedEffect(detail.actions) {
        val decidedAgainst = refocus.value
        if (decidedAgainst != null && decidedAgainst != detail.actions) {
            refocus.value = null
            latestNav.rows.focusEntry()
        }
    }
    val idle = !state.isActing && run.status != SaveStatus.Saving
    // The card above the actions takes focus when the row that held it goes, so the page names the row it opens on and returns to.
    nav.rows.arriveAt(if (detail.actions.canApprove) ROW_APPROVE else ROW_OPEN_TITLE)
    TvTitleSheetHeader(item.title ?: stringResource(item.mediaType.labelRes()), item.year, server)
    TvSideSheetBody(stringResource(item.statusChip().labelRes))
    run.SaveStatusLine(nav.rows)
    TvSideSheetRows {
        TvInfoCard(
            title = item.requestedBy ?: stringResource(UiR.string.requests_requester_unknown),
            lines = listOfNotNull(formatRelativeOrAbsolute(item.requestedAtMillis, state.now)),
            icon = Icons.Filled.Person,
        )
        if (detail.actions.canApprove) {
            TvSideSheetRow(
                label = stringResource(R.string.tv_detail_approve),
                icon = Icons.Filled.Check,
                onClick = {
                    if (idle) {
                        refocus.value = detail.actions
                        run.run(ROW_APPROVE, actions.onApprove)
                    }
                },
                modifier = nav.rows.modifier(ROW_APPROVE),
            )
        }
        TvSideSheetRow(
            label = stringResource(AdminR.string.request_open_title),
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            onClick = actions.onOpenTitle,
            modifier = nav.rows.modifier(ROW_OPEN_TITLE),
        )
        if (detail.actions.canDecline) {
            TvSideSheetRow(
                label = stringResource(R.string.tv_detail_decline),
                icon = Icons.Filled.Close,
                onClick = { nav.push(PAGE_DECLINE, ROW_DECLINE) },
                modifier = nav.rows.modifier(ROW_DECLINE),
                opensPage = true,
            )
        }
    }
}

/** Decline's question, a page of the sheet: Keep takes focus, so a press that was not meant to decline declines nothing. */
@Composable
private fun ColumnScope.TvDecisionDeclineAsk(
    nav: TvRequestPageNav,
    current: RequestActions,
    run: TvActionRun,
    actions: TvDecisionActions,
    refocus: MutableState<RequestActions?>,
) {
    TvSideSheetTitle(stringResource(AdminR.string.request_decline_confirm_title))
    TvSideSheetBody(stringResource(AdminR.string.request_decline_confirm_message))
    TvSideSheetRows {
        TvSideSheetRow(
            label = stringResource(DesR.string.action_cancel),
            icon = Icons.Filled.Close,
            onClick = nav.pop,
            modifier = nav.rows.modifier(ROW_KEEP),
        )
        TvSideSheetRow(
            label = stringResource(R.string.tv_detail_decline),
            icon = Icons.Filled.Check,
            onClick = {
                refocus.value = current
                run.run(ROW_DECLINE, actions.onDecline)
                nav.pop()
            },
            modifier = nav.rows.modifier(ROW_CONFIRM),
        )
    }
}
