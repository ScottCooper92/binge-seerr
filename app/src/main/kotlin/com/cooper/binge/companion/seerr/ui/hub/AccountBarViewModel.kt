package com.cooper.binge.companion.seerr.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The signed-in user and their quota, as the account action in a title bar draws them. */
data class AccountBar(
    val account: HubAccount,
    val quota: HubQuota?,
)

/** The account in a title bar: read once per saved connection, and read again while the shell shows if it fails. Absent where the read fails, so a bar without it is simply a bar. */
sealed interface AccountBarState {
    data object Loading : AccountBarState

    data class Ready(
        val bar: AccountBar,
    ) : AccountBarState

    data object Absent : AccountBarState
}

/**
 * What the account action in the Search and Discover grid bars shows. It reads the user and quota alone, never the dashboard's counts or
 * downloads. Screens above the tab roots share nothing with the Settings dashboard, so each reads it afresh, `Lazily`.
 * The read is keyed on the saved credentials, so Edit connection to another account shows that account at once.
 */
@HiltViewModel
class AccountBarViewModel
    @Inject
    constructor(
        private val loader: HubOverviewLoader,
        connection: SeerrConnection,
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val reads = MutableStateFlow(0)
        private val shellVisible = MutableStateFlow(false)

        /** The last read of a saved connection's account failed; an absent connection is not a failure and is not retried. */
        private val failing = MutableStateFlow(false)

        val uiState: StateFlow<AccountBarState> =
            combine(connection.credentials.distinctUntilChanged(), reads) { credentials, _ -> credentials }
                .flatMapLatest { credentials ->
                    flow {
                        emit(AccountBarState.Loading)
                        val bar = credentials?.let { loader.accountBar() }
                        failing.value = credentials != null && bar == null
                        emit(bar?.let(AccountBarState::Ready) ?: AccountBarState.Absent)
                    }
                }.stateIn(viewModelScope, SharingStarted.Lazily, AccountBarState.Loading)

        init {
            // The same bounded backoff the hub heals with, while the shell that draws the account is showing.
            HubAutoRetry(
                scope = viewModelScope,
                health = failing.map { if (it) ConnectionHealth.CouldNotLoad else ConnectionHealth.Healthy },
                visible = shellVisible,
                dispatcher = dispatcher,
                retry = ::reload,
            )
        }

        /** Whether the shell that draws the account is showing: while it is, a failed read is read again. */
        fun setShellVisible(visible: Boolean) {
            shellVisible.value = visible
        }

        /** Reads a failed account again: the discovery tabs' Try again. It does nothing while the account has loaded, so a pull never drops it. */
        fun reload() {
            if (failing.value) reads.value++
        }
    }
