package com.cooper.binge.companion.seerr.ui.tv.account

import com.cooper.binge.companion.seerr.ui.settings.server.ALL_LANGUAGES
import com.cooper.binge.companion.seerr.ui.settings.server.SERVER_LANGUAGES
import com.cooper.binge.companion.seerr.ui.settings.server.languageCodes
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationAgent
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationType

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

/** Where an agent stands, which is the second line of its row. */
internal sealed interface AgentStanding {
    /** The agent needs a value that is typed, which is the phone's. */
    data object SetUpOnPhone : AgentStanding

    /** The server has the agent turned off; the user's choices are kept for when it turns it on. */
    data object OffOnServer : AgentStanding

    /** The agent is told about [on] of the [offered] events. */
    data class Events(
        val on: Int,
        val offered: Int,
    ) : AgentStanding
}

/** One agent's row on the notifications page: it opens the agent's own page of events. */
internal class AccountAgentRow(
    val agent: NotificationAgent,
    val standing: AgentStanding,
)

/** The events [settings] offers an agent: the moderation ones only to a user who is told about them. */
internal fun offeredEvents(settings: NotificationSettings): List<NotificationType> =
    NotificationType.entries.filter { settings.isModerator || !it.moderatorOnly }

/**
 * Where [agent] stands for this account. The server's own switch comes first for an agent that has one, since a phone cannot turn it on
 * either; then a value still to be typed, which is the phone's; then how many events the agent is told about.
 */
internal fun agentStanding(
    settings: NotificationSettings,
    agent: NotificationAgent,
): AgentStanding {
    val offered = offeredEvents(settings)
    return when {
        agent.hasToggle && !settings.isOn(agent) -> AgentStanding.OffOnServer
        settings.needsSetup(agent) -> AgentStanding.SetUpOnPhone
        else -> AgentStanding.Events(on = offered.count { settings.agent(agent).types and it.bit != 0 }, offered = offered.size)
    }
}

/** The agents the page lists in the web client's order. Web push is the browser's own, so it has no row. */
internal fun accountAgentRows(settings: NotificationSettings): List<AccountAgentRow> =
    NotificationAgent.entries
        .filter { it.onPage }
        .map { agent -> AccountAgentRow(agent, agentStanding(settings, agent)) }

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
