package com.cooper.binge.companion.seerr.ui.tv.account

import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationAgent
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationSettings

/** The rows on the first page of the account's own settings, in the order the sheet lists them. */
internal enum class AccountSettingRow {
    DisplayLanguage,
    DiscoverRegion,
    StreamingRegion,
    OriginalLanguage,
    WatchlistSyncMovies,
    WatchlistSyncTv,
    Notifications,
}

/**
 * The rows the account's settings sheet offers: those every account has, then the ones the server gives this account. A streaming region
 * is kept only by a server that has one, and the watchlist's sync switches only by one that syncs a watchlist. Notifications is a row
 * once its own read has answered, so a failed read leaves the rest usable.
 */
internal fun accountSettingRows(
    settings: GeneralSettings,
    notifications: NotificationSettings?,
): List<AccountSettingRow> =
    listOfNotNull(
        AccountSettingRow.DisplayLanguage,
        AccountSettingRow.DiscoverRegion,
        AccountSettingRow.StreamingRegion.takeIf { settings.streamingRegion != null },
        AccountSettingRow.OriginalLanguage,
        AccountSettingRow.WatchlistSyncMovies.takeIf { settings.watchlistSyncMovies != null },
        AccountSettingRow.WatchlistSyncTv.takeIf { settings.watchlistSyncTv != null },
        AccountSettingRow.Notifications.takeIf { notifications != null },
    )

/** How one agent reads on the notifications page: a switch where the agent has one, else only whether it is on, since its keys are typed on the phone. */
internal class AccountAgentRow(
    val agent: NotificationAgent,
    val on: Boolean,
    val switchable: Boolean,
)

/** The agents the page lists in the web client's order. Web push is the browser's own, so it has no row. */
internal fun accountAgentRows(settings: NotificationSettings): List<AccountAgentRow> =
    NotificationAgent.entries
        .filter { it.onPage }
        .map { agent -> AccountAgentRow(agent, on = settings.isOn(agent), switchable = agent.hasToggle) }
