package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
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
import com.binge.designsystem.tv.component.TvOptionRow
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.cooper.binge.companion.seerr.discover.request.RequestQuota
import com.cooper.binge.companion.seerr.discover.request.RequestResult
import com.cooper.binge.companion.seerr.discover.request.SeasonChoice
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetEvent
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetTarget
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetUiState
import com.cooper.binge.companion.seerr.ui.discover.request.RequestSheetViewModel
import com.cooper.binge.companion.seerr.ui.discover.request.toDialogMessage
import com.cooper.binge.companion.seerr.ui.discover.title.statusStyle
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.tv.ArriveOnRows
import com.cooper.binge.companion.seerr.ui.tv.TvSheetRows
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/** The rows focus lands on: Try again where the sheet failed to open, and Request once its form is there. */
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
 * A title's request as a side sheet, over the phone's request view model: the version where both are open, a show's seasons where the
 * server takes only some, and Request. [onResult] is told of any answer that leaves nothing more to ask. A send that fails stands in the sheet,
 * with the cause where the server gave one and Try again, so the sheet is never left without a button to press. The destination, tags and
 * who the request is for stay on the phone.
 */
@Composable
internal fun ColumnScope.TvTitleRequestSheet(
    target: RequestSheetTarget,
    rows: TvSheetRows,
    onResult: (RequestResult) -> Unit,
) {
    val viewModel =
        hiltViewModel<RequestSheetViewModel, RequestSheetViewModel.Factory>(
            key = "tv-request-${target.kind}-${target.tmdbId}-${target.standardOpen}-${target.fourKOpen}",
            creationCallback = { factory -> factory.create(target) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnResult by rememberUpdatedState(onResult)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event -> if (event is RequestSheetEvent.Done) currentOnResult(event.result) }
    }
    TvSideSheetTitle(target.title)
    target.meta?.let { TvSideSheetBody(it) }
    when (val current = state) {
        RequestSheetUiState.Loading -> TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        is RequestSheetUiState.Error ->
            TvSideSheetRows {
                TvSideSheetBody(stringResource(current.error.messageRes()))
                TvSideSheetRow(
                    label = stringResource(UiR.string.action_try_again),
                    onClick = viewModel::load,
                    modifier = rows.modifier(RETRY_ROW),
                )
                ArriveOnRows(rows, RETRY_ROW)
            }
        is RequestSheetUiState.Ready -> {
            TvRequestForm(current, viewModel, rows)
            // Fixed when the form first draws: a tick that enables Request must not move focus off the row being ticked.
            val arrival = remember { current.arrivalRow() }
            ArriveOnRows(rows, arrival)
        }
    }
}

@Composable
private fun ColumnScope.TvRequestForm(
    state: RequestSheetUiState.Ready,
    viewModel: RequestSheetViewModel,
    rows: TvSheetRows,
) {
    val seasons = state.seasons
    val resources = LocalContext.current.resources
    TvSideSheetRows {
        if (state.canToggle4k) {
            TvOptionRow(
                label = stringResource(DiscoverR.string.request_sheet_submit),
                selected = !state.use4k,
                onClick = { viewModel.setUse4k(false) },
            )
            TvOptionRow(
                label = stringResource(DiscoverR.string.request_sheet_submit_4k),
                selected = state.use4k,
                onClick = { viewModel.setUse4k(true) },
            )
        }
        if (seasons != null && seasons.partialAllowed) {
            seasons.seasons.forEach { season ->
                TvSeasonRow(
                    season,
                    checked = season.number in seasons.picked,
                    onToggle = { viewModel.toggleSeasons(season.number) },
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
        if (state.quotaSpent) TvSideSheetBody(stringResource(DiscoverR.string.request_sheet_quota_spent))
        state.knownQuota?.let { quota -> TvQuotaDetail(quota) }
        state.problem?.let { problem -> TvSideSheetBody(problem.toDialogMessage(resources::getString).body) }
        TvSaveStatus(
            status = if (state.failure != null) SaveStatus.Failed else SaveStatus.Idle,
            onRetry = viewModel::submit,
        )
        // Kept focusable while it sends, so focus is not dropped from under the press; the view model ignores a second send.
        TvSideSheetRow(
            label = stringResource(if (state.use4k) DiscoverR.string.request_sheet_submit_4k else DiscoverR.string.request_sheet_submit),
            onClick = viewModel::submit,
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
