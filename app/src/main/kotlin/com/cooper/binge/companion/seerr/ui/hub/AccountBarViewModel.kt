package com.cooper.binge.companion.seerr.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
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
 * The read is keyed on the saved credentials, so Edit connection to another account shows that account at once. A read that failed is read
 * again when the shell's hub sees the server answer again ([recovered]) or on Try again ([reload]), and by no timer of its own.
 */
@HiltViewModel
class AccountBarViewModel
    @Inject
    constructor(
        private val loader: HubOverviewLoader,
        connection: SeerrConnection,
    ) : ViewModel() {
        private val reads = MutableStateFlow(0)

        /** The last read of a saved connection's account failed; an absent connection is not a failure. */
        private val failing = MutableStateFlow(false)

        /** The last recovery count acted on, so a count seen twice reads nothing twice. */
        private var recoveries = 0

        /** A recovery arrived while the first read was still running: if that read then fails, it is read once more. */
        private var recoveryWaiting = false

        val uiState: StateFlow<AccountBarState> =
            combine(connection.credentials.distinctUntilChanged(), reads) { credentials, _ -> credentials }
                .flatMapLatest { credentials ->
                    flow {
                        emit(AccountBarState.Loading)
                        val bar = credentials?.let { loader.accountBar() }
                        failing.value = credentials != null && bar == null
                        emit(bar?.let(AccountBarState::Ready) ?: AccountBarState.Absent)
                        if (failing.value && recoveryWaiting) reads.value++
                        recoveryWaiting = false
                    }
                }.stateIn(viewModelScope, SharingStarted.Lazily, AccountBarState.Loading)

        /**
         * The server has answered again after failing, [count] times in all. A failed read is read again; a loaded account is left as it is,
         * and a count already seen does nothing, so an account that fails again is not read in a loop.
         */
        fun recovered(count: Int) {
            if (count <= recoveries) return
            recoveries = count
            if (failing.value) reads.value++ else recoveryWaiting = uiState.value == AccountBarState.Loading
        }

        /** Reads a failed account again: the discovery tabs' Try again. It does nothing while the account has loaded, so a pull never drops it. */
        fun reload() {
            if (failing.value) reads.value++
        }
    }
