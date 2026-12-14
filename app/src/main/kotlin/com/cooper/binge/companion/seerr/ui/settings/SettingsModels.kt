package com.cooper.binge.companion.seerr.ui.settings

import com.cooper.binge.companion.seerr.notifications.DEFAULT_POLL_INTERVAL_MINUTES
import com.cooper.binge.companion.seerr.notifications.NotificationSignal
import com.cooper.binge.companion.seerr.seerr.SeerrDefaultAccess
import com.cooper.binge.companion.seerr.seerr.SeerrMediaServer
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.ui.hub.BingeStatus

/** How the app is signed in, as the Connection group names it. */
enum class SignInKind { ApiKey, Session }

data class ConnectionSummary(
    val baseUrl: String,
    val signInKind: SignInKind,
    /** The signed-in user's name; null while `auth/me` has not answered. */
    val userName: String?,
    /** True while the demo is viewed as a user who may only request; always false against a real server. */
    val demoViewer: Boolean = false,
)

data class ServerSummary(
    val title: String,
    val variant: SeerrVariant,
    val versionLabel: String?,
    val updateAvailable: Boolean,
    val commitsBehind: Int,
    val mediaServer: SeerrMediaServer = SeerrMediaServer.Plex,
    /** False when the server did not answer, so the edition, version and title above are guesses and a page leaves them out. */
    val answered: Boolean = true,
)

/** One configured Radarr or Sonarr; [url] is the admin's external URL, else one built from host, port and base path. */
data class ServerService(
    val id: Int?,
    val name: String,
    val type: ServiceType,
    val url: String?,
    val qualityProfile: String?,
    val rootFolder: String?,
    val is4k: Boolean,
    val isDefault: Boolean,
)

data class GeneralSettings(
    val applicationTitle: String?,
    val applicationUrl: String?,
    val displayLanguage: String?,
    val hideAvailable: Boolean?,
    /** Whether the server has discover sliders to edit: Overseerr 1.32, and the Jellyseerr lineage from 1.4. */
    val discoverSliders: Boolean = false,
    /** Whether the server has a network settings page: the Jellyseerr lineage from 2.4. */
    val network: Boolean = false,
    /** Whether the server picks its metadata providers: Seerr 3.0+. */
    val metadata: Boolean = false,
)

/** [count] requests per [days]-day window; the server's global default for one media type. */
data class RequestLimit(
    val count: Int,
    val days: Int,
)

data class RequestPolicy(
    val defaultAccess: SeerrDefaultAccess,
    val movieLimit: RequestLimit?,
    val tvLimit: RequestLimit?,
)

/** Null for an agent whose settings could not be read. */
data class NotificationAgents(
    val emailEnabled: Boolean?,
    val discordEnabled: Boolean?,
)

data class ScheduledJob(
    val id: String,
    val name: String,
    val running: Boolean,
    val nextRunMillis: Long?,
)

data class SystemInfo(
    val jobs: List<ScheduledJob>,
)

/** The admin-only reads; each section is null on its own failure so one refused endpoint drops only its rows. */
data class ServerConfig(
    val general: GeneralSettings? = null,
    val requestPolicy: RequestPolicy? = null,
    val agents: NotificationAgents? = null,
    val system: SystemInfo? = null,
    val services: List<ServerService>? = null,
)

/**
 * The poll's settings: the signals this viewer may turn on, which are on, whether the system would
 * show anything, and when the poll ran and runs next.
 */
data class NotificationSettings(
    val offered: List<NotificationSignal>,
    val enabled: Set<NotificationSignal>,
    val blocked: Boolean,
    val lastRunMillis: Long?,
    val nextRunMillis: Long?,
    /** Binge shows these notices instead of this app (binge-companions#249). */
    val forwardedToBinge: Boolean = false,
    /** How often the poll is asked to run; Android may run it less often. */
    val intervalMinutes: Int = DEFAULT_POLL_INTERVAL_MINUTES,
    /** Android does not hold this app's background work back; false is what delays the poll. */
    val unrestricted: Boolean = true,
)

/**
 * This app's own settings, not the server's: where to report a bug in it, whether a shake offers to,
 * and what it may report on its own.
 */
data class AppSettings(
    val bugReportUrl: String,
    val shakeToReport: Boolean,
    val shareUsageData: Boolean = false,
    val sendCrashReports: Boolean = true,
    /** Whether the phone draws in the device's font in place of the app's. */
    val systemFont: Boolean = false,
    /** The Discovery preference; null while the remote flag is off, which hides the row. */
    val discovery: Boolean? = null,
    /** Where Binge stands on this device, for the group's first row. */
    val binge: BingeStatus = BingeStatus.NotInstalled,
)

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Ready(
        val connection: ConnectionSummary,
        val server: ServerSummary,
        /** Null for a user who may not read the server's settings, or until they load. */
        val config: ServerConfig?,
        val app: AppSettings? = null,
        /** The admin groups have not answered yet and the wait for them ran out: the screen holds their place. */
        val pending: Boolean = false,
        /** What the rows' relative times are worded against, moved on each minute while the screen is showing (#989). */
        val now: Long = System.currentTimeMillis(),
    ) : SettingsUiState
}
