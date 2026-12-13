package com.cooper.binge.companion.seerr.ui.tv.account

import android.content.res.Resources
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.binge.designsystem.tv.component.TvFailure
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvProfile
import com.binge.designsystem.tv.template.TvProfileAction
import com.binge.designsystem.tv.template.TvProfileMeter
import com.binge.designsystem.tv.template.TvProfilePageState
import com.binge.designsystem.tv.template.TvProfileStat
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaType
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.titleRes
import com.cooper.binge.companion.seerr.ui.state.toErrorKind
import java.text.DateFormat
import java.util.Date
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR
import com.cooper.binge.companion.seerr.ui.state.labelRes as roleLabelRes
import com.cooper.binge.companion.seerr.ui.users.labelRes as originLabelRes

/** What the page's rows hold besides the profile: the three lists the account can open, already as the design system's items. */
internal class TvAccountRows(
    val requests: TvHubRow<TvHubItem>,
    val watchlist: TvHubRow<TvHubItem>?,
    val recentlyWatched: TvHubRow<TvHubItem>?,
)

/** What a press on the page's Your settings button does, and what its Try again does after a failed read. */
internal class TvAccountActions(
    val onOpenSettings: () -> Unit,
    val onRetry: () -> Unit,
    /** Attached to the Your settings button, so the sheet it opens returns focus to it as it closes. */
    val settingsFocus: FocusRequester? = null,
)

/** The account page's state as the design system's profile page draws it, every word in the user's language. */
@Composable
internal fun TvAccountState.toProfileState(
    rows: TvAccountRows?,
    actions: TvAccountActions,
): TvProfilePageState {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    return when (this) {
        TvAccountState.Loading -> loadingState()
        is TvAccountState.Failed ->
            TvProfilePageState.Failed(
                failure = TvFailure(error.toErrorKind(), stringResource(error.titleRes()), stringResource(error.messageRes())),
                onRetry = actions.onRetry,
            )
        is TvAccountState.Ready ->
            if (!view.loaded || rows == null) {
                loadingState()
            } else {
                TvProfilePageState.Ready(
                    profile = view.toProfile(resources, locale, stringResource(R.string.tv_account_settings), actions),
                    rows = rows.inOrder(view),
                    noRowsMessage = stringResource(R.string.tv_account_no_rows),
                )
            }
    }
}

/** The rows that this account has, in the page's order: its requests, its watchlist and what it recently watched. */
internal fun TvAccountRows.inOrder(view: TvAccountView): List<TvHubRow<TvHubItem>> =
    listOfNotNull(
        requests.takeIf { view.myRequests },
        watchlist.takeIf { view.watchlist },
        recentlyWatched.takeIf { view.recentlyWatched.isNotEmpty() },
    )

private fun TvAccountView.toProfile(
    resources: Resources,
    locale: java.util.Locale,
    settingsLabel: String,
    actions: TvAccountActions,
): TvProfile {
    val separator = resources.getString(UiR.string.hub_meta_separator)
    return TvProfile(
        name = name,
        avatarUrl = avatarUrl,
        lines =
            listOfNotNull(
                listOf(resources.getString(role.roleLabelRes()), resources.getString(origin.originLabelRes())).joinToString(separator),
                email,
                joinedMillis?.let {
                    resources.getString(AdminR.string.user_joined, DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(it)))
                },
            ),
        meters = meters.map { it.toMeter(resources, separator) },
        stats =
            stats.map { value ->
                val label =
                    when (value.stat) {
                        AccountStat.Requests -> AdminR.string.hub_section_requests
                        AccountStat.Watchlist -> AdminR.string.user_watchlist
                        AccountStat.Plays -> AdminR.string.user_plays
                    }
                TvProfileStat(value = value.value.toString(), label = resources.getString(label))
            },
        actions =
            listOfNotNull(
                TvProfileAction(
                    settingsLabel,
                    Icons.Filled.Settings,
                    actions.settingsFocus,
                    onClick = actions.onOpenSettings,
                ).takeIf {
                    canEditSettings
                },
            ),
    )
}

private fun AccountMeter.toMeter(
    resources: Resources,
    separator: String,
): TvProfileMeter {
    val label = resources.getString(if (type == HubQuotaType.Movie) UiR.string.hub_quota_movies else UiR.string.hub_quota_tv)
    return TvProfileMeter(label, bucket.valueText(resources, separator), bucket?.usedFraction)
}

/** "3 of 10 left · Every 7 days", "None left" once spent, and "Unlimited" for a type the server does not meter. */
private fun HubQuotaBucket?.valueText(
    resources: Resources,
    separator: String,
): String {
    if (this == null) return resources.getString(UiR.string.hub_quota_unlimited)
    val left =
        if (remaining <= 0) {
            resources.getString(R.string.tv_hub_quota_none_left)
        } else {
            resources.getQuantityString(UiR.plurals.hub_quota_remaining, remaining, remaining, limit)
        }
    val period = days?.let { resources.getQuantityString(UiR.plurals.hub_quota_period, it, it) }
    return listOfNotNull(left, period).joinToString(separator)
}

/** The skeleton, held to the header most accounts have: role and sign-in, email and joined date; a meter for each type; three counts; one button. */
private fun loadingState() = TvProfilePageState.Loading(lines = 3, meters = 2, stats = 3, actions = 1, rows = 2)
