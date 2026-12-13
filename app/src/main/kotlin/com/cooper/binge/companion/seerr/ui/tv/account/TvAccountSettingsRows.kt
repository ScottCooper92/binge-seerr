package com.cooper.binge.companion.seerr.ui.tv.account

import com.cooper.binge.companion.seerr.ui.settings.server.ALL_LANGUAGES
import com.cooper.binge.companion.seerr.ui.settings.server.SERVER_LANGUAGES
import com.cooper.binge.companion.seerr.ui.settings.server.languageCodes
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

/**
 * The Discover language filter after [code] is pressed: added to the languages already chosen, or taken off if it is one of them, with the
 * others kept. The codes come out in [order], the server's list, so the saved filter reads the same however the presses were made. The
 * last one taken off leaves "all", a user's no-filter, rather than the server's default.
 */
internal fun toggledLanguages(
    current: String,
    code: String,
    order: List<String>,
): String {
    val chosen = current.languageCodes().toMutableSet()
    if (!chosen.add(code)) chosen.remove(code)
    val ordered = order.filter { it in chosen } + chosen.filter { it !in order }
    return ordered.joinToString("|").ifEmpty { ALL_LANGUAGES }
}

/** The values of the language page that are ticked: the server's default, "all", or each language chosen. */
internal fun selectedLanguages(current: String): Set<String> =
    current.trim().let { value ->
        when {
            value.isEmpty() || value == SERVER_LANGUAGES -> setOf("")
            value == ALL_LANGUAGES -> setOf(ALL_LANGUAGES)
            else -> value.languageCodes().toSet()
        }
    }
