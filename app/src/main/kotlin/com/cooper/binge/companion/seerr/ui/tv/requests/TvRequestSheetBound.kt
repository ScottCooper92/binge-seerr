package com.cooper.binge.companion.seerr.ui.tv.requests

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailViewModel
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun

/**
 * The status of the last action on each request of the sheet, kept here and not on a page: the page that starts an action is not the one
 * that is showing when it answers, and a status held there would be gone with it.
 */
internal class TvRequestRuns {
    private val runs = mutableMapOf<Int, TvActionRun>()

    fun of(requestId: Int): TvActionRun = runs.getOrPut(requestId) { TvActionRun() }
}

/**
 * [page] of the request sheet, over the request's own view model. It is keyed as the phone's list and sheets key it, so the sheet's
 * rows and its pages read the request once.
 */
@Composable
internal fun ColumnScope.TvRequestPagesBound(
    page: TvRequestPageName,
    nav: TvRequestPageNav,
    runs: TvRequestRuns,
    onChanged: () -> Unit,
) {
    val viewModel =
        hiltViewModel<RequestDetailViewModel, RequestDetailViewModel.Factory>(
            key = "request-detail-${page.requestId}",
            creationCallback = { factory -> factory.create(page.requestId) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val detail = (state as? RequestDetailUiState.Ready)?.detail
    TvRequestPages(
        page = page,
        nav = nav,
        state = state,
        events = viewModel.events,
        given = viewModel.rememberTvActions(requestId = page.requestId, detail = detail, onBack = nav.pop),
        run = runs.of(page.requestId),
        onChanged = onChanged,
    )
}
