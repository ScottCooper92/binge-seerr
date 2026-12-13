package com.cooper.binge.companion.seerr.ui.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.BingeConnectionStore
import com.cooper.binge.companion.seerr.auth.BingeHint
import com.cooper.binge.companion.seerr.auth.NoBingeConnectionStore
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.auth.SeerrConnectionHealth
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.seerr.isBlockedByLocalNetwork
import com.cooper.binge.companion.seerr.ui.Ticker
import com.cooper.homelab.core.flags.FeatureFlags
import com.cooper.homelab.core.flags.FixedFeatureFlags
import com.cooper.homelab.core.flags.Flags
import com.cooper.homelab.core.flags.SharedFlags
import com.cooper.homelab.core.server.network.LocalNetworkPermission
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The connected hub: the server card, the account in the bar, the counts, the downloading strip and the
 * manage rows, over the connection's live health. The overview loads once per connect or re-check
 * and never on the poll; the pending-request badge also refreshes on becoming visible, so returning
 * from a sub-screen picks up an approval without waiting on anything. A pull on the dashboard re-reads
 * the same, and the downloads with it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HubViewModel
    @Inject
    constructor(
        private val connection: SeerrConnection,
        private val loader: HubOverviewLoader,
        private val cache: HubOverviewCache,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        private val pollerTicker: Ticker = Ticker(),
        private val installCheck: BingeInstallCheck = NoBingeInstallCheck,
        private val bingeConnection: BingeConnectionStore = NoBingeConnectionStore,
        private val localNetwork: LocalNetworkPermission = LocalNetworkPermission.AlwaysGranted,
        featureFlags: FeatureFlags = FixedFeatureFlags(Flags.of(SharedFlags.BingePromotion to true, SharedFlags.ReviewPrompt to true)),
    ) : ViewModel() {
        private val recheckTrigger = MutableStateFlow(0)
        private val isProbing = MutableStateFlow(false)
        private val screenVisible = MutableStateFlow(false)

        /** The TV shell is composed and reads the account: held apart from [screenVisible], so a tab's leaving cannot switch the retry off for it. */
        private val shellVisible = MutableStateFlow(false)

        /** A pull's re-read is running; a second pull meanwhile is dropped. */
        private val pulling = MutableStateFlow(false)

        /** Bumped by a pull so the server's card is read again: its name and version can change on the server while the hub is open. */
        private val serverPulls = MutableStateFlow(0)

        /** Re-read on every arrival: installing Binge while this screen is backgrounded should flip the tile unprompted. */
        private val installedTrigger = MutableStateFlow(installCheck.isInstalled())

        /**
         * The last re-check the overview has been read again for. A re-check runs until this catches up with
         * [recheckTrigger]: the reload re-emits the remembered overview first, and that is not the server's answer (#983).
         */
        private val overviewReadFor = MutableStateFlow(0)

        /** Bumped by a manual/auto re-check and by the connection itself changing underneath this instance, with the re-check it is for. */
        private val reloads: Flow<Pair<Int, SeerrCredentials?>> =
            combine(recheckTrigger, connection.credentials.distinctUntilChanged()) { recheck, credentials -> recheck to credentials }

        private val reloadTrigger: Flow<SeerrCredentials?> = reloads.map { (_, credentials) -> credentials }

        /**
         * `flowOn(dispatcher)` per #177/#370: without it, [HubOverviewLoader.server]'s suspend call resumes on Main.
         * Failure is its own value rather than null, because a null cannot say "still reading" from "gave up".
         */
        private val server: Flow<ServerRead> =
            combine(reloadTrigger, serverPulls) { credentials, _ -> credentials }
                .flatMapLatest { credentials ->
                    flow {
                        val remembered = cache.serverFor(credentials)
                        emit(remembered?.let { ServerRead.Loaded(it) } ?: ServerRead.Pending)
                        val fresh = attempt { loader.server() }.getOrNull()
                        fresh?.let { cache.remember(credentials, server = it) }
                        // A failed refresh keeps the remembered server rather than blanking the hub.
                        if (fresh != null) {
                            emit(ServerRead.Loaded(fresh))
                        } else if (remembered == null) {
                            emit(ServerRead.Failed)
                        }
                    }
                }.flowOn(dispatcher)

        /** A re-check is still running: its probe has not answered, or the overview has not been read again for it. */
        private val rechecking: Flow<Boolean> =
            combine(isProbing, recheckTrigger, overviewReadFor) { probing, recheck, read -> probing || read < recheck }

        private val health: Flow<ConnectionHealth> =
            combine(connection.health, rechecking, connection.credentials) { health, probing, credentials ->
                if (probing) {
                    ConnectionHealth.Checking
                } else {
                    health.toConnectionHealth().orLocalNetworkDenied(credentials?.baseUrl, localNetwork)
                }
            }

        /** Same `flowOn(dispatcher)` reason as [server]: [HubOverviewLoader.load] suspends too. */
        private val overview: Flow<HubOverview> =
            reloads
                .flatMapLatest { (recheck, credentials) ->
                    flow {
                        val remembered = cache.overviewFor(credentials)
                        emit(remembered ?: HubOverview())
                        emit(refreshed(credentials, remembered, loader.load()))
                        overviewReadFor.value = recheck
                    }
                }.flowOn(dispatcher)

        /**
         * A good read is remembered. A transient failure keeps the remembered overview's content but
         * carries the failure, so health still reads CouldNotLoad and [HubAutoRetry] keeps retrying
         * under the stale-but-useful hub. A rejected session forgets it: permissions may be gone.
         */
        private fun refreshed(
            credentials: SeerrCredentials?,
            remembered: HubOverview?,
            fresh: HubOverview,
        ): HubOverview =
            when {
                fresh.userLoad == HubUserLoad.Loaded -> fresh.also { cache.remember(credentials, overview = it) }
                fresh.userLoad == HubUserLoad.Failed && remembered != null -> remembered.copy(userLoad = HubUserLoad.Failed)
                else -> fresh.also { cache.forgetOverview(credentials) }
            }

        /** A count read on becoming visible, overriding the overview's until the next re-check reloads everything. */
        private val refreshedPendingCount = MutableStateFlow<Int?>(null)

        private val downloadsPoller =
            DownloadsPoller(
                scope = viewModelScope,
                healthy = connection.health.map { it == SeerrConnectionHealth.Healthy },
                dispatcher = dispatcher,
                fetch = loader::activeDownloads,
                ticker = pollerTicker,
            )

        private val bingeStatus: Flow<BingeStatus> =
            combine(installedTrigger, bingeConnection.hasConnected, featureFlags.flags, ::bingeStatusOf)

        private val bingeHintDismissed: Flow<Boolean> =
            combine(bingeStatus, bingeConnection.dismissedHints) { status, dismissed -> status.hint()?.let { it in dismissed } ?: false }

        /** Folded together rather than added as more arguments: [combine] has no overload past five flows. */
        private val extras: Flow<HubExtras> = combine(downloadsPoller.downloading, bingeStatus, bingeHintDismissed, pulling, ::HubExtras)

        private val freshState: Flow<HubUiState> =
            combine(
                server,
                health,
                overview,
                extras,
                refreshedPendingCount,
            ) { server, health, overview, extras, pending ->
                // Not loaded is not ready: the overview carries the user's permissions, and every
                // manage row is gated on one, so a Ready built on the placeholder is a hub with
                // Requests alone — a settled-looking menu that then grows rows under a finger.
                when {
                    server is ServerRead.Failed ->
                        HubUiState.Error(health.takeIf { it.namesItsOwnCause() } ?: ConnectionHealth.Unreachable)
                    server !is ServerRead.Loaded || !overview.loaded -> HubUiState.Loading
                    else ->
                        HubUiState.Ready(
                            server = server.server,
                            health = effectiveHealth(health, overview),
                            overview = overview.copy(pendingRequestCount = pending ?: overview.pendingRequestCount),
                            downloading = extras.downloading,
                            bingeStatus = extras.bingeStatus,
                            bingeHintDismissed = extras.hintDismissed,
                            refreshing = extras.pulling,
                        )
                }
            }

        /** [freshState], with a problem held through the re-check that is meant to clear it: see [holdingProblem]. */
        val uiState: StateFlow<HubUiState> =
            freshState
                .scan<HubUiState, HubUiState>(HubUiState.Loading) { shown, fresh -> holdingProblem(shown, fresh) }
                .stateIn(viewModelScope, SharingStarted.Lazily, HubUiState.Loading)

        private val effectiveHealth: Flow<ConnectionHealth> =
            uiState.map {
                when (it) {
                    is HubUiState.Ready -> it.health
                    is HubUiState.Error -> it.health
                    HubUiState.Loading -> ConnectionHealth.Checking
                }
            }

        init {
            HubAutoRetry(
                scope = viewModelScope,
                health = effectiveHealth,
                visible = combine(screenVisible, shellVisible) { screen, shell -> screen || shell },
                dispatcher = dispatcher,
                retry = ::recheck,
            )
        }

        /**
         * Whether a screen that reads the hub is showing. Visible, the hub auto-retries a server that is not answering.
         * [dashboard] is a screen that reads the pending count and whether Binge is installed: it re-reads both. A screen
         * that reads only the health or the account passes false, so it doesn't fetch what it never draws (#827).
         * [downloads] is whether it also draws the downloads strip, which polls; only the phone's dashboard does, so TV
         * Settings, which reads the count and the install state but no downloads, passes false (#837).
         */
        fun setScreenVisible(
            visible: Boolean,
            dashboard: Boolean = true,
            downloads: Boolean = dashboard,
        ) {
            screenVisible.value = visible
            downloadsPoller.setScreenVisible(visible && downloads)
            if (visible && dashboard) {
                installedTrigger.value = installCheck.isInstalled()
                viewModelScope.launch(dispatcher) { rereadPendingCount() }
            }
        }

        /**
         * Whether the shell, which draws the account and the tabs this hub decides, is in front of the user: true while the app is resumed.
         * Visible, a failed account read retries whichever tab is open. Coming back to the front while the server is not answering probes at
         * once rather than after the backoff's first wait. It starts no poll, and it is separate from [setScreenVisible] because a tab's page
         * calls that and switches itself off when it leaves.
         */
        fun setShellVisible(visible: Boolean) {
            val wasVisible = shellVisible.value
            shellVisible.value = visible
            if (visible && !wasVisible && isNotAnswering()) recheck()
        }

        /** The hub is showing a problem page, or a dashboard whose account read failed: the server is not answering. */
        private fun isNotAnswering(): Boolean =
            when (val state = uiState.value) {
                is HubUiState.Error -> true
                is HubUiState.Ready -> state.health.isProblem()
                HubUiState.Loading -> false
            }

        /**
         * The dashboard's pull: re-reads what becoming visible does, the pending count and whether Binge is installed,
         * the downloads now rather than on the poll's next tick, and the server's card (its title and version). A pull while one is running is dropped.
         */
        fun refresh() {
            if (!pulling.compareAndSet(expect = false, update = true)) return
            installedTrigger.value = installCheck.isInstalled()
            serverPulls.value++
            viewModelScope.launch(dispatcher) {
                try {
                    coroutineScope {
                        launch { rereadPendingCount() }
                        launch { downloadsPoller.refreshNow() }
                    }
                } finally {
                    pulling.value = false
                }
            }
        }

        private suspend fun rereadPendingCount() {
            loader.pendingRequestCount()?.let { refreshedPendingCount.value = it }
        }

        /** Re-probes the server and reloads the overview: the "can't reach server" retry. */
        fun recheck() {
            refreshedPendingCount.value = null
            viewModelScope.launch(dispatcher) {
                isProbing.value = true
                try {
                    // The probe's outcome reaches health through the cached client's interceptor.
                    attempt { connection.api().authenticatedUser() }
                } finally {
                    isProbing.value = false
                }
            }
            recheckTrigger.value++
        }

        /** Closes the hint the tile is showing; the other state's hint, if the user reaches it later, is still shown. */
        fun dismissBingeHint() {
            viewModelScope.launch(dispatcher) { bingeStatus.first().hint()?.let { bingeConnection.dismissHint(it) } }
        }

        fun disconnect() {
            viewModelScope.launch(dispatcher) { connection.disconnect() }
        }
    }

/** What [HubUiState.Ready] carries beside the server, the health and the overview. */
private data class HubExtras(
    val downloading: List<HubDownload>,
    val bingeStatus: BingeStatus,
    val hintDismissed: Boolean,
    val pulling: Boolean,
)

/** What the first read of the server has said so far. */
private sealed interface ServerRead {
    data object Pending : ServerRead

    data class Loaded(
        val server: HubServer,
    ) : ServerRead

    data object Failed : ServerRead
}

private fun BingeStatus.hint(): BingeHint? =
    when (this) {
        BingeStatus.NotInstalled -> BingeHint.NotInstalled
        BingeStatus.NotConnected -> BingeHint.NotConnected
        BingeStatus.Connected -> BingeHint.Connected
        BingeStatus.Hidden -> null
    }

/**
 * Reconciles the monitor with the overview's `auth/me`: the monitor reaches Unreachable only after a
 * streak, so a lone transient failure would leave it Healthy over an all-denied hub. Only a Healthy
 * reading is overridden, and only once the overview has loaded.
 */
private fun effectiveHealth(
    health: ConnectionHealth,
    overview: HubOverview,
): ConnectionHealth =
    if (health != ConnectionHealth.Healthy || !overview.loaded) {
        health
    } else {
        when (overview.userLoad) {
            HubUserLoad.Rejected -> ConnectionHealth.Unauthorized
            HubUserLoad.Failed -> ConnectionHealth.CouldNotLoad
            HubUserLoad.Loaded, HubUserLoad.Pending -> ConnectionHealth.Healthy
        }
    }

/** A problem the hub can say more about than "unreachable", which a failed read of the server must not flatten back into it. */
private fun ConnectionHealth.namesItsOwnCause(): Boolean =
    this == ConnectionHealth.LocalNetworkDenied ||
        this == ConnectionHealth.ClientCertificateNeeded ||
        this == ConnectionHealth.CertificateRefused

internal fun SeerrConnectionHealth.toConnectionHealth(): ConnectionHealth =
    when (this) {
        SeerrConnectionHealth.Healthy -> ConnectionHealth.Healthy
        SeerrConnectionHealth.Unreachable -> ConnectionHealth.Unreachable
        SeerrConnectionHealth.Unauthorized -> ConnectionHealth.Unauthorized
        SeerrConnectionHealth.ClientCertificateNeeded -> ConnectionHealth.ClientCertificateNeeded
        SeerrConnectionHealth.CertificateRefused -> ConnectionHealth.CertificateRefused
        // Unchecked is every cold start: the credentials are saved and the overview has not landed
        // yet. NotConnected means they vanished mid-check, and the shell swaps to setup on it.
        SeerrConnectionHealth.Unchecked, SeerrConnectionHealth.NotConnected -> ConnectionHealth.Checking
    }

/**
 * An unreachable server on the user's own network, while the platform refuses this app that network,
 * is the permission and not the server. Judged when the health is read, so granting it in Settings and
 * retrying clears it; any other health, and any public server, is left as it was.
 */
internal fun ConnectionHealth.orLocalNetworkDenied(
    baseUrl: String?,
    permission: LocalNetworkPermission,
): ConnectionHealth =
    if (this == ConnectionHealth.Unreachable && baseUrl?.isBlockedByLocalNetwork(permission) == true) {
        ConnectionHealth.LocalNetworkDenied
    } else {
        this
    }

/**
 * What the hub shows next, given what it [shown] and the [fresh] state. A re-check passes through Checking, and on its
 * way the server and the overview re-emit what is remembered: shown as is, that is the dashboard, let back in before
 * anything has answered, then taken away again. So while the last settled state named a problem, a Checking or Loading
 * state keeps naming it, marked rechecking, until the re-check settles on a health of its own (#873). A cold start has no
 * earlier problem, so it still shows the remembered dashboard while it checks.
 */
internal fun holdingProblem(
    shown: HubUiState,
    fresh: HubUiState,
): HubUiState {
    val held =
        when (shown) {
            is HubUiState.Error -> shown.health
            is HubUiState.Ready -> shown.health.takeIf { it.isProblem() }
            HubUiState.Loading -> null
        } ?: return fresh
    return when (fresh) {
        is HubUiState.Ready -> if (fresh.health == ConnectionHealth.Checking) fresh.copy(health = held, rechecking = true) else fresh
        HubUiState.Loading ->
            when (shown) {
                is HubUiState.Error -> shown.copy(rechecking = true)
                is HubUiState.Ready -> shown.copy(rechecking = true)
                HubUiState.Loading -> fresh
            }
        is HubUiState.Error -> fresh
    }
}
