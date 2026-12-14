package com.cooper.binge.companion.seerr.ui.tv.hub

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.component.TvConfirmDialogContent
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.preview.SeerrTvFontScaleScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.FIXED_NOW_MILLIS
import com.cooper.binge.companion.seerr.ui.hub.HubAccount
import com.cooper.binge.companion.seerr.ui.hub.HubQuota
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.tv.PreviewTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount
import com.cooper.binge.companion.seerr.ui.users.UserDetail
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserItem
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.binge.designsystem.R as DesR

/** When the account joined, a fixed span before [FIXED_NOW_MILLIS], so the "joined" line does not move with the day the suite runs. */
private const val JOINED_MILLIS = FIXED_NOW_MILLIS - 400L * 24 * 60 * 60 * 1000
private const val ADMIN_PERMISSIONS = 2

private fun detail(
    quota: HubQuota?,
    requestCount: Int = 4,
    id: Int = 7,
) = UserDetailUiState.Ready(
    UserDetail(
        item =
            UserItem(
                id = id,
                name = "Scott",
                email = "scott@example.com",
                handle = "scott",
                avatarUrl = null,
                origin = UserOrigin.Jellyfin,
                permissions = ADMIN_PERMISSIONS,
                requestCount = requestCount,
                createdAtMillis = JOINED_MILLIS,
            ),
        permissions = emptySet(),
        quota = quota,
        watch = null,
        watchlist = emptyList(),
        isSelf = true,
        canEditSettings = true,
        canDelete = false,
        serverUrl = "http://seerr.lan:5055",
        webUrl = "http://seerr.lan:5055/users/$id",
        mayOpenWatchlist = true,
    ),
)

private val PreviewBarAccount = TvTopBarAccount(name = "Scott Cooper", avatarUrl = null)

/**
 * The television account menu (#1916, #2913, #3194), drawn open from the avatar: the header, then a movies line and a TV line (or one
 * line when neither is limited) over the rows, Watchlist, Your settings and Sign out last, and none for a key connection; the confirm Sign out asks;
 * the menu before the account is known and after it failed; and the top bar over Home: the Home and Issues tabs, the avatar
 * and the Settings gear, or the avatar and the gear alone when only one tab is offered. The user's own requests are a row on
 * Home, framed on `TvRequestsScreenshotTest`.
 */

class TvAccountScreenshotTest {
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Menu() {
        Menu(
            detail(
                HubQuota(
                    movie = HubQuotaBucket(limit = 5, remaining = 0, days = 7),
                    tv = HubQuotaBucket(limit = 8, remaining = 5, days = 7),
                ),
            ),
        )
    }

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun MenuLargeText() {
        Menu(
            detail(
                HubQuota(
                    movie = HubQuotaBucket(limit = 5, remaining = 0, days = 7),
                    tv = HubQuotaBucket(limit = 8, remaining = 5, days = 7),
                ),
            ),
        )
    }

    /** Your settings, the row after Watchlist, focused. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SettingsFocused() {
        Menu(
            detail(HubQuota(movie = HubQuotaBucket(limit = 10, remaining = 3, days = 7), tv = null)),
            initiallyFocusedRowKey = SETTINGS_KEY,
        )
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun UnlimitedQuota() {
        Menu(detail(HubQuota(movie = null, tv = null)))
    }

    /** User 1 is the server's owner: the role line reads Owner, not Admin (#1236). */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Owner() {
        Menu(detail(HubQuota(movie = null, tv = null), id = 1))
    }

    /** A plain user, not an admin: the role line reads User, with a limit on movies only. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun PlainUser() {
        Menu(detail(HubQuota(movie = HubQuotaBucket(limit = 20, remaining = 8, days = 30), tv = null)), isAdmin = false)
    }

    /** The demo account: the Demo tag beside the name. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Demo() {
        Menu(detail(HubQuota(movie = null, tv = null)), demo = true)
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Loading() {
        Menu(detail = null)
    }

    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Failed() {
        Menu(detail = UserDetailUiState.Error(SeerrError.Unreachable))
    }

    /** The cached profile before the account loads (#1053): the quota lines hold their place without guessing the numbers. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Seeded() {
        Menu(UserDetailUiState.Seeded(detail(quota = null).detail.item))
    }

    /** The top row: the avatar at the start, the Requests and Issues tabs, and the Settings gear at the end. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HomeTopRow() {
        PreviewTabShell(
            account = PreviewBarAccount,
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }

    /** The top row with the discovery tabs on (the TV discovery flag): Search, Movies and TV ahead of Requests and Issues. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun TopRowDiscovery() {
        PreviewTabShell(
            tabs = TvTab.entries,
            account = PreviewBarAccount,
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }

    /** One tab offered (a server with issues turned off, or a viewer who may not see them): the bar shows no tabs, only the avatar and the gear. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun HomeTopRowOneTab() {
        PreviewTabShell(
            tabs = listOf(TvTab.Requests),
            account = PreviewBarAccount,
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }

    /** A connection on the server's API key: there is no session to end, so no Sign out. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun ApiKey() {
        Menu(detail(HubQuota(movie = null, tv = null)), canSignOut = false)
    }

    /** Sign out asks first, in a dialog over the menu: what it means, then Sign out in the error colour, and Cancel. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SignOutConfirm() {
        TvConfirmDialogContent(
            title = stringResource(R.string.tv_account_sign_out_title),
            message = stringResource(R.string.tv_account_sign_out_message),
            confirmLabel = stringResource(R.string.tv_account_sign_out),
            dismissLabel = stringResource(DesR.string.action_cancel),
            destructive = true,
            onConfirm = {},
            onDismissRequest = {},
            initiallyDismissFocused = true,
        )
    }

    /** The menu with Sign out, the destructive row, focused: its pill is the destructive fill. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SignOutFocused() {
        Menu(detail(HubQuota(movie = null, tv = null)), initiallyFocusedRowKey = SIGN_OUT_KEY)
    }

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SignOutFocusedLargeText() {
        Menu(detail(HubQuota(movie = null, tv = null)), initiallyFocusedRowKey = SIGN_OUT_KEY)
    }

    /** Sign out's confirm over the open menu, with Cancel focused: the question a destructive row asks first. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun SignOutConfirmOverMenu() {
        Menu(detail(HubQuota(movie = null, tv = null)), initiallyConfirmingRowKey = SIGN_OUT_KEY)
    }

    @PreviewTest
    @SeerrTvFontScaleScreenPreviews
    @Composable
    fun SignOutConfirmOverMenuLargeText() {
        Menu(detail(HubQuota(movie = null, tv = null)), initiallyConfirmingRowKey = SIGN_OUT_KEY)
    }

    /** The bar over an empty Home, with the account menu drawn open from the avatar: [detail] is what the account's read has said. */
    @Composable
    private fun Menu(
        detail: UserDetailUiState?,
        canSignOut: Boolean = true,
        isAdmin: Boolean = true,
        demo: Boolean = false,
        initiallyFocusedRowKey: Any? = null,
        initiallyConfirmingRowKey: Any? = null,
    ) {
        val item = (detail as? UserDetailUiState.Ready)?.detail?.item ?: (detail as? UserDetailUiState.Seeded)?.item
        PreviewTabShell(
            account =
                tvAccountMenu(
                    account = HubAccount(id = item?.id ?: 7, name = item?.name ?: "Scott", isAdmin = isAdmin, avatarUrl = null),
                    detail = detail,
                    accountFailed = detail is UserDetailUiState.Error,
                    onRetry = {},
                    onSignOut = if (canSignOut) ({}) else null,
                    demo = demo,
                    onOpenWatchlist = {},
                    onOpenSettings = {},
                    initiallyOpen = true,
                    initiallyFocusedRowKey = initiallyFocusedRowKey,
                    initiallyConfirmingRowKey = initiallyConfirmingRowKey,
                ),
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }
}
