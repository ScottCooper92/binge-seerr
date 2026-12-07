package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.focus.TvUserMovesHost
import com.cooper.binge.companion.seerr.theme.SeerrTvTheme
import com.cooper.binge.companion.seerr.ui.ScopedViewModels
import com.cooper.binge.companion.seerr.ui.consent.ConsentViewModel
import com.cooper.homelab.core.uitv.consent.TvConsentGate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * The television shell of the app's own UI: setup while no server is saved, and once one is, the tab shell: the account avatar,
 * the tabs ([TvTab]) and the Settings gear across the bar. The account menu opens from the avatar at the bar's start, and
 * Settings opens as a sheet over the current tab.
 */
@Composable
internal fun TvSeerrShell(
    viewModel: TvHomeViewModel = hiltViewModel(),
    linkedRequests: Flow<Int> = emptyFlow(),
) {
    SeerrTvTheme {
        // The one wrapper that notes the user's D-pad presses, so an arrival whose target attaches late (the setup and
        // home pages each have one) never pulls focus back from where the user has moved.
        TvUserMovesHost {
            TvAppConsentGate {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                when (state) {
                    TvHomeUiState.Loading -> TvLoadingPlate()
                    // Each in its own view-model scope: a new connection gets new screens, not the last one's.
                    TvHomeUiState.Setup -> ScopedViewModels("setup") { TvSetupEntry() }
                    TvHomeUiState.Reconnect -> ScopedViewModels("reconnect") { TvReconnectEntry(onDisconnect = viewModel::disconnect) }
                    TvHomeUiState.Connected -> ScopedViewModels("connected") { TvConnectedShell(linkedRequests = linkedRequests) }
                }
            }
        }
    }
}

/** The shared consent gate on this app's [ConsentViewModel]: the stored answer in, the user's answer out. */
@Composable
internal fun TvAppConsentGate(
    viewModel: ConsentViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val consent by viewModel.consent.collectAsStateWithLifecycle()
    TvConsentGate(consent = consent, onAnswer = viewModel::answer, content = content)
}
