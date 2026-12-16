package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.nav.TvPageWithOverlay
import com.cooper.binge.companion.seerr.demo.isDemoOrigin
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.telemetry.LocalAnalytics
import com.cooper.binge.companion.seerr.telemetry.screenName
import com.cooper.binge.companion.seerr.ui.ScopedViewModels
import com.cooper.binge.companion.seerr.ui.hub.HubOverview
import com.cooper.binge.companion.seerr.ui.hub.HubSection
import com.cooper.binge.companion.seerr.ui.hub.HubUiState
import com.cooper.binge.companion.seerr.ui.hub.HubViewModel
import com.cooper.binge.companion.seerr.ui.hub.ShellVisibleWhileResumed
import com.cooper.binge.companion.seerr.ui.hub.rememberHubRecoveries
import com.cooper.binge.companion.seerr.ui.issues.IssueFilter
import com.cooper.binge.companion.seerr.ui.requests.RequestFilter
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.settings.SettingsUiState
import com.cooper.binge.companion.seerr.ui.settings.SettingsViewModel
import com.cooper.binge.companion.seerr.ui.settings.SignInKind
import com.cooper.binge.companion.seerr.ui.tv.discover.TvHubEntry
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestServerViewModel
import com.cooper.binge.companion.seerr.ui.tv.discover.TvSearchEntry
import com.cooper.binge.companion.seerr.ui.tv.requests.KEY_MY_REQUESTS
import com.cooper.binge.companion.seerr.ui.tv.requests.TvLinkedRequestEntry
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestDecisionEntry
import com.cooper.binge.companion.seerr.ui.tv.requests.opensDecision
import com.cooper.binge.companion.seerr.ui.tv.requests.titleRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * The connected television: the account avatar, the tabs and the Settings gear across the design system's top bar, each tab bound to the
 * same ViewModel as its phone screen. Requests and Issues are always the app's own; Search, Movies and TV are the discovery tabs, always
 * offered, and the app opens on Movies. Settings opens as a sheet over the tab, the account as the
 * avatar's menu, and the edit-connection form as a full-screen layer above everything.
 */
@Composable
internal fun TvConnectedShell(
    hubViewModel: HubViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    // A request's link, from a notification or a host's hand-off: its page opens over Requests.
    linkedRequests: Flow<Int> = emptyFlow(),
) {
    // The hub state the account menu reads, for the signed-in user's id and which tabs are offered.
    val hub by hubViewModel.uiState.collectAsStateWithLifecycle()
    RetryWhileShellShows(hubViewModel)
    val recoveries = rememberHubRecoveries(hub)
    val overview = (hub as? HubUiState.Ready)?.overview
    val account = overview?.account
    val pages = rememberTvOpenPages()
    val resolved = hub !is HubUiState.Loading
    val home = TvTab.Movies
    val tabs = offeredTabs(overview, resolved = resolved)
    // Until the server has said which tabs this account gets, the ones it decides stand, hidden, so a tab kept across a rotation is not dropped early.
    val pending = if (resolved) emptySet() else ServerGatedTabs
    var chosenTab by rememberSaveable { mutableStateOf(home) }
    // A tab withdrawn under the user (a permission change, a reconnect as someone else) hands over to the start
    // tab at once; the effect then drops its pages and settles the choice.
    val tab = chosenTab.takeIf { it in tabs } ?: home
    LaunchedEffect(tabs) {
        pages.reconcile(TvDestination.Hub, tabs.mapNotNull { it.destination })
        if (chosenTab !in tabs) chosenTab = home
    }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val accountSettings = rememberTvAccountSettings()
    // A link to one request, until its title's page has taken over from it.
    var linkedRequest by rememberSaveable { mutableStateOf<Int?>(null) }
    val openSheet = rememberSheetOpener(settingsViewModel) { sheet = true }
    LaunchedEffect(linkedRequests) {
        linkedRequests.collect { id ->
            sheet = false
            chosenTab = TvTab.Requests
            linkedRequest = id
        }
    }
    val analytics = LocalAnalytics.current
    val screen = (if (sheet) TvDestination.Settings else tab.destination ?: TvDestination.Hub).screenName()
    LaunchedEffect(tab, sheet) { analytics.screen(screen) }
    var editingConnection by rememberSaveable { mutableStateOf(false) }
    val stack = viewModel<TvOverlayStack>()
    val openTitle: (RequestItem) -> Unit = { item -> stack.open(item.titleRef()) }
    val openRequest: (RequestItem) -> Unit = { item ->
        // A card's own request is what its title opens on, as a notification's link does, so a failed or processing one is a press away.
        if (item.opensDecision()) pages[TvDestination.Hub].detailId = item.id else stack.open(item.titleRef(openRequest = true))
    }
    val destination = tab.destination
    val seeAllPage = destination?.takeIf { pages[it].drawsSeeAll(account?.id) }
    val content = remember { FocusRequester() }
    TvOverlayHost(stack) {
        ReturnToAvatarWhenWatchlistCloses(stack, accountSettings)
        TvTabShell(
            tab = tab,
            tabs = tabs,
            home = home,
            pendingTabs = pending,
            overlayOpen = destination?.let { pages[it].drawsSeeAll(account?.id) } == true,
            onSelectTab = { selected -> if (selected == tab) destination?.let(pages::clear) else chosenTab = selected },
            sheetOpen = sheet,
            accountSheetOpen = accountSettings.open,
            accountReturnEpoch = accountSettings.returnEpoch,
            onOpenSheet = { openSheet(TvDestination.Settings) },
            onCloseSheet = { sheet = false },
            account = rememberShellAccount(hubViewModel, hub, settingsViewModel, stack, accountSettings),
            contentRequester = content,
            topLayer =
                topLayer(
                    editingConnection = editingConnection,
                    linkedRequest = linkedRequest,
                    onLinkResolved = { item ->
                        linkedRequest = null
                        stack.open(item.titleRef(openRequest = true))
                    },
                    detail = destination?.let { detailPage(it, pages[it], openTitle) },
                ),
            onCloseTopLayer = {
                when {
                    editingConnection -> editingConnection = false
                    linkedRequest != null -> linkedRequest = null
                    else -> pages.closeDetail(destination)
                }
            },
            sheet = { closer -> TvSettingsEntry(onDismissRequest = closer::close, closer = closer, viewModel = settingsViewModel) },
        ) { current ->
            val overlay = seeAllPage?.let { tabPages(it, pages, seeAllAccountId = account?.id, onOpenRequest = openRequest) }
            TvPageWithOverlay(overlay) {
                TvTabPage(current, pages, stack, recoveries, onReconnect = { editingConnection = true }, onOpenRequest = openRequest)
            }
        }
        accountSettings.Sheet(account?.id)
    }
}

/** The avatar's menu: who is signed in, what it opens (the watchlist, the account's settings) and how it signs out. */
@Composable
private fun rememberShellAccount(
    hubViewModel: HubViewModel,
    hub: HubUiState,
    settingsViewModel: SettingsViewModel,
    stack: TvOverlayStack,
    accountSettings: TvAccountSettings,
): TvTopBarAccount {
    val settings by settingsViewModel.uiState.collectAsStateWithLifecycle()
    return rememberTvAccount(
        hubViewModel = hubViewModel,
        hub = hub,
        demo = (hub as? HubUiState.Ready)?.server?.baseUrl?.isDemoOrigin() == true,
        // Only a session sign-in has a session to end; a server's API key has nothing to sign out of.
        onSignOut = settingsViewModel::signOut.takeIf { settings.signsInWithSession() },
        onOpenWatchlist = stack::openWatchlist,
        onOpenSettings = accountSettings::show,
    )
}

/**
 * The account and the tabs the server decides come from [hub], so a failed read of them retries while the shell is in front, on whichever
 * tab is open, and stops when the app leaves the front. A tab's own page that reads the same hub switches itself off when it leaves, which
 * this does not follow.
 */
@Composable
private fun RetryWhileShellShows(hub: HubViewModel) {
    ShellVisibleWhileResumed(hub, hub::setShellVisible)
}

/** The layer over the whole shell, if one is open: the connection form, a linked request on its way to its title, or the tab's open page. */
private fun topLayer(
    editingConnection: Boolean,
    linkedRequest: Int?,
    onLinkResolved: (RequestItem) -> Unit,
    detail: (@Composable (TvOverlayCloser) -> Unit)?,
): (@Composable (TvOverlayCloser) -> Unit)? =
    when {
        editingConnection -> {
            { closer -> ScopedViewModels("edit-connection") { TvEditConnectionOverlay(onDone = closer::close) } }
        }
        linkedRequest != null -> {
            { closer ->
                ScopedViewModels("linked-request-$linkedRequest") {
                    TvLinkedRequestEntry(requestId = linkedRequest, onResolved = onLinkResolved, onDone = closer::close)
                }
            }
        }
        else -> detail
    }

/** The page of one tab: the board each is, or for a discovery tab the hub, whose pages open over the shell through [stack]. */
@Composable
private fun TvTabPage(
    tab: TvTab,
    pages: TvOpenPages,
    stack: TvOverlayStack,
    recoveries: Int,
    onReconnect: () -> Unit,
    onOpenRequest: (RequestItem) -> Unit,
    // The shell's hub, which a discovery tab's Try again re-checks beside its own rows.
    hubViewModel: HubViewModel = hiltViewModel(),
) {
    when (tab) {
        // Requests is what needs attention: the rows over a backdrop, once the server answers.
        TvTab.Requests ->
            TvHomeEntry(
                onReconnect = onReconnect,
                onOpenRequest = onOpenRequest,
                onSeeAll = { pages[TvDestination.Hub].seeAll = it.name },
                onSeeAllMine = { pages[TvDestination.Hub].seeAll = SEE_ALL_MINE },
            )
        TvTab.Issues ->
            TvIssuesEntry(
                onOpenIssue = { pages[TvDestination.Issues].detailId = it },
                onSeeAll = { pages[TvDestination.Issues].seeAll = it.name },
            )
        TvTab.Movies ->
            TvHubEntry(
                HubTab.Movies,
                onRecheckHub = hubViewModel::recheck,
                recoveries = recoveries,
                onOpenTitle = stack::open,
                onOpenGrid = stack::open,
                onOpenList = stack::openList,
            )
        TvTab.Tv ->
            TvHubEntry(
                HubTab.Series,
                onRecheckHub = hubViewModel::recheck,
                recoveries = recoveries,
                onOpenTitle = stack::open,
                onOpenGrid = stack::open,
                onOpenList = stack::openList,
            )
        TvTab.Search -> TvSearchEntry(onOpen = stack::open, onRecheckHub = hubViewModel::recheck)
    }
}

private fun SettingsUiState.signsInWithSession(): Boolean = (this as? SettingsUiState.Ready)?.connection?.signInKind == SignInKind.Session

/**
 * Opens a sheet. Settings is held back until its state is ready, so it opens on its page rather than a loading line; its
 * state is collected from the shell's start, so that is rarely a wait.
 */
@Composable
private fun rememberSheetOpener(
    settingsViewModel: SettingsViewModel,
    open: (TvDestination) -> Unit,
): (TvDestination) -> Unit {
    val settings by settingsViewModel.uiState.collectAsStateWithLifecycle()
    var settingsPending by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(settingsPending, settings) {
        if (settingsPending && settings is SettingsUiState.Ready) {
            settingsPending = false
            open(TvDestination.Settings)
        }
    }
    return { opened ->
        if (opened == TvDestination.Settings && settings !is SettingsUiState.Ready) settingsPending = true else open(opened)
    }
}

/** Home's see-all key for the signed-in user's own requests, which belong to no filter. */
private const val SEE_ALL_MINE = KEY_MY_REQUESTS

/**
 * Whether the tab's see-all page has anything to draw. The user's own requests need the account, which a failed hub load leaves unknown:
 * restored over that, nothing would be drawn, so the page under it would still be told an overlay covers it and nothing could take focus.
 */
internal fun TvTabPages.drawsSeeAll(accountId: Int?): Boolean = seeAll != null && (seeAll != SEE_ALL_MINE || accountId != null)

/** Home's see-all page over its rows: a filter's grid, or the user's own requests. A request's page opens above it, over the bar. */
@Composable
private fun TvHubPages(
    pages: TvTabPages,
    seeAllAccountId: Int?,
    onOpenRequest: (RequestItem) -> Unit,
) {
    when (val seeAll = pages.seeAll) {
        null -> Unit
        SEE_ALL_MINE ->
            if (seeAllAccountId != null) {
                TvAccountRequestsGridOverlay(
                    accountId = seeAllAccountId,
                    detailOpen = pages.detailId != null,
                    onOpenRequest = onOpenRequest,
                    onDone = { pages.seeAll = null },
                )
            }
        else ->
            TvRequestsGridOverlay(
                filter = RequestFilter.valueOf(seeAll),
                detailOpen = pages.detailId != null,
                onOpenRequest = onOpenRequest,
                onDone = { pages.seeAll = null },
            )
    }
}

/** The Issues tab's see-all page over its board. An issue's page opens above it, over the bar. */
@Composable
private fun TvIssuesPages(pages: TvTabPages) {
    pages.seeAll?.let { name ->
        TvIssuesGridOverlay(
            filter = IssueFilter.valueOf(name),
            detailOpen = pages.detailId != null,
            onOpenIssue = { pages.detailId = it },
            onDone = { pages.seeAll = null },
        )
    }
}

/**
 * The tab's open title over the bar: a pending request's decision sheet on Home, an issue's sheet on Issues. Each page has its own view
 * models, cleared when it closes: a reopened page starts fresh, and nothing piles up in the activity's store or outlives a
 * change of server (#789).
 */
private fun detailPage(
    tab: TvDestination,
    pages: TvTabPages,
    onOpenTitle: (RequestItem) -> Unit,
): (@Composable (TvOverlayCloser) -> Unit)? {
    val id = pages.detailId ?: return null
    return when (tab) {
        TvDestination.Hub -> {
            { closer ->
                ScopedViewModels("request-decision-$id") {
                    val server by hiltViewModel<TvRequestServerViewModel>().uiState.collectAsStateWithLifecycle()
                    TvRequestDecisionEntry(requestId = id, closer = closer, onOpenTitle = onOpenTitle, server = server)
                }
            }
        }
        TvDestination.Issues -> {
            { closer ->
                ScopedViewModels("issue-detail-$id") {
                    val server by hiltViewModel<TvRequestServerViewModel>().uiState.collectAsStateWithLifecycle()
                    TvIssueSheetEntry(issueId = id, onDone = closer::close, closer = closer, server = server)
                }
            }
        }
        TvDestination.Settings -> null
    }
}

/** Each tab's see-all page over its board, chosen by tab. */
private fun tabPages(
    tab: TvDestination,
    pages: TvOpenPages,
    seeAllAccountId: Int?,
    onOpenRequest: (RequestItem) -> Unit,
): (@Composable BoxScope.() -> Unit)? =
    when (tab) {
        TvDestination.Hub -> {
            { TvHubPages(pages[tab], seeAllAccountId, onOpenRequest) }
        }
        TvDestination.Issues -> {
            { TvIssuesPages(pages[tab]) }
        }
        TvDestination.Settings -> null
    }

/** The tabs the server decides: they stay hidden until it has said what this account gets. */
internal val ServerGatedTabs: Set<TvTab> = setOf(TvTab.Requests, TvTab.Issues)

/**
 * The tabs the bar can offer, in order, each with its own rule over what the server has said of this account. The discovery tabs are always offered; Requests and Issues follow the phone's rule for the matching hub section. While the server has not answered
 * ([resolved] false) they all stand, and once it has answered without an account only Requests does.
 */
internal fun offeredTabs(
    overview: HubOverview?,
    resolved: Boolean,
): List<TvTab> =
    TvTab.entries.filter { tab ->
        when {
            tab.isDiscovery -> true
            !resolved -> true
            overview == null -> tab == TvTab.Requests
            tab == TvTab.Requests -> HubSection.Requests.isVisible(overview)
            else -> HubSection.Issues.isVisible(overview)
        }
    }
