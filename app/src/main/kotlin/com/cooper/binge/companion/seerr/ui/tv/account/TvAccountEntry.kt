package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvProfilePage
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.GridPreset
import com.cooper.binge.companion.seerr.ui.DiscoverGridRoute
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.tv.TV_ROW_ITEM_CAP
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.rememberTvRowExtras
import com.cooper.binge.companion.seerr.ui.tv.hubFailure
import com.cooper.binge.companion.seerr.ui.tv.requests.KEY_MY_REQUESTS
import com.cooper.binge.companion.seerr.ui.tv.requests.titleRef
import com.cooper.binge.companion.seerr.ui.tv.toRows
import com.cooper.binge.companion.seerr.ui.users.TitleCardItem
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserDetailViewModel
import com.cooper.binge.companion.seerr.ui.users.requestsRefresh
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

internal const val KEY_WATCHLIST = "watchlist"
internal const val KEY_RECENTLY_WATCHED = "recently-watched"

/**
 * The signed-in user's page on the design system's profile page, over the phone's [UserDetailViewModel] for them: their header, quota and
 * counts, then their requests, their watchlist and what they recently watched as rows. It is an entry on the overlay stack, so the view
 * model is the entry's own and ends with it, and [closer], the surface's, is what Back calls. A title opens above the page through
 * [onOpenTitle]; a see-all opens the watchlist's grid above it through [onOpenGrid], or the requests' grid, which lives over Home, through
 * [onSeeAllRequests]. Your settings opens the account's settings as a side sheet over the page and hands focus back to the page.
 */
@Composable
internal fun TvAccountEntry(
    ref: TvAccountRef,
    closer: TvOverlayCloser,
    onOpenTitle: (TvTitleRef) -> Unit,
    onOpenGrid: (DiscoverGridRoute) -> Unit,
    onSeeAllRequests: () -> Unit,
) {
    val viewModel =
        hiltViewModel<UserDetailViewModel, UserDetailViewModel.Factory>(
            key = "tv-account-page-${ref.userId}",
            creationCallback = { it.create(ref.userId) },
        )
    DisposableEffect(viewModel) {
        viewModel.setScreenVisible(true)
        onDispose { viewModel.setScreenVisible(false) }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val requests = viewModel.requests.collectAsLazyPagingItems()
    val requestRows = requests.toRows(state.requestsRefresh) { it.id }
    val live = (0 until minOf(requestRows.count, TV_ROW_ITEM_CAP)).mapNotNull { requestRows.at(it) }
    val shown = rememberKeptRequests(live)
    val detail = (state as? UserDetailUiState.Ready)?.detail
    val view = state.toAccountState()
    val watchlistTitle = stringResource(AdminR.string.user_watchlist)
    val requestsTitle = stringResource(R.string.tv_account_your_requests)
    val recentTitle = stringResource(AdminR.string.user_recently_watched)
    val requestsHeading =
        withCount(
            requestsTitle,
            (state as? UserDetailUiState.Ready)?.detail?.item?.requestCount?.takeIf {
                it >=
                    shown.size
            },
        )
    val watchlist = detail?.watchlist.orEmpty()
    val recent = detail?.watch?.recentlyWatched.orEmpty()
    val accountExtras = TvAccountExtras(accountKeyTitles(shown, watchlist, recent), rememberTvRowExtras("tv-account-extras-${ref.userId}"))
    val rows =
        TvAccountRows(
            requests =
                TvHubRow(
                    key = KEY_MY_REQUESTS,
                    title = requestsHeading,
                    items = shown.map { accountExtras.filled(requestCardKey(it), it.toHubItem()) },
                    onSeeAll = onSeeAllRequests.takeIf { (detail?.item?.requestCount ?: requestRows.count) > TV_ROW_ITEM_CAP },
                    failure = requestRows.hubFailure(requests::retry),
                    loops = false,
                ),
            watchlist =
                TvHubRow(
                    key = KEY_WATCHLIST,
                    title = withCount(watchlistTitle, detail?.watchlistCount),
                    items = watchlist.map { accountExtras.filled(titleCardKey(KEY_WATCHLIST, it), it.toHubItem(KEY_WATCHLIST)) },
                    onSeeAll =
                        { onOpenGrid(DiscoverGridRoute(TitleKind.Movie, GridPreset.OwnWatchlist, watchlistTitle)) }
                            .takeIf { (detail?.watchlistCount ?: watchlist.size) > watchlist.size },
                    loops = false,
                ),
            recentlyWatched =
                TvHubRow(
                    key = KEY_RECENTLY_WATCHED,
                    title = recentTitle,
                    items = recent.map { accountExtras.filled(titleCardKey(KEY_RECENTLY_WATCHED, it), it.toHubItem(KEY_RECENTLY_WATCHED)) },
                    loops = false,
                ),
        )
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val pageFocus = remember { FocusRequester() }
    val profile = view.toProfileState(rows, TvAccountActions(onOpenSettings = { settingsOpen = true }, onRetry = viewModel::reload))
    TvProfilePage(
        state = profile,
        closer = closer,
        onItemClick = { rowKey, index, _ ->
            when (rowKey) {
                KEY_MY_REQUESTS -> shown.getOrNull(index)?.let { onOpenTitle(it.titleRef()) }
                KEY_WATCHLIST -> watchlist.getOrNull(index)?.let { onOpenTitle(it.titleRef()) }
                KEY_RECENTLY_WATCHED -> recent.getOrNull(index)?.let { onOpenTitle(it.titleRef()) }
            }
        },
        extras = accountExtras::extrasFor,
        onNeedExtras = accountExtras::need,
        modifier = Modifier.focusRequester(pageFocus).focusGroup(),
        loadingDescription = stringResource(R.string.tv_account_loading),
    )
    if (settingsOpen) {
        TvAccountSettingsSheet(userId = ref.userId, restoreTo = pageFocus, onClosed = { settingsOpen = false })
    }
}

private fun TitleCardItem.titleRef() = TvTitleRef(if (mediaType == RequestMediaType.Tv) TitleKind.Series else TitleKind.Movie, tmdbId)

/** A row's heading with the size of what it opens where that is known. */
@Composable
private fun withCount(
    title: String,
    count: Int?,
): String = if (count != null) stringResource(R.string.tv_filter_with_count, title, count) else title
