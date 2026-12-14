package com.cooper.binge.companion.seerr.ui.tv.hub

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.binge.designsystem.tv.nav.TvAccountMenuConfirm
import com.binge.designsystem.tv.nav.TvAccountMenuRow
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hub.HubAccount
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaType
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount
import com.cooper.binge.companion.seerr.ui.users.UserDetailUiState
import com.cooper.binge.companion.seerr.ui.users.UserItem
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.binge.companion.seerr.ui.state.labelRes as roleLabelRes
import com.cooper.binge.companion.seerr.ui.users.labelRes as originLabelRes

/**
 * The bar's account, assembled for the menu (#1916, #3194). The header is [account]'s name with its role, and the origin once the
 * account's own read has it. The rows are Retry when the account could not be read, Watchlist when [onOpenWatchlist] is given and the server
 * lets this account open one, Your settings when [onOpenSettings] is given and the account may edit its settings, and Sign out last when
 * [onSignOut] is given (a session sign-in has a session to end; a server's API key has nothing to sign out of), asking first.
 *
 * [whileOpen] is composed with the menu's lines, so only while the menu is open: a place to mark the account's ViewModel visible.
 */
@Composable
internal fun tvAccountMenu(
    account: HubAccount?,
    detail: UserDetailUiState?,
    accountFailed: Boolean,
    onRetry: () -> Unit,
    onSignOut: (() -> Unit)?,
    demo: Boolean,
    onOpenWatchlist: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    whileOpen: @Composable () -> Unit = {},
    initiallyOpen: Boolean = false,
    initiallyFocusedRowKey: Any? = null,
    initiallyConfirmingRowKey: Any? = null,
): TvTopBarAccount {
    val separator = stringResource(UiR.string.hub_meta_separator)
    val origin = accountItem(detail)?.origin
    val roleLine =
        account?.let {
            listOfNotNull(
                stringResource(it.role.roleLabelRes()),
                origin?.let { o ->
                    stringResource(o.originLabelRes())
                },
            ).joinToString(separator)
        }
    val failed = accountFailed || detail is UserDetailUiState.Error
    val retry = stringResource(UiR.string.action_try_again)
    val watchlistLabel = stringResource(AdminR.string.user_watchlist)
    val settingsLabel = stringResource(R.string.tv_account_settings)
    val ready = (detail as? UserDetailUiState.Ready)?.detail
    val mayOpenWatchlist = onOpenWatchlist != null && ready?.mayOpenWatchlist == true
    val mayOpenSettings = onOpenSettings != null && ready?.canEditSettings == true
    val signOut = stringResource(R.string.tv_account_sign_out)
    val signOutTitle = stringResource(R.string.tv_account_sign_out_title)
    val signOutMessage = stringResource(R.string.tv_account_sign_out_message)
    val rows =
        buildList {
            if (failed) add(TvAccountMenuRow(key = RETRY_KEY, label = retry, icon = Icons.Filled.Refresh, onClick = onRetry))
            if (mayOpenWatchlist && onOpenWatchlist != null) {
                add(TvAccountMenuRow(key = WATCHLIST_KEY, label = watchlistLabel, icon = Icons.Filled.Bookmark, onClick = onOpenWatchlist))
            }
            if (mayOpenSettings && onOpenSettings != null) {
                add(TvAccountMenuRow(key = SETTINGS_KEY, label = settingsLabel, icon = Icons.Filled.Settings, onClick = onOpenSettings))
            }
            if (onSignOut != null && account != null) {
                add(
                    TvAccountMenuRow(
                        key = SIGN_OUT_KEY,
                        label = signOut,
                        icon = Icons.AutoMirrored.Filled.Logout,
                        onClick = onSignOut,
                        confirm = TvAccountMenuConfirm(title = signOutTitle, message = signOutMessage, confirmLabel = signOut),
                    ),
                )
            }
        }
    return TvTopBarAccount(
        name = account?.name.orEmpty(),
        avatarUrl = account?.avatarUrl,
        demo = demo,
        detail = roleLine,
        rows = rows,
        extraContent = {
            whileOpen()
            AccountMenuLines(detail = detail, accountFailed = accountFailed)
        },
        initiallyOpen = initiallyOpen,
        initiallyFocusedRowKey = initiallyFocusedRowKey,
        initiallyConfirmingRowKey = initiallyConfirmingRowKey,
    )
}

internal const val WATCHLIST_KEY = "watchlist"
internal const val SETTINGS_KEY = "your-settings"
private const val RETRY_KEY = "retry"
internal const val SIGN_OUT_KEY = "sign-out"

/** The tag on the menu's lines, which a test measures to see that they hold their height while the quota loads. */
internal const val ACCOUNT_MENU_LINES_TAG = "account-menu-lines"

/** The size a sizing line reserves room for: a quota that wraps at a large font wraps the same while it loads, and a short one does not leave a gap. */
private const val SIZING_LIMIT = 5
private const val SIZING_DAYS = 30

/**
 * What the account menu says under its header (#2913, #3194): the request quota, a line for movies and a line for TV, each with what is
 * left and how often it resets; one line when neither is limited. Every line is sized for the longest wording it can take and there are
 * always two, so the menu does not change height when the numbers arrive. A failed read says so in the first line instead, and the menu
 * offers Retry.
 *
 * [detail] is null until the account is known; [accountFailed] says the hub answered without one.
 */
@Composable
internal fun ColumnScope.AccountMenuLines(
    detail: UserDetailUiState?,
    accountFailed: Boolean,
) {
    val failure = (detail as? UserDetailUiState.Error)?.error
    val modifier = Modifier.testTag(ACCOUNT_MENU_LINES_TAG).padding(bottom = dimensionResource(DesR.dimen.padding_s))
    val sizing = sizingBucket()
    val movies = quotaLine(HubQuotaType.Movie, sizing)
    val tv = quotaLine(HubQuotaType.Tv, sizing)
    val placeholder = stringResource(R.string.hub_stat_placeholder)
    val separator = stringResource(UiR.string.hub_meta_separator)
    val lines =
        when {
            failure == SeerrError.LocalNetworkDenied -> listOf(stringResource(failure.messageRes()))
            failure != null || accountFailed -> listOf(stringResource(R.string.tv_list_load_failed))
            detail is UserDetailUiState.Ready ->
                when (val quota = detail.detail.quota) {
                    null -> emptyList()
                    else ->
                        if (quota.movie == null && quota.tv == null) {
                            listOf(stringResource(UiR.string.hub_quota_title) + separator + stringResource(UiR.string.hub_quota_unlimited))
                        } else {
                            listOf(quotaLine(HubQuotaType.Movie, quota.movie), quotaLine(HubQuotaType.Tv, quota.tv))
                        }
                }
            else ->
                listOf(
                    stringResource(UiR.string.hub_quota_movies) + separator + placeholder,
                    stringResource(UiR.string.hub_quota_tv) + separator + placeholder,
                )
        }
    Column(modifier = modifier.fillMaxWidth()) {
        Line(lines.getOrNull(0).orEmpty(), sizer = movies)
        Line(lines.getOrNull(1).orEmpty(), sizer = tv)
    }
}

/** One line of the menu: [text] over [sizer], which takes the room of the longest line this one can be and draws nothing. */
@Composable
private fun Line(
    text: String,
    sizer: String,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = sizer,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Transparent,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun sizingBucket() = HubQuotaBucket(limit = SIZING_LIMIT, remaining = SIZING_LIMIT, days = SIZING_DAYS)

/** The signed-in user's row, once the account's own read has it. */
internal fun accountItem(detail: UserDetailUiState?): UserItem? =
    when (detail) {
        is UserDetailUiState.Ready -> detail.detail.item
        is UserDetailUiState.Seeded -> detail.item
        else -> null
    }

/**
 * One type's quota in a line, from the phone's own words: "Movies · 3 of 10 left · Every 7 days", "Movies · None left · Every 7 days", or
 * "TV · Unlimited" for a type the server does not meter ([bucket] null).
 */
@Composable
internal fun quotaLine(
    type: HubQuotaType,
    bucket: HubQuotaBucket?,
): String {
    val separator = stringResource(UiR.string.hub_meta_separator)
    val label = stringResource(if (type == HubQuotaType.Movie) UiR.string.hub_quota_movies else UiR.string.hub_quota_tv)
    if (bucket == null) return label + separator + stringResource(UiR.string.hub_quota_unlimited)
    val left =
        if (bucket.remaining <= 0) {
            stringResource(R.string.tv_hub_quota_none_left)
        } else {
            pluralStringResource(UiR.plurals.hub_quota_remaining, bucket.remaining, bucket.remaining, bucket.limit)
        }
    val period = bucket.days?.let { pluralStringResource(UiR.plurals.hub_quota_period, it, it) }
    return listOfNotNull(label, left, period).joinToString(separator)
}
