package com.cooper.binge.companion.seerr.ui.discover.title.season

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cooper.binge.companion.seerr.ui.discover.request.messageRes
import com.cooper.binge.companion.seerr.ui.openInBrowser

/** One episode of a show, over the season it is in. The request sheet is the show's, with that season ticked. */
@Composable
internal fun SeriesEpisodeEntry(
    tmdbId: Int,
    seasonNumber: Int,
    episodeNumber: Int,
    onBack: () -> Unit,
    onOpenShow: () -> Unit,
    onOpenEpisode: (seasonNumber: Int, episodeNumber: Int) -> Unit,
) {
    val viewModel =
        hiltViewModel<SeriesEpisodeViewModel, SeriesEpisodeViewModel.Factory>(
            key = "episode-$tmdbId-$seasonNumber-$episodeNumber",
            creationCallback = { it.create(tmdbId, seasonNumber, episodeNumber) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SeriesEpisodeEvent.Requested -> snackbar.showSnackbar(resources.getString(event.result.messageRes()))
            }
        }
    }
    SeriesEpisodeScreen(
        state = state,
        snackbar = snackbar,
        actions =
            SeriesEpisodeActions(
                onBack = onBack,
                onRetry = viewModel::load,
                onRequest = viewModel::openRequestSheet,
                onRequestSheetClose = viewModel::closeRequestSheet,
                onOpenStatus = viewModel::openStatusSheet,
                onCloseStatus = viewModel::closeStatusSheet,
                onOpenUrl = context::openInBrowser,
                onRequested = viewModel::requested,
                onOpenShow = onOpenShow,
                onOpenEpisode = onOpenEpisode,
            ),
    )
}
