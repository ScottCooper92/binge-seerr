package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.formatRanges
import com.binge.designsystem.formatRelativeOrAbsolute
import com.binge.designsystem.template.ScreenAction
import com.binge.designsystem.tv.component.TvPosterCard
import com.binge.designsystem.tv.template.TvBackdropArtwork
import com.binge.designsystem.tv.template.TvBackdropCopy
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvImmersiveHub
import com.binge.designsystem.tv.template.TvMessagePage
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.requests.RequestFilter
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.requests.RequestsUiState
import com.cooper.binge.companion.seerr.ui.requests.emptyMessageRes
import com.cooper.binge.companion.seerr.ui.requests.labelRes
import com.cooper.binge.companion.seerr.ui.requests.statusChip
import com.cooper.binge.companion.seerr.ui.tv.TV_ROW_ITEM_CAP
import com.cooper.binge.companion.seerr.ui.tv.TvHubLoading
import com.cooper.binge.companion.seerr.ui.tv.TvLocalNetworkDeniedPage
import com.cooper.binge.companion.seerr.ui.tv.TvPagedRows
import com.cooper.binge.companion.seerr.ui.tv.TvRowsFallback
import com.cooper.binge.companion.seerr.ui.tv.hubFailure
import com.cooper.binge.companion.seerr.ui.tv.rememberRowsRevealed
import com.cooper.binge.companion.seerr.ui.tv.tvColor
import com.binge.designsystem.tv.R as TvR
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/** Everything the requests hub can ask of its host, in one place so the entry stays a wiring. */
internal class TvRequestsActions(
    val onOpenDetail: (RequestItem) -> Unit,
    val onSeeAll: (RequestFilter) -> Unit,
    val onRetryLoad: () -> Unit,
    val onRetryScope: () -> Unit,
)

/** The signed-in user's own requests as a row after the filters', with the count behind its see-all tile. */
internal class TvMyRequests(
    val rows: TvPagedRows<RequestItem>,
    val count: Int?,
    val onSeeAll: () -> Unit,
    val onRetry: () -> Unit = {},
)

/** The key of the signed-in user's own row, which no filter is called. */
internal const val KEY_MY_REQUESTS = "mine"

/** The filters that get a row; "All" would only repeat the others, so the rows are the tabs. */
internal val RequestRowFilters = RequestFilter.entries.filter { it != RequestFilter.All }

private const val PERCENT = 100

/**
 * The requests browser as the design system's immersive hub: a row of poster cards per filter over a backdrop that
 * follows focus and describes the focused request. OK on a card opens the request's detail page, which this board does
 * not own. When that page or a see-all grid closes, the shell hands focus back into this board, and the hub's own
 * memory lands it on the card or tile. The board makes no request of its own, which would race the hand-off (#1509).
 *
 * @param rowsFor each filter's paged rows. A filter with nothing in it has no row, one whose list could not be read
 *   says so in its slot with a retry, and one with more than a row holds ends in a see-all tile that opens the grid.
 * @param mine adds the signed-in user's own requests as a last row, so what they asked for is on Home.
 */
@Composable
internal fun TvRequestsRowsBoard(
    state: RequestsUiState,
    rowsFor: (RequestFilter) -> TvPagedRows<RequestItem>,
    actions: TvRequestsActions,
    modifier: Modifier = Modifier,
    mine: TvMyRequests? = null,
) {
    val ready = state as? RequestsUiState.Ready
    if (ready == null) {
        TvRequestsUnresolved(state, actions, modifier)
        return
    }
    val perFilter = RequestRowFilters.map { it to rowsFor(it) }
    if (!rememberRowsRevealed(perFilter.map { it.second } + listOfNotNull(mine?.rows))) {
        TvHubLoading(modifier)
        return
    }
    if (perFilter.none { (_, rows) -> rows.count > 0 } && (mine?.rows?.count ?: 0) == 0) {
        TvRowsFallback(
            rows = perFilter.map { it.second } + listOfNotNull(mine?.rows),
            emptyBody = stringResource(RequestFilter.All.emptyMessageRes(ready.scope.permissions.canViewRequests)),
            onRetryLoad = {
                actions.onRetryLoad()
                mine?.onRetry?.invoke()
            },
            modifier = modifier,
        )
        return
    }
    val filterRows =
        perFilter.map { (filter, rows) ->
            val label = stringResource(filter.labelRes())
            val count = ready.counts?.countFor(filter).consistentWith(rows.count)
            TvHubRow(
                key = filter.name,
                title = if (count != null) stringResource(R.string.tv_filter_with_count, label, count) else label,
                // Reading the item is what pages it in.
                items = (0 until minOf(rows.count, TV_ROW_ITEM_CAP)).mapNotNull { rows.at(it) },
                onSeeAll = { actions.onSeeAll(filter) }.takeIf { (count ?: rows.count) > TV_ROW_ITEM_CAP },
                failure = rows.hubFailure(actions.onRetryLoad),
            )
        }
    val hubRows = filterRows + listOfNotNull(mine?.let { myRequestsRow(it) })
    val now = ready.now
    TvImmersiveHub(
        rows = hubRows,
        itemId = { it.id },
        cardWidth = dimensionResource(TvR.dimen.tv_immersive_card_width),
        onItemClick = actions.onOpenDetail,
        seeAllLabel = stringResource(R.string.tv_see_all),
        artwork = { item -> TvBackdropArtwork(item.backdropUrl, item.posterUrl) },
        copy = { item -> TvRequestCopy(item, now) },
        modifier = modifier,
    ) { item, isFocused, onFocusChanged, onClick, cellModifier ->
        TvPosterCard(
            title = item.title ?: stringResource(item.mediaType.labelRes()),
            posterUrl = item.posterUrl,
            isFocused = isFocused,
            onFocusChanged = onFocusChanged,
            enabled = true,
            onClick = onClick,
            modifier = cellModifier,
        )
    }
}

@Composable
private fun myRequestsRow(mine: TvMyRequests): TvHubRow<RequestItem> {
    val label = stringResource(R.string.tv_account_your_requests)
    val count = mine.count.consistentWith(mine.rows.count)
    return TvHubRow(
        key = KEY_MY_REQUESTS,
        title = if (count != null) stringResource(R.string.tv_filter_with_count, label, count) else label,
        items = (0 until minOf(mine.rows.count, TV_ROW_ITEM_CAP)).mapNotNull { mine.rows.at(it) },
        onSeeAll = mine.onSeeAll.takeIf { (count ?: mine.rows.count) > TV_ROW_ITEM_CAP },
        failure = mine.rows.hubFailure(mine.onRetry),
    )
}

/**
 * A heading's count, held back while it contradicts the row under it. The count is the server's tally, read apart from the
 * row's own pages, so right after sign-in it can still be zero or stale beside a card that has already loaded. A heading
 * then reads without a number rather than "Available (0)" over a card; the number comes back once it covers the row (#1907).
 */
internal fun Int?.consistentWith(loaded: Int): Int? = this?.takeIf { it >= loaded }

/** What the board shows before the requests are known: the loading page, or that they could not be read, with a retry. */
@Composable
private fun TvRequestsUnresolved(
    state: RequestsUiState,
    actions: TvRequestsActions,
    modifier: Modifier,
) {
    if (state !is RequestsUiState.Error) {
        TvHubLoading(modifier)
        return
    }
    if (state.error == SeerrError.LocalNetworkDenied) {
        TvLocalNetworkDeniedPage(onRetry = actions.onRetryScope, modifier = modifier)
        return
    }
    TvMessagePage(
        body = stringResource(R.string.tv_list_load_failed),
        modifier = modifier,
        icon = Icons.Filled.Warning,
        primary = ScreenAction(stringResource(UiR.string.action_try_again), actions.onRetryScope),
    )
}

/** What the backdrop says about the focused request: what it is, its title, its state, who asked, and the synopsis. */
@Composable
internal fun ColumnScope.TvRequestCopy(
    item: RequestItem,
    now: Long,
) {
    val separator = stringResource(UiR.string.hub_meta_separator)
    val chip = item.statusChip()
    TvBackdropCopy(
        meta =
            listOfNotNull(
                stringResource(item.mediaType.labelRes()),
                item.year,
                item.certification,
                stringResource(UiR.string.settings_service_4k).takeIf { item.is4k },
                item.seasonNumbers
                    .takeIf { it.isNotEmpty() }
                    ?.let { pluralStringResource(UiR.plurals.requests_seasons, it.size, it.formatRanges()) },
            ).joinToString(separator),
        title = item.title ?: stringResource(item.mediaType.labelRes()),
        status =
            listOfNotNull(
                stringResource(chip.labelRes),
                item.download?.takeIf { it.downloading }?.let {
                    stringResource(
                        R.string.tv_download_percent,
                        (it.fraction * PERCENT).toInt(),
                    )
                },
                item.requestedBy ?: stringResource(UiR.string.requests_requester_unknown),
                formatRelativeOrAbsolute(item.requestedAtMillis, now),
            ).joinToString(separator),
        statusColor = chip.tone.tvColor(),
        synopsis = item.overview,
    )
}
