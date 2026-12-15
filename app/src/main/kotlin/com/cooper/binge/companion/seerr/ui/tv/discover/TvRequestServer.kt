package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.seerr.phoneWebRoot
import com.cooper.binge.companion.seerr.seerr.toServerIconUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * What the header of the title's sheets says of the server, and what the report code needs of it. [Ready] holds null where the server
 * could not be read, and the header then names the app and keeps its own mark: a sheet never waits on this, and nothing under the header
 * moves when it lands. [reportRoot] is the address a phone opens the server's pages under, and [tvRoot] the one this TV uses; both end in a
 * slash, and both are null where the connection could not be read, so there is no code to write.
 */
sealed interface TvRequestServerState {
    data object Loading : TvRequestServerState

    data class Ready(
        val name: String?,
        val iconUrl: String?,
        val reportRoot: String? = null,
        val tvRoot: String? = null,
        val instanceId: String? = null,
        /** The edition's own name, which the report page names the server by. */
        val editionName: String? = null,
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
                val baseUrl = attempt { connection.current().baseUrl }.getOrNull()
                val profile = connection.cachedProfileOrNull() ?: attempt { connection.profile() }.getOrNull()
                emit(
                    TvRequestServerState.Ready(
                        name = profile?.displayTitle,
                        iconUrl = baseUrl?.toServerIconUrl(),
                        reportRoot = baseUrl?.let { profile?.phoneWebRoot(it) ?: it },
                        tvRoot = baseUrl,
                        instanceId = profile?.instanceId,
                        editionName = profile?.variant?.displayName,
                    ),
                )
            }.stateIn(viewModelScope, SharingStarted.Lazily, TvRequestServerState.Loading)
    }
