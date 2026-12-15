package com.cooper.binge.companion.seerr.ui.search

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.ui.graphics.vector.ImageVector
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrMediaServer
import com.cooper.binge.companion.seerr.ui.settings.server.ServerSettingsPage
import com.cooper.binge.companion.seerr.ui.users.settings.UserSettingsPage
import com.cooper.binge.companion.seerr.ui.users.settings.titleRes
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * The rest of the per-row entries of [settingsIndex]: the media server's rows, the account's streaming region, and the feeds this app
 * may poll for. A row whose presence the server's reply decides is not here, and the page's keywords carry its words instead.
 */
internal val moreSettingRowEntries: List<IndexEntry> =
    buildList {
        add(
            mediaServerRow(
                AdminR.string.server_settings_scan,
                Icons.Filled.Refresh,
                SettingRows.MEDIA_SERVER_SCAN,
                R.string.search_kw_scan,
            ),
        )
        add(
            mediaServerRow(
                AdminR.string.server_settings_plex_web_url,
                Icons.Filled.Link,
                SettingRows.MEDIA_SERVER_EXTERNAL_URL,
                R.string.search_kw_external_url,
                variant = "plex",
                shown = { it.profile.mediaServer == SeerrMediaServer.Plex },
            ),
        )
        add(
            mediaServerRow(
                AdminR.string.server_settings_external_host,
                Icons.Filled.Link,
                SettingRows.MEDIA_SERVER_EXTERNAL_URL,
                R.string.search_kw_external_url,
                variant = "jellyfin-emby",
                shown = { it.profile.mediaServer.isJellyfinOrEmby() },
            ),
        )
        add(
            mediaServerRow(
                AdminR.string.server_settings_forgot_password_url,
                Icons.Filled.LinkOff,
                SettingRows.MEDIA_SERVER_FORGOT_PASSWORD_URL,
                R.string.search_kw_forgot_password,
                shown = { it.profile.mediaServer.isJellyfinOrEmby() },
            ),
        )
        add(
            IndexEntry(
                target = SearchTarget.Account(UserSettingsPage.General),
                label = AdminR.string.server_settings_streaming_region,
                icon = Icons.Filled.LiveTv,
                section = R.string.search_section_account,
                pageLabel = UserSettingsPage.General.titleRes(),
                row = SettingRows.ACCOUNT_STREAMING_REGION,
                shown = { it.profile.hasStreamingRegion },
            ),
        )
        add(
            notify(
                R.string.settings_signal_pending,
                Icons.Filled.Inbox,
                SettingRows.NOTIFY_PENDING_REQUESTS,
            ) { it.permissions.canManageRequests },
        )
        add(
            notify(R.string.settings_signal_issues, Icons.Filled.Report, SettingRows.NOTIFY_OPEN_ISSUES) {
                it.permissions.canManageIssues && it.profile.hasIssues
            },
        )
        add(notify(R.string.settings_signal_available, Icons.Filled.CheckCircle, SettingRows.NOTIFY_REQUEST_AVAILABLE))
        add(notify(R.string.settings_signal_approved, Icons.Filled.ThumbUp, SettingRows.NOTIFY_REQUEST_APPROVED))
        add(notify(R.string.settings_signal_declined, Icons.Filled.ThumbDown, SettingRows.NOTIFY_REQUEST_DECLINED))
    }

internal fun SeerrMediaServer.isJellyfinOrEmby() = this == SeerrMediaServer.Jellyfin || this == SeerrMediaServer.Emby

private fun mediaServerRow(
    @StringRes label: Int,
    icon: ImageVector,
    row: String,
    @StringRes keywords: Int,
    variant: String = "",
    shown: (SearchAccess) -> Boolean = { true },
) = IndexEntry(
    target = SearchTarget.Server(ServerSettingsPage.MediaServer),
    label = label,
    icon = icon,
    section = R.string.hub_section_settings,
    keywords = keywords,
    pageLabel = AdminR.string.server_settings_media_server,
    row = row,
    shown = shown,
    variant = variant,
)

/** A feed the This app page offers to check in the background; the first two follow what the viewer may moderate. */
private fun notify(
    @StringRes label: Int,
    icon: ImageVector,
    row: String,
    shown: (SearchAccess) -> Boolean = { true },
) = IndexEntry(
    target = SearchTarget.ThisApp,
    label = label,
    icon = icon,
    section = R.string.settings_group_app,
    keywords = R.string.search_kw_notify,
    pageLabel = R.string.hub_section_this_app,
    row = row,
    shown = shown,
)
