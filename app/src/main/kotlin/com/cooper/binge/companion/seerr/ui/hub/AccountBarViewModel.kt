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

    /** [recoveries] counts the times a loaded account was read again after a tab failed and answered, so the tabs read again; it draws nothing. */
    data class Ready(
        val bar: AccountBar,
        val recoveries: Int = 0,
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

        /** The last read of a saved connection's account failed, or a tab failed to reach the server since it loaded; an absent connection is not a failure and is not retried. */
        private val failing = MutableStateFlow(false)

        /** The account the bar draws and the credentials it was read for, held so a read again leaves the avatar as it is. */
        private var held: Pair<Any?, AccountBar>? = null

        /** How many times a loaded account answered again after a tab failed; the tabs that failed read again on each. */
        private var recoveries = 0

        /** How many times a tab has marked the account failing, so a read can tell that a mark arrived while it was under way. */
        private var markCount = 0

        /** How many tab failures have marked the account failing since the app was last brought to the front, so a list that never loads cannot re-probe for ever. */
        private var tabMarks = 0

        val uiState: StateFlow<AccountBarState> =
            combine(connection.credentials.distinctUntilChanged(), reads) { credentials, _ -> credentials }
                .flatMapLatest { credentials ->
                    flow {
                        if (credentials == null) held = null
                        val keep = held?.takeIf { it.first == credentials }?.second
                        val wasFailing = failing.value
                        val marksAtStart = markCount
                        if (keep == null) emit(AccountBarState.Loading)
                        val bar = credentials?.let { loader.accountBar(fresh = wasFailing) }
                        // A mark made while this read was under way is not answered by it, so the account stays failing and is read again.
                        failing.value = credentials != null && (bar == null || markCount != marksAtStart)
                        when {
                            bar != null -> {
                                held = credentials to bar
                                if (keep != null && wasFailing) recoveries++
                                emit(AccountBarState.Ready(bar, recoveries))
                            }
                            // A read that fails again leaves the account the bar already draws: the avatar does not flicker or go.
                            keep != null -> emit(AccountBarState.Ready(keep, recoveries))
                            else -> emit(AccountBarState.Absent)
                        }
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

        /**
         * Whether the shell that draws the account is showing: while it is, a failed read is read again. Coming back to the front reads a
         * failed account at once rather than after the backoff's first wait, as the hub does (see [HubViewModel.setShellVisible]).
         */
        fun setShellVisible(visible: Boolean) {
            val wasVisible = shellVisible.value
            shellVisible.value = visible
            if (visible && !wasVisible) {
                tabMarks = 0
                reload()
            }
        }

        /** Reads a failed account again: the discovery tabs' Try again. It does nothing while the account has loaded, so a pull never drops it. */
        fun reload() {
            if (failing.value) reads.value++
        }

        /**
         * A discovery tab could not reach the server although the account had loaded, so the server went away since. The account is marked failing
         * and its bounded backoff reads it again; when it answers, [AccountBarState.Ready.recoveries] moves and the tab reads again. Nothing the
         * bar draws changes. A failure that is not the connection (a 500 from one list) is the tab's own and is not reported here.
         */
        fun tabCouldNotReach() {
            if (failing.value || held == null || tabMarks >= MAX_TAB_MARKS) return
            tabMarks++
            markCount++
            failing.value = true
        }
    }

private const val MAX_TAB_MARKS = 3
