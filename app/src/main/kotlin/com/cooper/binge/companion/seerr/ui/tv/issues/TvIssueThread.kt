package com.cooper.binge.companion.seerr.ui.tv.issues

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.formatRelativeOrAbsolute
import com.binge.designsystem.tv.component.TvConfirmDialog
import com.binge.designsystem.tv.component.TvSideSheetNav
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.issues.IssueAction
import com.cooper.binge.companion.seerr.ui.issues.IssueDetail
import com.cooper.binge.companion.seerr.ui.issues.IssueDetailUiState
import com.cooper.binge.companion.seerr.ui.issues.IssueStatus
import com.cooper.binge.companion.seerr.ui.issues.issueAffectedLabel
import com.cooper.binge.companion.seerr.ui.issues.labelRes
import com.cooper.binge.companion.seerr.ui.requests.icon
import com.cooper.binge.companion.seerr.ui.requests.text
import com.cooper.binge.companion.seerr.ui.tv.SaveStatusLine
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestServerState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleSheetHeader
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.binge.companion.seerr.ui.requests.labelRes as mediaTypeLabelRes

/** The report's card: the issue's own first entry, keyed apart from the comments. */
internal const val KEY_REPORT = "report"
internal const val KEY_REPLY = "reply"
private const val KEY_TOGGLE = "toggle"
private const val KEY_OPEN = "open"
private const val KEY_BINGE = "binge"
private const val KEY_DELETE = "delete"

internal fun commentKey(commentId: Int) = "comment:$commentId"

/**
 * The sheet's first page: the title, the report as a card, the reply hand-off, the issue's actions as rows, then the comments as
 * cards. Focus arrives on the report, or on [arrival] when the thread shows again after a comment was deleted. Left closes the
 * sheet from any row, as it does on the other sheets.
 */
@Composable
internal fun ColumnScope.TvIssueThread(
    state: IssueDetailUiState.Ready,
    nav: TvSideSheetNav,
    actions: TvIssueSheetActions,
    run: TvActionRun,
    arrival: String?,
    server: TvRequestServerState = TvRequestServerState.Loading,
) {
    val detail = state.detail
    val item = detail.item
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var lastToggled by remember { mutableStateOf(false) }
    if (confirmingDelete) {
        TvConfirmDialog(
            title = stringResource(AdminR.string.issue_delete_confirm_title),
            message = stringResource(AdminR.string.issue_delete_confirm_message),
            confirmLabel = stringResource(AdminR.string.issue_delete),
            onConfirm = {
                confirmingDelete = false
                run.run { actions.onDeleteIssue() }
            },
            onDismissRequest = { confirmingDelete = false },
            destructive = true,
        )
    }
    val report = reportCard(state)
    TvTitleSheetHeader(item.title ?: stringResource(item.mediaType.mediaTypeLabelRes()), item.year, server)
    TvSideSheetRows {
        report?.let { card ->
            TvIssueCard(
                card = card,
                onClick = { nav.push(issueCardPage(KEY_REPORT), openedBy = KEY_REPORT) },
                modifier = nav.row(KEY_REPORT),
            )
        }
        if (detail.canComment) {
            TvSideSheetRow(
                label = stringResource(R.string.tv_issue_reply_on_phone),
                icon = Icons.AutoMirrored.Filled.Chat,
                onClick = { nav.push(ISSUE_PAGE_PHONE, openedBy = KEY_REPLY) },
                modifier = nav.row(KEY_REPLY),
                opensPage = true,
            )
        }
        // Before the actions, as the decision sheet has it, so a failed write and its Retry are on screen however many rows follow.
        // A retry that works puts focus on the row the action belongs to, Reopen after a resolve and Resolve after a reopen.
        run.SaveStatusLine(
            onSaved = {
                if (lastToggled) {
                    nav.arriveAt(KEY_TOGGLE)
                    nav.focusEntry()
                }
            },
        )
        IssueActionRows(
            detail,
            state.action,
            nav,
            actions,
            onToggle = {
                lastToggled = true
                run.run { actions.onToggleStatus() }
            },
        ) {
            lastToggled = false
            confirmingDelete = true
        }
        detail.comments.forEach { comment ->
            val key = commentKey(comment.id)
            TvIssueCard(
                card = commentCard(comment, state.now),
                onClick = { nav.push(issueCardPage(key), openedBy = key) },
                modifier = nav.row(key),
            )
        }
    }
    // Only a key the page drew can take focus: a report-less issue, or a deleted comment's neighbour gone too, leaves the first row.
    val drawn =
        listOfNotNull(KEY_REPORT.takeIf { report != null }, KEY_REPLY.takeIf { detail.canComment }) +
            detail.comments.map { commentKey(it.id) }
    (arrival?.takeIf { it in drawn } ?: KEY_REPORT.takeIf { report != null })?.let(nav::arriveAt)
}

/**
 * The issue's actions as rows, in the order the sheet lists them: resolve or reopen, open the title in the media server's TV app, open it
 * in Binge, each only where it would open, and delete, last and behind a confirm. While one of the two that save runs, the other is
 * disabled and a second press on the running one does nothing.
 */
@Composable
private fun IssueActionRows(
    detail: IssueDetail,
    action: IssueAction,
    nav: TvSideSheetNav,
    actions: TvIssueSheetActions,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val busy = action != IssueAction.None
    if (detail.canResolve) {
        val resolving = detail.item.status == IssueStatus.Open
        TvSideSheetRow(
            label = stringResource(if (resolving) AdminR.string.issue_action_resolve else AdminR.string.issue_action_reopen),
            icon = if (resolving) Icons.Filled.CheckCircle else Icons.Filled.Refresh,
            onClick = { if (!busy) onToggle() },
            saving = action == IssueAction.UpdatingStatus,
            enabled = !busy || action == IssueAction.UpdatingStatus,
            modifier = nav.row(KEY_TOGGLE),
        )
    }
    actions.onOpenInMediaServer?.takeIf { detail.mediaServerName != null }?.let { handOff ->
        TvSideSheetRow(
            label = handOff.label.text(),
            // The play arrow whatever the verb: the open-in-new mark is for Open in Binge below.
            icon = Icons.Filled.PlayArrow,
            onClick = { if (handOff.asks) nav.push(ISSUE_PAGE_WATCH, openedBy = KEY_OPEN) else handOff.launchOnly() },
            modifier = nav.row(KEY_OPEN),
            opensPage = handOff.asks,
        )
    }
    actions.onOpenInBinge?.let { open ->
        TvSideSheetRow(
            label = stringResource(AdminR.string.request_open_binge),
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            onClick = open,
            modifier = nav.row(KEY_BINGE),
        )
    }
    if (detail.canDelete) {
        TvSideSheetRow(
            label = stringResource(AdminR.string.issue_delete),
            icon = Icons.Filled.Delete,
            onClick = { if (!busy) onDelete() },
            destructive = true,
            saving = action == IssueAction.Deleting,
            enabled = !busy || action == IssueAction.Deleting,
            modifier = nav.row(KEY_DELETE),
        )
    }
}

/** The report as a card: its author and age, what kind of problem and where, and what they wrote; null with nothing to show. */
@Composable
internal fun reportCard(state: IssueDetailUiState.Ready): TvIssueCardContent? {
    val detail = state.detail
    val item = detail.item
    val text = (detail.report?.message ?: item.problem)?.takeIf { it.isNotBlank() } ?: return null
    val separator = stringResource(UiR.string.hub_meta_separator)
    return TvIssueCardContent(
        author = item.reportedBy.orEmpty(),
        avatarUrl = item.reportedByAvatarUrl,
        meta = listOfNotNull(item.reportedBy, formatRelativeOrAbsolute(item.createdAtMillis, state.now)).joinToString(separator),
        kind =
            listOfNotNull(
                stringResource(item.type.labelRes()),
                issueAffectedLabel(item),
                stringResource(item.status.labelRes()),
            ).joinToString(separator),
        message = text,
        isMine = detail.report?.isMine == true,
    )
}
