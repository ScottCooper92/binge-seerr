package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.component.TvCheckboxRow
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetNav
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.request.RequestQuota
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.discover.request.SeasonChoice
import com.cooper.binge.companion.seerr.ui.discover.request.RequestProblemCause
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetEvent
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetUiState
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetViewModel
import com.cooper.binge.companion.seerr.ui.discover.request.toDialogMessage
import com.cooper.binge.companion.seerr.ui.discover.title.statusStyle
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.tv.ArriveOnRows
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.ui.tv.toSheetRows
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** The request sheet's first page, and the rows focus lands on: Try again where the sheet failed to open, and Request once its form is there. */
internal const val REQUEST_PAGE_ROOT = "request"
private const val RETRY_ROW = "retry"
private const val SUBMIT_ROW = "submit"

private fun seasonRowKey(number: Int) = "season-$number"

/**
 * The row the form opens on: Request where it can be pressed, else the first season still open, since Request is disabled until one is
 * ticked and focus on a disabled button helps nobody.
 */
private fun RequestSheetUiState.Ready.arrivalRow(): String {
    val seasons = seasons
    val firstOpen = seasons?.takeIf { it.partialAllowed }?.seasons?.firstOrNull { it.isOpen }
    return if (canSubmit || submitting || firstOpen == null) SUBMIT_ROW else seasonRowKey(firstOpen.number)
}

/**
 * A title's request as a side sheet, over the phone's request view model and the server's name and icon. [onResult] is told of any answer
 * that leaves nothing more to ask.
 */
@Composable
internal fun ColumnScope.TvTitleRequestSheet(
    target: RequestSheetTarget,
    nav: TvSideSheetNav,
    onResult: (RequestResult) -> Unit,
) {
    val viewModel =
        hiltViewModel<RequestSheetViewModel, RequestSheetViewModel.Factory>(
            key = "tv-request-${target.kind}-${target.tmdbId}-${target.standardOpen}-${target.fourKOpen}",
            creationCallback = { factory -> factory.create(target) },
        )
    val server by hiltViewModel<TvRequestServerViewModel>().uiState.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnResult by rememberUpdatedState(onResult)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event -> if (event is RequestSheetEvent.Done) currentOnResult(event.result) }
    }
    val actions =
        remember(viewModel) {
            TvRequestSheetActions(
                onUse4k = viewModel::setUse4k,
                onToggleSeason = viewModel::toggleSeasons,
                onSelectServer = viewModel::selectServer,
                onSelectProfile = viewModel::selectProfile,
                onSelectFolder = viewModel::selectRootFolder,
                onRetryRead = viewModel::retry,
                onSubmit = viewModel::submit,
                onReload = viewModel::load,
            )
        }
    TvRequestSheetPages(target, state, server, nav.page, nav.toSheetRows(), { nav.push(it, it) }, actions)
}

/**
 * The sheet's pages over a state: the form, and a page of choices for each row that opens one. A page open for something the state no
 * longer holds draws the form, so a page is never left empty.
 */
@Composable
internal fun ColumnScope.TvRequestSheetPages(
    target: RequestSheetTarget,
    state: RequestSheetUiState,
    server: TvRequestServerState,
    page: String,
    rows: TvSheetRows,
    onOpen: (page: String) -> Unit,
    actions: TvRequestSheetActions,
) {
    val ready = state as? RequestSheetUiState.Ready
    if (ready != null && page in CHOICE_PAGES) {
        TvSideSheetTitle(choicePageTitle(page))
        TvRequestChoicePage(page, ready, actions, rows)
        return
    }
    TvRequestSheetHeader(target.title, target.meta, server)
    // A page that opens on the form is arrived at by the stack: on its arrival row, or on the row that opened a page when it is
    // gone back to. Only a page that swaps its rows in as they load must ask for the focus itself.
    val openedOnForm = remember { state is RequestSheetUiState.Ready }
    when (state) {
        RequestSheetUiState.Loading -> TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        is RequestSheetUiState.Error ->
            TvSideSheetRows {
                TvSideSheetBody(stringResource(state.error.messageRes()))
                TvSideSheetRow(
                    label = stringResource(UiR.string.action_try_again),
                    onClick = actions.onReload,
                    modifier = rows.modifier(RETRY_ROW),
                )
                ArriveOnRows(rows, RETRY_ROW)
            }
        is RequestSheetUiState.Ready -> {
            TvRequestForm(state, actions, rows, onOpen)
            // Fixed when the form first draws: a tick that enables Request must not move focus off the row being ticked.
            val arrival = remember { state.arrivalRow() }
            if (openedOnForm) rows.arriveAt(arrival) else ArriveOnRows(rows, arrival)
        }
    }
}

/** A send that got no answer, in the words the phone's footer uses: this sheet sends a request, it does not save a change. */
@Composable
private fun failedSendText(state: RequestSheetUiState.Ready): String =
    stringResource(
        if (state.failure?.cause == RequestProblemCause.Unreachable) {
            DiscoverR.string.request_sheet_failed_unreachable
        } else {
            DiscoverR.string.request_sheet_failed_other
        },
    )

private val CHOICE_PAGES = setOf(VERSION_ROW, SERVER_ROW, PROFILE_ROW, FOLDER_ROW)

@Composable
private fun choicePageTitle(page: String): String =
    when (page) {
        VERSION_ROW -> stringResource(R.string.tv_request_version)
        SERVER_ROW -> stringResource(UiR.string.advanced_server)
        PROFILE_ROW -> stringResource(UiR.string.advanced_profile)
        else -> stringResource(UiR.string.advanced_root_folder)
    }

@Composable
private fun ColumnScope.TvRequestForm(
    state: RequestSheetUiState.Ready,
    actions: TvRequestSheetActions,
    rows: TvSheetRows,
    onOpen: (page: String) -> Unit,
) {
    val seasons = state.seasons
    val resources = LocalContext.current.resources
    TvSideSheetRows {
        if (state.canToggle4k) TvVersionRow(state.use4k, onOpen = { onOpen(VERSION_ROW) }, rows = rows)
        if (seasons != null && seasons.partialAllowed) {
            seasons.seasons.forEach { season ->
                TvSeasonRow(
                    season,
                    checked = season.number in seasons.picked,
                    onToggle = { actions.onToggleSeason(season.number) },
                    modifier = rows.modifier(seasonRowKey(season.number)),
                )
            }
        }
        seasons?.limit?.takeIf { it > 0 }?.let { limit ->
            when {
                seasons.overLimit -> stringResource(DiscoverR.string.request_sheet_seasons_over, seasons.open.size)
                seasons.partialAllowed -> pluralStringResource(DiscoverR.plurals.request_sheet_seasons_limit, limit, limit)
                else -> null
            }?.let { TvSideSheetBody(it) }
        }
        TvDestinationRows(state, actions, rows, onOpen)
        if (state.quotaSpent) TvSideSheetBody(stringResource(DiscoverR.string.request_sheet_quota_spent))
        state.knownQuota?.let { quota -> TvQuotaDetail(quota) }
        state.problem?.let { problem -> TvSideSheetBody(problem.toDialogMessage(resources::getString).body) }
        TvSaveStatus(
            status = if (state.failure != null) SaveStatus.Failed else SaveStatus.Idle,
            onRetry = actions.onSubmit,
            failedText = failedSendText(state),
        )
        state.failure?.detail?.let { TvSideSheetBody(it) }
        // Kept focusable while it sends, so focus is not dropped from under the press; a second press does nothing.
        TvSideSheetRow(
            label = stringResource(if (state.use4k) DiscoverR.string.request_sheet_submit_4k else DiscoverR.string.request_sheet_submit),
            icon = Icons.Filled.Add,
            saving = state.submitting,
            onClick = { if (!state.submitting) actions.onSubmit() },
            enabled = state.canSubmit || state.submitting,
            modifier = rows.modifier(SUBMIT_ROW),
        )
    }
}

/** What the account's quota has left, and the window it counts over where the server names one. A bucket with no limit says nothing. */
@Composable
private fun TvQuotaDetail(quota: RequestQuota) {
    quotaDetail(quota, LocalContext.current.resources)?.let { TvSideSheetBody(it) }
}

internal fun quotaDetail(
    quota: RequestQuota,
    resources: Resources,
): String? {
    if (quota.limit <= 0) return null
    val left = quota.remaining.coerceAtLeast(0)
    val days = quota.days?.takeIf { it > 0 }
    val remaining = resources.getQuantityString(UiR.plurals.hub_quota_remaining, left, left, quota.limit)
    if (days == null) return remaining
    val period = resources.getQuantityString(UiR.plurals.hub_quota_period, days, days)
    return remaining + resources.getString(UiR.string.hub_meta_separator) + period
}

/** One season: ticked when it is in the request, and locked, with the server's word for it, where the server already holds it. */
@Composable
private fun TvSeasonRow(
    season: SeasonChoice,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val episodes = pluralStringResource(AdminR.plurals.request_episodes, season.episodeCount, season.episodeCount)
    val state = season.availability.statusStyle()?.let { stringResource(it.label) }
    TvCheckboxRow(
        label = season.name,
        checked = checked || !season.isOpen,
        onCheckedChange = { onToggle() },
        modifier = modifier,
        enabled = season.isOpen,
        icon = Icons.Filled.Tv,
        supportingText = listOfNotNull(episodes, state).joinToString(stringResource(DiscoverR.string.series_season_separator)),
    )
}
