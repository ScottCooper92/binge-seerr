package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.component.TvSaveStatus
import com.binge.designsystem.tv.component.TvSideSheetBody
import com.binge.designsystem.tv.component.TvSideSheetNav
import com.binge.designsystem.tv.component.TvSideSheetRow
import com.binge.designsystem.tv.component.TvSideSheetRows
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.binge.designsystem.tv.component.TvSideSheetTitle
import com.binge.designsystem.tv.component.TvSwitch
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.settings.onOffRes
import com.cooper.binge.companion.seerr.ui.tv.tvSaveStatus
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettings
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettingsViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationsViewModel
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

internal const val ACCOUNT_SETTINGS_ROOT = "account-settings"
internal const val PAGE_NOTIFICATIONS = "notifications"
internal const val ROW_RELOAD = "reload"

/**
 * The signed-in user's own settings as a side sheet, opened from the account page: the phone's General and Notifications pages on their
 * own view models, so what is saved and how is the same. Each row saves as it is pressed, and how the last change stands shows in place
 * under the rows, with a Retry that is a row. A choice opens a page of options and returns to its row. Focus goes back to [restoreTo] as
 * the sheet closes.
 */
@Composable
internal fun TvAccountSettingsSheet(
    userId: Int,
    restoreTo: FocusRequester?,
    onClosed: () -> Unit,
) {
    val general =
        hiltViewModel<GeneralSettingsViewModel, GeneralSettingsViewModel.Factory>(
            key = "tv-account-general-$userId",
            creationCallback = { it.create(userId) },
        )
    val notifications =
        hiltViewModel<NotificationsViewModel, NotificationsViewModel.Factory>(
            key = "tv-account-notifications-$userId",
            creationCallback = { it.create(userId) },
        )
    TvAccountSettingsSheet(general, notifications, restoreTo, onClosed)
}

/** The sheet on the two view models it reads, which is all it needs of them: the Hilt wiring above is the app's, and a test supplies its own. */
@Composable
internal fun TvAccountSettingsSheet(
    general: GeneralSettingsViewModel,
    notifications: NotificationsViewModel,
    restoreTo: FocusRequester?,
    onClosed: () -> Unit,
) {
    val generalState by general.state.collectAsStateWithLifecycle()
    val notificationState by notifications.state.collectAsStateWithLifecycle()
    // A refusal is shown until the next change or until the sheet closes, so it is not there when the sheet opens again.
    DisposableEffect(general, notifications) {
        onDispose {
            general.clearRefusal()
            notifications.clearRefusal()
        }
    }
    val activity = LocalActivity.current
    // The user has left the settings: what depends on the language or the regions is read again, once. A rotation is not leaving.
    DisposableEffect(general) {
        general.enterSettings()
        onDispose {
            if (activity?.isChangingConfigurations != true) general.leaveSettings()
        }
    }
    val closer = rememberTvOverlayCloser(restoreTo = restoreTo, onClose = onClosed)
    TvSideSheetStack(root = ACCOUNT_SETTINGS_ROOT, onDismissRequest = closer::close, closer = closer) { nav ->
        val picker = nav.page.pickerOrNull()
        val agent = nav.page.agentPageOrNull()
        when {
            nav.page == PAGE_NOTIFICATIONS -> TvAccountNotificationsPage(nav, notificationState, notifications::reload)
            agent != null ->
                TvAccountAgentPage(
                    nav = nav,
                    agent = agent,
                    state = notificationState,
                    onEdit = notifications::edit,
                    onRetry = notifications::save,
                    onReload = notifications::reload,
                )
            picker != null -> TvAccountPickerPage(nav, picker, generalState, general)
            else ->
                RootPage(nav, generalState, general) {
                    // Both reads can fail together, and the second is one the first's page does not show, so Try again asks for each that failed.
                    general.reload()
                    if (notificationState is EditorState.Failed) notifications.reload()
                }
        }
    }
}

@Composable
private fun ColumnScope.RootPage(
    nav: TvSideSheetNav,
    state: EditorState<GeneralSettings, com.cooper.binge.companion.seerr.ui.users.settings.UserGeneralExtras>,
    general: GeneralSettingsViewModel,
    onReload: () -> Unit,
) {
    TvSideSheetTitle(stringResource(R.string.tv_account_settings))
    when (state) {
        EditorState.Loading -> TvSideSheetBody(stringResource(AdminR.string.tv_loading))
        is EditorState.Failed -> {
            TvSideSheetBody(stringResource(R.string.tv_account_settings_unavailable))
            TvSideSheetRows {
                TvSideSheetRow(
                    label = stringResource(UiR.string.action_try_again),
                    icon = Icons.Filled.Refresh,
                    onClick = onReload,
                    modifier = nav.row(ROW_RELOAD),
                )
            }
        }
        is EditorState.Ready -> {
            val draft = state.draft
            val rows = accountSettingRows(draft)
            TvSideSheetRows {
                rows.forEach { row -> SettingRow(nav, row, state, general) }
            }
            TvSaveStatus(status = tvSaveStatus(state, state.extras.refusal), onRetry = general::save)
        }
    }
}

@Composable
private fun SettingRow(
    nav: TvSideSheetNav,
    row: AccountSettingRow,
    state: EditorState.Ready<GeneralSettings, com.cooper.binge.companion.seerr.ui.users.settings.UserGeneralExtras>,
    general: GeneralSettingsViewModel,
) {
    val draft = state.draft
    val key = row.name
    when (row) {
        AccountSettingRow.DisplayLanguage ->
            opening(
                nav,
                key,
                Picker.DisplayLanguage,
                Icons.Filled.Translate,
                R.string.tv_account_display_language,
                state,
            )
        AccountSettingRow.DiscoverRegion ->
            opening(
                nav,
                key,
                Picker.DiscoverRegion,
                Icons.Filled.Public,
                AdminR.string.server_settings_discover_region,
                state,
            )
        AccountSettingRow.StreamingRegion ->
            opening(
                nav,
                key,
                Picker.StreamingRegion,
                Icons.Filled.LiveTv,
                AdminR.string.server_settings_streaming_region,
                state,
            )
        AccountSettingRow.OriginalLanguage ->
            opening(
                nav,
                key,
                Picker.OriginalLanguage,
                Icons.Filled.Language,
                AdminR.string.server_settings_discover_language,
                state,
            )
        AccountSettingRow.WatchlistSyncMovies ->
            SwitchRow(nav, key, Icons.Filled.Movie, AdminR.string.user_settings_watchlist_movies, draft.watchlistSyncMovies == true) {
                general.edit { it.copy(watchlistSyncMovies = !(it.watchlistSyncMovies ?: false)) }
            }
        AccountSettingRow.WatchlistSyncTv ->
            SwitchRow(nav, key, Icons.Filled.Tv, AdminR.string.user_settings_watchlist_tv, draft.watchlistSyncTv == true) {
                general.edit { it.copy(watchlistSyncTv = !(it.watchlistSyncTv ?: false)) }
            }
        AccountSettingRow.Notifications ->
            TvSideSheetRow(
                label = stringResource(R.string.tv_account_notifications),
                icon = Icons.Filled.Notifications,
                onClick = { nav.push(PAGE_NOTIFICATIONS, key) },
                opensPage = true,
                modifier = nav.row(key),
            )
    }
}

@Composable
private fun opening(
    nav: TvSideSheetNav,
    key: String,
    picker: Picker,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: Int,
    state: EditorState.Ready<GeneralSettings, com.cooper.binge.companion.seerr.ui.users.settings.UserGeneralExtras>,
) {
    TvSideSheetRow(
        label = stringResource(label),
        icon = icon,
        supportingText = pickerValueLabel(picker, state.draft, state.extras),
        onClick = { nav.push(picker.page, key) },
        opensPage = true,
        modifier = nav.row(key),
    )
}

@Composable
internal fun SwitchRow(
    nav: TvSideSheetNav,
    key: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: Int,
    on: Boolean,
    enabled: Boolean = true,
    labelMaxLines: Int = 1,
    onFlip: () -> Unit,
) {
    TvSideSheetRow(
        label = stringResource(label),
        icon = icon,
        supportingText = stringResource(onOffRes(on)),
        onClick = onFlip,
        enabled = enabled,
        labelMaxLines = labelMaxLines,
        role = Role.Switch,
        modifier = nav.row(key),
        trailing = { isFocused -> TvSwitch(checked = on, isFocused = isFocused) },
    )
}
