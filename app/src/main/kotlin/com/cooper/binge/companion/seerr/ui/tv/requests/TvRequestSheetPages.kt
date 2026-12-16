package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.downloadEtaLabel
import com.binge.designsystem.tv.component.TvInfoCard
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetReadout
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.ui.requests.DetailDownload
import com.cooper.binge.companion.seerr.ui.requests.ModerationEvent
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.SeasonState
import com.cooper.binge.companion.seerr.ui.requests.isError
import com.cooper.binge.companion.seerr.ui.requests.labelRes
import com.cooper.binge.companion.seerr.ui.requests.pluralStringResourceEpisodes
import com.cooper.binge.companion.seerr.ui.state.formatFileSize
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.stateLabel
import com.cooper.binge.companion.seerr.ui.tv.ClearWhenSaved
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import kotlinx.coroutines.flow.Flow
import java.text.NumberFormat
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/**
 * The actions a request's page lists, in the order the page draws them: the decisions, then what is done to the request or its title,
 * and Block and Remove last, where the destructive actions sit.
 */
private val PageOrder =
    listOf(
        TvRequestAction.Approve,
        TvRequestAction.Decline,
        TvRequestAction.Retry,
        TvRequestAction.Edit,
        TvRequestAction.MarkAs,
        TvRequestAction.Report,
        TvRequestAction.OpenInMediaServer,
        TvRequestAction.OpenInBinge,
        TvRequestAction.Block,
        TvRequestAction.Remove,
    )

private const val RETRY_ROW = "retry"
private const val FACTS_ROW = "facts"

/** What the request's pages ask of the stack they are drawn in: the rows' focus, opening a page over this one, and going back. */
internal class TvRequestPageNav(
    val rows: TvSheetRows,
    val push: (page: String, openedBy: String) -> Unit,
    val pop: () -> Unit,
) {
    companion object {
        /** A page drawn alone, as a frame draws it: nothing to focus and nowhere to go. */
        val None = TvRequestPageNav(TvSheetRows.None, push = { _, _ -> }, pop = {})
    }
}

/**
 * One request's page in the title's request sheet, and the page each of its Edit, Mark as and Report opens over it. [state] is the
 * request's own, [events] its moderation's answers, [given] what it may ask of the server, and [run] the status of the last action,
 * which is kept by the sheet so it outlives the page that started it. [onChanged] runs for every answer, so the title can read again what
 * it holds; a request that went takes its page with it, and focus returns to the sheet's list.
 */
@Composable
internal fun ColumnScope.TvRequestPages(
    page: TvRequestPageName,
    nav: TvRequestPageNav,
    state: RequestDetailUiState,
    events: Flow<ModerationEvent>,
    given: TvRequestDetailActions,
    run: TvActionRun,
    onChanged: () -> Unit,
) {
    val latestGiven by rememberUpdatedState(given)
    val latestChanged by rememberUpdatedState(onChanged)
    val latestNav by rememberUpdatedState(nav)
    LaunchedEffect(events, run) {
        events.collect { event ->
            // A title that could not be blocked after a decline or a block of its own is retried as a block.
            val blockFailed = event is ModerationEvent.DeclinedButBlockFailed || event == ModerationEvent.BlockFailed
            run.settle(failed = event.isError(), retry = if (blockFailed) latestGiven.onBlock else null)
            latestChanged()
            if (event.removesTheRequest) latestNav.pop()
        }
    }
    when (state) {
        is RequestDetailUiState.Ready -> TvRequestReadyPage(page, nav, state, given, run)
        RequestDetailUiState.Loading -> TvRequestWaitingPage(nav, failure = null, onRetry = given.onRetry)
        is RequestDetailUiState.Seeded -> TvRequestWaitingPage(nav, state.error?.messageRes(), given.onRetry)
        is RequestDetailUiState.Error -> TvRequestWaitingPage(nav, state.error.messageRes(), given.onRetry)
    }
}

/** The page while its request loads, or after it failed to: the failure in place, with a Retry to take focus. */
@Composable
private fun ColumnScope.TvRequestWaitingPage(
    nav: TvRequestPageNav,
    failure: Int?,
    onRetry: () -> Unit,
) {
    TvSideSheetTitle(stringResource(DiscoverR.string.title_requests_sheet_title))
    if (failure == null) {
        TvSideSheetRows {
            TvSideSheetReadout(label = stringResource(DesR.string.cd_list_item_loading), icon = Icons.Filled.Schedule)
        }
    } else {
        TvSideSheetBody(stringResource(failure))
        TvSideSheetRows {
            TvSideSheetRow(
                label = stringResource(UiR.string.action_try_again),
                icon = Icons.Filled.Refresh,
                onClick = onRetry,
                modifier = nav.rows.modifier(RETRY_ROW),
            )
        }
    }
}

@Composable
private fun ColumnScope.TvRequestReadyPage(
    page: TvRequestPageName,
    nav: TvRequestPageNav,
    state: RequestDetailUiState.Ready,
    given: TvRequestDetailActions,
    run: TvActionRun,
) {
    val detail = state.detail
    // An approve, a decline, a retry or a block that lands reloads the page without its own row, and the focus that row held would go
    // with it to nowhere the D-pad can reach (#801). Each marks the page to put focus back on its first row once its actions change.
    var refocus by remember { mutableStateOf(false) }
    val actions = remember(given, run, state.isActing) { given.markingRefocus { refocus = true }.running(run, state.isActing) }
    LaunchedEffect(detail.actions) {
        if (refocus) {
            refocus = false
            nav.rows.focusEntry()
        }
    }
    val step = page.step
    if (step != null) {
        val host = TvDetailPageHost(actions, detail.toSheetContent(state.edit), run, state.isActing, onMarkAsShown = {})
        TvRequestDetailPage(step, host, nav.rows, onEditClosed = nav.pop)
        return
    }
    LaunchedEffect(state.detail.item.id) { given.onManageOpened() }
    run.ClearWhenSaved()
    var confirming by rememberSaveable { mutableStateOf<DetailSheet?>(null) }
    val item = detail.item
    TvSideSheetTitle(item.title ?: stringResource(item.mediaType.labelRes()))
    TvSaveStatus(status = run.status, onRetry = run::again)
    val offered =
        availableRequestActions(
            detail = detail,
            canEdit = actions.edit != null,
            canOpenInMediaServer = detail.mediaServerName != null && actions.onOpenInMediaServer != null,
            canOpenInBinge = actions.onOpenInBinge != null,
        )
    // The page opens on, and returns after a decision to, its first action: a card above the actions takes focus when what held it goes, so
    // the row is named here, where the page knows which actions it still offers.
    val firstAction = PageOrder.firstOrNull { it in offered }
    nav.rows.arriveAt(firstAction?.name ?: FACTS_ROW)
    TvSideSheetRows {
        TvRequestFacts(detail = detail, now = state.now, rows = nav.rows, cardTakesArrival = firstAction == null)
        PageOrder.filter { it in offered }.forEach { action ->
            val row =
                actionItem(action, actions) { sheet ->
                    if (sheet.isPage) {
                        readyPage(sheet, actions, run)
                        nav.push(TvRequestPageName(page.requestId, sheet).name, action.name)
                    } else {
                        confirming = sheet
                    }
                }
            TvSideSheetRow(
                label = row.label,
                icon = row.icon,
                destructive = action.destructive,
                onClick = row.onClick,
                modifier = nav.rows.modifier(action.name),
                opensPage =
                    action.sheet?.isPage == true ||
                        (action == TvRequestAction.OpenInMediaServer && actions.onOpenInMediaServer?.asks == true),
            )
        }
    }
    confirming?.let { sheet ->
        TvRequestConfirm(step = sheet, item = item, actions = actions, onDone = { confirming = null })
    }
}

/**
 * The request's facts as cards: who asked with the other facts under them, then one card for the seasons and one for what is downloading,
 * where there are any. A card takes focus, so the remote can scroll a long fact into view, but it is not a row of the page: the page opens
 * on its first action, and Up from there reaches the cards. Only a page with no action lets the first card be the row focus lands on, so
 * it is never without a focus target ([cardTakesArrival]).
 */
@Composable
private fun TvRequestFacts(
    detail: RequestDetail,
    now: Long,
    rows: TvSheetRows,
    cardTakesArrival: Boolean,
) {
    val separator = stringResource(UiR.string.hub_meta_separator)
    val groups = requestInfoGroups(detail, now)
    val requester = groups.first()
    TvInfoCard(
        title = "${requester.label} ${requester.value}",
        lines = groups.drop(1).map { "${it.label}$separator${it.value}" },
        icon = Icons.Filled.Person,
        modifier = if (cardTakesArrival) rows.modifier(FACTS_ROW) else Modifier,
    )
    if (detail.seasons.isNotEmpty()) {
        TvInfoCard(
            title = stringResource(AdminR.string.request_seasons),
            lines =
                detail.seasons.map { season ->
                    listOfNotNull(season.name ?: stringResource(UiR.string.request_season_number, season.number), season.line())
                        .joinToString(separator)
                },
            icon = Icons.Filled.Tv,
        )
    }
    if (detail.downloads.isNotEmpty()) {
        TvInfoCard(
            title = stringResource(UiR.string.request_downloads),
            lines =
                detail.downloads.map { download ->
                    listOf(download.title ?: stringResource(AdminR.string.hub_download_untitled), download.line()).joinToString(separator)
                },
            icon = Icons.Filled.Download,
        )
    }
}

@Composable
private fun SeasonState.line(): String? =
    listOfNotNull(
        episodeCount?.let { pluralStringResourceEpisodes(it) },
        status?.stateLabel(download)?.let { stringResource(it.labelRes) },
    ).joinToString(stringResource(UiR.string.hub_meta_separator)).ifBlank { null }

@Composable
private fun DetailDownload.line(): String =
    listOfNotNull(
        NumberFormat.getPercentInstance().format(fraction.coerceIn(0f, 1f)),
        totalBytes?.let { formatFileSize(it) },
        etaMinutes?.let { downloadEtaLabel(it) },
    ).joinToString(stringResource(UiR.string.hub_meta_separator))

/**
 * What a page reads, readied as it opens: the editor started, and another action's status cleared, keeping one still saving
 * so its answer lands (#1519).
 */
internal fun readyPage(
    step: DetailSheet,
    actions: TvRequestDetailActions,
    run: TvActionRun,
) {
    when (step) {
        DetailSheet.Edit -> actions.edit?.onStart?.invoke()
        DetailSheet.MarkAs -> run.clearUnlessSaving()
        else -> Unit
    }
}
