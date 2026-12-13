package com.cooper.binge.companion.seerr.ui.tv.watchlist

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.formatRelativeOrAbsolute
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetReadout
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.discover.title.WatchlistEntry
import com.cooper.binge.companion.seerr.discover.title.WatchlistTitleFacts
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.discover.REQUEST_PAGE_ROOT
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRequestSheet
import com.cooper.binge.companion.seerr.ui.tv.toSheetRows

/** What the sheet may ask of its host: close, open the title's page, take the title off, and hear that a request was answered. */
internal class TvWatchlistSheetActions(
    val onDismiss: () -> Unit,
    val onView: () -> Unit,
    val onRemove: () -> Unit,
    val onRequested: (RequestResult) -> Unit,
)

/** Where a removal is: asked for and not yet answered, or refused by the server. A sheet that has not removed anything is [Idle]. */
internal enum class TvWatchlistRemoval { Idle, Removing, Failed }

private const val PAGE_ROOT = "watchlist"
private const val ROW_VIEW = "view"
private const val ROW_REQUEST = "request"
private const val ROW_REMOVE = "remove"

/**
 * One watchlist title as a side sheet over the grid: the title and its facts, then View, Request where the title can be requested and the
 * account may (it opens the title's request sheet), and Remove from watchlist last, in the destructive style. Remove asks nothing first, as
 * adding the title back is easy; a refusal says so in the sheet with a Try again. A title the media server (Plex) lists has no Remove, since
 * Seerr cannot take it off, and the sheet says where it can be changed. [requestTarget] is what the request sheet is for, null where there is none.
 */
@Composable
internal fun TvWatchlistSheet(
    entry: WatchlistEntry,
    facts: WatchlistTitleFacts?,
    removal: TvWatchlistRemoval,
    requestTarget: RequestSheetTarget?,
    actions: TvWatchlistSheetActions,
    now: Long,
    modifier: Modifier = Modifier,
    closer: TvOverlayCloser? = null,
) {
    TvSideSheetStack(root = PAGE_ROOT, onDismissRequest = actions.onDismiss, modifier = modifier, closer = closer) { nav ->
        if (nav.page == REQUEST_PAGE_ROOT && requestTarget != null) {
            TvTitleRequestSheet(target = requestTarget, nav = nav, onResult = actions.onRequested)
        } else {
            TvWatchlistPage(
                rows = nav.toSheetRows(),
                entry = entry,
                facts = facts,
                removal = removal,
                canRequest = requestTarget != null,
                onRequest = { nav.push(REQUEST_PAGE_ROOT, ROW_REQUEST) },
                actions = actions,
                now = now,
            )
        }
    }
}

/** The sheet's one page. A frame draws it alone, with [TvSheetRows.None]. */
@Composable
internal fun ColumnScope.TvWatchlistPage(
    rows: TvSheetRows,
    entry: WatchlistEntry,
    facts: WatchlistTitleFacts?,
    removal: TvWatchlistRemoval,
    canRequest: Boolean,
    onRequest: () -> Unit,
    actions: TvWatchlistSheetActions,
    now: Long,
) {
    TvSideSheetTitle(entry.title ?: facts?.name.orEmpty())
    TvSideSheetBody(watchlistMeta(entry, facts))
    val status = watchlistStatus(entry, facts, now)
    if (status.isNotBlank()) TvSideSheetBody(status)
    if (!entry.removable) TvSideSheetBody(stringResource(R.string.tv_watchlist_plex_note))
    if (removal == TvWatchlistRemoval.Failed) {
        TvSaveStatus(
            status = SaveStatus.Failed,
            onRetry = actions.onRemove,
            failedText = stringResource(R.string.tv_watchlist_remove_failed),
        )
    }
    TvSideSheetRows {
        entry.addedAtMillis?.let { added ->
            formatRelativeOrAbsolute(added, now)?.let {
                TvSideSheetReadout(label = stringResource(R.string.tv_watchlist_added, it), icon = Icons.Filled.Schedule)
            }
        }
        TvSideSheetRow(
            label = stringResource(R.string.tv_watchlist_view),
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            onClick = actions.onView,
            modifier = rows.modifier(ROW_VIEW),
        )
        if (canRequest) {
            TvSideSheetRow(
                label = stringResource(R.string.tv_watchlist_request),
                icon = Icons.Filled.Add,
                onClick = onRequest,
                opensPage = true,
                modifier = rows.modifier(ROW_REQUEST),
            )
        }
        if (entry.removable) {
            TvSideSheetRow(
                label = stringResource(R.string.tv_watchlist_remove),
                icon = Icons.Filled.BookmarkRemove,
                onClick = { if (removal != TvWatchlistRemoval.Removing) actions.onRemove() },
                destructive = true,
                saving = removal == TvWatchlistRemoval.Removing,
                modifier = rows.modifier(ROW_REMOVE),
            )
        }
    }
}
