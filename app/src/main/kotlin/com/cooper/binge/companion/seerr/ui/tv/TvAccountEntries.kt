package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.hub.HubUiState
import com.cooper.binge.companion.seerr.ui.hub.HubViewModel
import com.cooper.binge.companion.seerr.ui.requests.RequestItem
import com.cooper.binge.companion.seerr.ui.tv.account.TvAccountSettingsSheet
import com.cooper.binge.companion.seerr.ui.tv.hub.tvAccountMenu
import com.cooper.binge.companion.seerr.ui.tv.requests.TvMyRequests
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestsGridContent
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserDetailViewModel
import com.cooper.binge.companion.seerr.ui.users.requestsRefresh
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/**
 * Who is signed in, as the bar's account menu (#1916): the hub's account for the header, and the account's own detail once it has an
 * id (the same [UserDetailViewModel] as Home's own-requests row). [onOpenSettings] opens the account's settings sheet. The detail and the quota are read when that ViewModel is created;
 * the menu being open only marks it visible, which runs its minute clock. [onSignOut] is null for a
 * connection with no session to end.
 */
@Composable
internal fun rememberTvAccount(
    hubViewModel: HubViewModel,
    hub: HubUiState,
    demo: Boolean,
    onSignOut: (() -> Unit)?,
    onOpenWatchlist: () -> Unit,
    onOpenSettings: () -> Unit,
): TvTopBarAccount {
    val account = (hub as? HubUiState.Ready)?.overview?.account
    if (account == null) {
        // Still loading while the hub is, failed once it has answered without an account.
        return tvAccountMenu(
            account = null,
            detail = null,
            accountFailed = hub !is HubUiState.Loading,
            onRetry = hubViewModel::recheck,
            onSignOut = null,
            demo = demo,
        )
    }
    val viewModel = accountViewModel(account.id)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    return tvAccountMenu(
        account = account,
        detail = state,
        accountFailed = false,
        onRetry = viewModel::reload,
        onSignOut = onSignOut,
        demo = demo,
        onOpenWatchlist = onOpenWatchlist,
        onOpenSettings = onOpenSettings,
        whileOpen = {
            DisposableEffect(viewModel) {
                viewModel.setScreenVisible(true)
                onDispose { viewModel.setScreenVisible(false) }
            }
        },
    )
}

/**
 * The signed-in user's own requests as a Home row, on the one [UserDetailViewModel] the account menu and the see-all grid share.
 * Null while the account is unknown, which leaves Home to the server's filters.
 */
@Composable
internal fun rememberMyRequests(
    accountId: Int?,
    onSeeAll: () -> Unit,
): TvMyRequests? {
    accountId ?: return null
    val viewModel = accountViewModel(accountId)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val requests = viewModel.requests.collectAsLazyPagingItems()
    // The list reads the request cache, which a moderation updates. A return still re-reads it
    // here for changes made elsewhere; the first resume finds it still on its first load and
    // leaves it be. The ViewModel's visibility belongs to the account menu.
    LifecycleResumeEffect(requests) {
        if (requests.loadState.refresh !is LoadState.Loading) requests.refresh()
        onPauseOrDispose {}
    }
    val count =
        when (val ready = state) {
            is UserDetailUiState.Ready -> ready.detail.item.requestCount
            is UserDetailUiState.Seeded -> ready.item.requestCount
            else -> null
        }
    val refresh = state.requestsRefresh
    return TvMyRequests(
        rows = requests.toRows(refresh) { it.id },
        count = count,
        onSeeAll = onSeeAll,
        onRetry = requests::retry,
    )
}

/** The signed-in user's [UserDetailViewModel], under one key so the menu, Home's row and the see-all grid share the one paged list. */
@Composable
private fun accountViewModel(accountId: Int): UserDetailViewModel =
    hiltViewModel<UserDetailViewModel, UserDetailViewModel.Factory>(
        key = "account-$accountId",
        creationCallback = { factory -> factory.create(accountId) },
    )

/** Every request the signed-in user has made, as a paged grid above Home, on the same ViewModel as the account menu. */
@Composable
internal fun TvAccountRequestsGridOverlay(
    accountId: Int,
    detailOpen: Boolean,
    onOpenRequest: (RequestItem) -> Unit,
    onDone: () -> Unit,
    viewModel: UserDetailViewModel = accountViewModel(accountId),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val requests = viewModel.requests.collectAsLazyPagingItems()
    val count =
        when (val ready = state) {
            is UserDetailUiState.Ready -> ready.detail.item.requestCount
            is UserDetailUiState.Seeded -> ready.item.requestCount
            else -> null
        }
    val refresh = state.requestsRefresh
    val heading = stringResource(R.string.tv_account_your_requests)
    TvRequestsGridContent(
        heading = if (count != null) stringResource(R.string.tv_filter_with_count, heading, count) else heading,
        emptyBody = stringResource(UiR.string.requests_empty_own),
        rows = requests.toRows(refresh) { it.id },
        detailOpen = detailOpen,
        onOpenDetail = onOpenRequest,
        onRetryLoad = { requests.retry() },
        onBack = onDone,
        now = (state as? UserDetailUiState.Ready)?.now ?: System.currentTimeMillis(),
    )
}

/**
 * The account's own settings sheet, which the avatar's menu opens (Your settings), and the epoch that hands focus back to the avatar once it
 * has closed. Only an account that may edit its settings has the row, so the sheet is only ever asked for by one.
 */
@Stable
internal class TvAccountSettings(
    open: Boolean,
) {
    var open by mutableStateOf(open)
        private set

    /** The watchlist has been opened and its close is still owed a return to the avatar. */
    var watchlistWasOpened = false

    /** Moves each time the sheet closes, which the bar reads as "put focus on the avatar once". */
    var returnEpoch by mutableIntStateOf(0)
        private set

    fun show() {
        open = true
    }

    fun close() {
        open = false
        returnToAvatar()
    }

    /** Asks the bar to put focus on the avatar once, for a page the avatar's menu opened having closed. */
    fun returnToAvatar() {
        returnEpoch++
    }

    /** The sheet for [userId], while it is open and the account is known. */
    @Composable
    fun Sheet(userId: Int?) {
        if (open && userId != null) TvAccountSettingsSheet(userId = userId, restoreTo = null, onClosed = ::close)
    }
}

@Composable
internal fun rememberTvAccountSettings(): TvAccountSettings =
    rememberSaveable(saver = Saver(save = { it.open }, restore = { TvAccountSettings(it) })) { TvAccountSettings(false) }

/**
 * Hands focus back to the avatar once the watchlist the avatar's menu opened has closed, as it does for the settings sheet. The watchlist is
 * a page over the shell, so without this the shell's hand-back lands on the page below, the hero, instead of on the menu that opened it.
 * Compose it inside the shell, not beside it: the shell may be gone while the watchlist is up, and the bar only takes the epoch's move
 * once it has composed, so the move is made from the shell's own composition.
 */
@Composable
internal fun ReturnToAvatarWhenWatchlistCloses(
    stack: TvOverlayStack,
    accountSettings: TvAccountSettings,
) {
    val open = TvWatchlistRef in stack.backStack
    LaunchedEffect(open) {
        if (open) {
            accountSettings.watchlistWasOpened = true
        } else if (accountSettings.watchlistWasOpened) {
            accountSettings.watchlistWasOpened = false
            accountSettings.returnToAvatar()
        }
    }
}
