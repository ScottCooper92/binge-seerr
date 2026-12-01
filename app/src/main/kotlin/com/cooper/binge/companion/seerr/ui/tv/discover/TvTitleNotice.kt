package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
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
}

/** What a film page's event does to the failure the page is keeping: a failed read or unblock is kept, a request or an unblock clears it. */
internal fun TitlePageEvent.toFailure(kept: TvCallFailure?): TvCallFailure? =
    when (this) {
        TitlePageEvent.ReloadFailed -> TvCallFailure.Reload
        is TitlePageEvent.UnblockFailed -> TvCallFailure.Unblock(error)
        is TitlePageEvent.Requested, TitlePageEvent.Unblocked -> null
        else -> kept
    }

internal fun SeriesPageEvent.toFailure(kept: TvCallFailure?): TvCallFailure? =
    when (this) {
        SeriesPageEvent.ReloadFailed -> TvCallFailure.Reload
        is SeriesPageEvent.UnblockFailed -> TvCallFailure.Unblock(error)
        is SeriesPageEvent.Requested, SeriesPageEvent.Unblocked -> null
        else -> kept
    }

@Composable
internal fun TvCallFailure?.toNotice(
    onReload: () -> Unit,
    onUnblock: () -> Unit,
): TvPageNotice? =
    when (this) {
        null -> null
        TvCallFailure.Reload -> TvPageNotice(stringResource(DiscoverR.string.title_page_reload_failed), onReload)
        is TvCallFailure.Unblock -> TvPageNotice(stringResource(error.messageRes()), onUnblock)
    }

internal fun TitlePageViewModel.onStatusRow(row: TvStatusRow) =
    when (row) {
        TvStatusRow.RequestRemaining -> requestFromSheet(false)
        TvStatusRow.RequestFourK -> requestFromSheet(true)
        TvStatusRow.Unblock -> blocklist(BlocklistStep.Unblock)
    }

internal fun SeriesPageViewModel.onStatusRow(row: TvStatusRow) =
    when (row) {
        TvStatusRow.RequestRemaining -> requestFromSheet(false)
        TvStatusRow.RequestFourK -> requestFromSheet(true)
        TvStatusRow.Unblock -> blocklist(BlocklistStep.Unblock)
    }
