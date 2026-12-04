package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.icon
import com.cooper.binge.companion.seerr.ui.requests.text
import com.cooper.binge.companion.seerr.ui.tv.TvWatchHandOff
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * What a viewer may do to a request from the TV, in the order its page offers them: the decisions first, the destructive
 * ones last, block (reversible) before remove (irreversible). [sheet] is what the action opens over the page, if anything.
 */
internal enum class TvRequestAction(
    val sheet: DetailSheet? = null,
    val isDecision: Boolean = false,
    val destructive: Boolean = false,
) {
    Retry(isDecision = true),
    Approve(isDecision = true),
    Decline(isDecision = true),
    OpenInMediaServer,
    Edit(sheet = DetailSheet.Edit),
    MarkAs(sheet = DetailSheet.MarkAs),
    Report(sheet = DetailSheet.Report),
    OpenInBinge,
    Block(sheet = DetailSheet.Block, destructive = true),
    Remove(sheet = DetailSheet.Remove, destructive = true),
}

/**
 * The actions this request offers on TV. They are a deliberate subset of the phone's (#1036): moderate, edit the
 * request, mark the title's state, open the title in the media server's TV app where one is installed, and hand an
 * issue report to the phone. A request's tags, its requester and the title's other requests stay on the phone.
 */
internal fun availableRequestActions(
    detail: RequestDetail,
    canEdit: Boolean,
    canOpenInMediaServer: Boolean,
    canOpenInBinge: Boolean,
): List<TvRequestAction> {
    val allowed = detail.actions
    return TvRequestAction.entries.filter { action ->
        when (action) {
            TvRequestAction.Retry -> allowed.canRetry
            TvRequestAction.Approve -> allowed.canApprove
            TvRequestAction.Decline -> allowed.canDecline
            TvRequestAction.OpenInMediaServer -> canOpenInMediaServer
            TvRequestAction.Edit -> detail.canEdit && canEdit
            TvRequestAction.MarkAs -> detail.media?.let { it.canSetStatus && it.instances.isNotEmpty() } == true
            TvRequestAction.Report -> detail.canReportIssue && detail.mediaId != null
            TvRequestAction.OpenInBinge -> canOpenInBinge
            TvRequestAction.Block -> allowed.canBlock
            TvRequestAction.Remove -> allowed.canRemove
        }
    }
}

/** One action as the request's page offers it, as a row. */
internal class TvRequestActionItem(
    val action: TvRequestAction,
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
internal fun actionItem(
    action: TvRequestAction,
    detail: RequestDetail,
    actions: TvRequestDetailActions,
    onOpenSheet: (DetailSheet) -> Unit,
): TvRequestActionItem {
    val openSheet = { sheet: DetailSheet -> { onOpenSheet(sheet) } }
    return when (action) {
        TvRequestAction.Retry ->
            TvRequestActionItem(
                action,
                stringResource(UiR.string.action_try_again),
                Icons.Filled.Refresh,
                actions.onRetryRequest,
            )
        TvRequestAction.Approve ->
            TvRequestActionItem(
                action,
                stringResource(R.string.tv_detail_approve),
                Icons.Filled.Check,
                actions.onApprove,
            )
        TvRequestAction.Decline ->
            TvRequestActionItem(action, stringResource(R.string.tv_detail_decline), Icons.Filled.Close) { actions.onDecline(false) }
        TvRequestAction.OpenInMediaServer ->
            watchActionItem(action, actions.onOpenInMediaServer, openSheet(DetailSheet.Watch))
        TvRequestAction.Edit ->
            TvRequestActionItem(action, stringResource(R.string.tv_detail_edit), Icons.Filled.Edit, openSheet(DetailSheet.Edit))
        TvRequestAction.MarkAs ->
            TvRequestActionItem(action, stringResource(AdminR.string.media_mark_as), Icons.Filled.Done, openSheet(DetailSheet.MarkAs))
        TvRequestAction.Report ->
            TvRequestActionItem(
                action,
                stringResource(UiR.string.issue_report_title),
                Icons.Filled.ReportProblem,
                openSheet(DetailSheet.Report),
            )
        TvRequestAction.OpenInBinge ->
            TvRequestActionItem(
                action,
                stringResource(AdminR.string.request_open_binge),
                Icons.AutoMirrored.Filled.OpenInNew,
                actions.onOpenInBinge ?: {},
            )
        TvRequestAction.Block ->
            TvRequestActionItem(
                action,
                stringResource(R.string.tv_detail_block),
                Icons.Filled.Block,
                openSheet(DetailSheet.Block),
            )
        TvRequestAction.Remove ->
            TvRequestActionItem(action, stringResource(R.string.tv_detail_remove), Icons.Filled.Delete, openSheet(DetailSheet.Remove))
    }
}

/** The row that opens the title in an app: the only one at once, or the page that asks where there are several. */
@Composable
private fun watchActionItem(
    action: TvRequestAction,
    handOff: TvWatchHandOff?,
    openChoices: () -> Unit,
): TvRequestActionItem =
    TvRequestActionItem(
        action,
        handOff?.label?.text().orEmpty(),
        handOff?.label?.icon ?: Icons.Filled.PlayArrow,
        if (handOff?.asks == true) openChoices else { handOff?.launchOnly() },
    )
