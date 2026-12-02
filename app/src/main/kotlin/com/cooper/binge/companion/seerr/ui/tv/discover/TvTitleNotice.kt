package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvConfirmDialog
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.discover.title.BlocklistStep
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageEvent
import com.cooper.binge.companion.seerr.ui.discover.title.SeriesPageViewModel
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageEvent
import com.cooper.binge.companion.seerr.ui.discover.title.TitlePageViewModel
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** A call the page made and the server did not answer, kept until it is tried again: what the page says in place and what Try again does. */
internal sealed interface TvCallFailure {
    data object Reload : TvCallFailure

    data class Unblock(
        val error: SeerrError,
    ) : TvCallFailure

    data class Watchlist(
        val error: SeerrError,
    ) : TvCallFailure

    data class Block(
        val error: SeerrError,
    ) : TvCallFailure
}

/** What a film page's event does to the failure the page is keeping: a failed read or unblock is kept, a request or an unblock clears it. */
internal fun TitlePageEvent.toFailure(kept: TvCallFailure?): TvCallFailure? =
    when (this) {
        TitlePageEvent.ReloadFailed -> TvCallFailure.Reload
        is TitlePageEvent.UnblockFailed -> TvCallFailure.Unblock(error)
        is TitlePageEvent.WatchlistFailed -> TvCallFailure.Watchlist(error)
        is TitlePageEvent.BlockFailed -> TvCallFailure.Block(error)
        is TitlePageEvent.Requested, TitlePageEvent.Unblocked, TitlePageEvent.Blocked -> null
        else -> kept
    }

internal fun SeriesPageEvent.toFailure(kept: TvCallFailure?): TvCallFailure? =
    when (this) {
        SeriesPageEvent.ReloadFailed -> TvCallFailure.Reload
        is SeriesPageEvent.UnblockFailed -> TvCallFailure.Unblock(error)
        is SeriesPageEvent.WatchlistFailed -> TvCallFailure.Watchlist(error)
        is SeriesPageEvent.BlockFailed -> TvCallFailure.Block(error)
        is SeriesPageEvent.Requested, SeriesPageEvent.Unblocked, SeriesPageEvent.Blocked -> null
        else -> kept
    }

@Composable
internal fun TvCallFailure?.toNotice(
    onReload: () -> Unit,
    onUnblock: () -> Unit,
    onWatchlist: () -> Unit,
    onBlock: () -> Unit,
): TvPageNotice? =
    when (this) {
        null -> null
        TvCallFailure.Reload -> TvPageNotice(stringResource(DiscoverR.string.title_page_reload_failed), onReload)
        is TvCallFailure.Unblock -> TvPageNotice(stringResource(error.messageRes()), onUnblock)
        is TvCallFailure.Watchlist -> TvPageNotice(stringResource(error.messageRes()), onWatchlist)
        is TvCallFailure.Block -> TvPageNotice(stringResource(error.messageRes()), onBlock)
    }

internal fun TitlePageViewModel.onStatusRow(row: TvStatusRow) =
    when (row) {
        TvStatusRow.RequestRemaining -> requestFromSheet(false)
        TvStatusRow.RequestFourK -> requestFromSheet(true)
        TvStatusRow.Unblock -> blocklist(BlocklistStep.Unblock)
        // The sheet opens its own report page; nothing reaches the view model.
        TvStatusRow.Report -> Unit
    }

internal fun SeriesPageViewModel.onStatusRow(row: TvStatusRow) =
    when (row) {
        TvStatusRow.RequestRemaining -> requestFromSheet(false)
        TvStatusRow.RequestFourK -> requestFromSheet(true)
        TvStatusRow.Unblock -> blocklist(BlocklistStep.Unblock)
        // The sheet opens its own report page; nothing reaches the view model.
        TvStatusRow.Report -> Unit
    }

/** The confirm Block waits behind, for the title named [title]: Cancel is focused, and nothing reaches the server until Block is chosen. */
@Composable
internal fun TvBlockConfirm(
    title: String,
    onBlock: () -> Unit,
    onCancel: () -> Unit,
) {
    TvConfirmDialog(
        title = stringResource(DiscoverR.string.title_block_confirm_title, title),
        message = stringResource(DiscoverR.string.title_block_confirm_message),
        confirmLabel = stringResource(DiscoverR.string.title_page_action_block),
        onConfirm = onBlock,
        onDismissRequest = onCancel,
        destructive = true,
    )
}
