package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.seerr.toServerIconUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * What the request sheet's header says of the server it sends to. [Ready] holds null where the server could not be read, and the header
 * then names the app and keeps its own mark: the sheet never waits on this, and nothing under the header moves when it lands.
 */
sealed interface TvRequestServerState {
    data object Loading : TvRequestServerState

    data class Ready(
        val name: String?,
        val iconUrl: String?,
    ) : TvRequestServerState
}

/** The connected server's name and icon address, read once for the request sheet's header. */
@HiltViewModel
class TvRequestServerViewModel
    @Inject
    constructor(
        connection: SeerrConnection,
    ) : ViewModel() {
        val uiState: StateFlow<TvRequestServerState> =
            flow {
                val iconUrl = attempt { connection.current().baseUrl }.getOrNull()?.toServerIconUrl()
                val name = (connection.cachedProfileOrNull() ?: attempt { connection.profile() }.getOrNull())?.displayTitle
                emit(TvRequestServerState.Ready(name, iconUrl))
            }.stateIn(viewModelScope, SharingStarted.Lazily, TvRequestServerState.Loading)
    }
