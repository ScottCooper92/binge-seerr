package com.cooper.binge.companion.seerr.ui.settings

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.notifications.NotificationSignal
import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrDefaultAccess
import com.cooper.binge.companion.seerr.seerr.SeerrDefaultQuotaDto
import com.cooper.binge.companion.seerr.seerr.SeerrJobDto
import com.cooper.binge.companion.seerr.seerr.SeerrMainSettingsDto
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.seerr.SeerrServiceSettingsDto
import com.cooper.binge.companion.seerr.seerr.browsableUrl
import com.cooper.binge.companion.seerr.seerr.isServerUnreachable
import com.cooper.binge.companion.seerr.seerr.toEpochMillisOrNull
import com.cooper.binge.companion.seerr.seerr.toPermissions
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

/** A default quota with no window is a daily one, which is the server's own fallback. */
private const val DEFAULT_QUOTA_DAYS = 1

/**
 * The Settings screen's reads. The connection and server summaries come from what the connection
 * already holds; the admin config is fetched only when the user may read it, each endpoint
 * best-effort, so a restricted user never fires a call the server would refuse and one refused
 * endpoint drops only its rows.
 */
class SettingsLoader
    @Inject
    constructor(
        private val connection: SeerrConnection,
    ) {
        /**
         * Re-reads the signed-in user, once, ahead of the loaders below: they all read it, and a
         * permission changed on the server is otherwise invisible until the app reconnects. Best-effort,
         * so an unreachable server leaves the last answer rather than emptying the screen.
         */
        suspend fun refreshViewer() {
            // A server found unreachable, by this load's first read or by the hub before it, is not asked again: the rest of the load
            // reads what is held, so the page is ready after one failed read at most, and none when the hub has already failed.
            failedUnreachable = false
            if (connection.isUnreachable()) return
            failedUnreachable = attempt { connection.refreshAuthenticatedUser() }.exceptionOrNull()?.isServerUnreachable() == true
        }

        /** Whether this load's first read failed as unreachable, which the connection's health only reports after a few of them. */
        @Volatile
        private var failedUnreachable = false

        private suspend fun unreachable() = failedUnreachable || connection.isUnreachable()

        suspend fun connection(): ConnectionSummary {
            val saved = connection.current()
            val user =
                if (connection.isUnreachable()) {
                    connection.cachedUserOrNull()
                } else {
                    attempt { connection.authenticatedUser() }
                        .getOrNull()
                }
            return ConnectionSummary(
                baseUrl = saved.baseUrl,
                signInKind = if (saved.auth is SeerrAuth.ApiKey) SignInKind.ApiKey else SignInKind.Session,
                // Not `displayString()`: this row is where the user checks which account they signed in with,
                // and a local account signs in with its email, so the email is shown whole. Everywhere else,
                // the hub's header included, an email is cut to its local part.
                userName = user?.let { listOfNotNull(it.displayName, it.username, it.email).firstOrNull { name -> name.isNotBlank() } },
                demoViewer = connection.demoViewer,
            )
        }

        suspend fun server(): ServerSummary {
            // Unreachable already: what is held stands in, built without asking again, and the page says the server did not answer.
            val read =
                if (unreachable()) Result.failure(IllegalStateException("unreachable")) else connection.refreshProfileOrFail()
            val profile =
                read.getOrElse { connection.cachedProfileOrNull() ?: SeerrServerProfile.unknown(connection.current().variant) }
            return ServerSummary(
                title = profile.displayTitle,
                variant = profile.variant,
                versionLabel = profile.versionLabel,
                updateAvailable = profile.updateAvailable || profile.commitsBehind > 0,
                commitsBehind = profile.commitsBehind,
                mediaServer = profile.mediaServer,
                answered = read.isSuccess,
            )
        }

        /** The signals this viewer may turn on: the feeds follow the moderator permissions, the user's own are everyone's. */
        suspend fun notificationSignals(): List<NotificationSignal> {
            val permissions = attempt { connection.authenticatedUser() }.getOrNull().toPermissions()
            val hasIssues = attempt { connection.profile().hasIssues }.getOrDefault(false)
            return NotificationSignal.entries.filter { signal ->
                when (signal) {
                    NotificationSignal.PendingRequests -> permissions.canManageRequests
                    NotificationSignal.OpenIssues -> permissions.canManageIssues && hasIssues
                    else -> true
                }
            }
        }

        /** Null for a user who is not an admin, which the admin settings router needs (#1004); otherwise every section that answered. */
        suspend fun config(): ServerConfig? {
            if (unreachable()) return null
            val permissions = attempt { connection.authenticatedUser() }.getOrNull().toPermissions()
            if (!permissions.isAdmin) return null
            val api = attempt { connection.api() }.getOrNull() ?: return null
            return coroutineScope {
                val main = async { attempt { api.mainSettings() }.getOrNull() }
                val jobs = async { attempt { api.jobs() }.getOrNull() }
                val email = async { attempt { api.notificationAgent("email").enabled }.getOrNull() }
                val discord = async { attempt { api.notificationAgent("discord").enabled }.getOrNull() }
                val radarr = async { attempt { api.radarrServices() }.getOrNull() }
                val sonarr = async { attempt { api.sonarrServices() }.getOrNull() }
                val mainDto = main.await()
                ServerConfig(
                    general =
                        mainDto?.toGeneral()?.let { general ->
                            // Best-effort like the reads around it: a connection dropped mid-load has no profile to ask.
                            val profile = attempt { connection.profile() }.getOrNull()
                            profile?.let {
                                general.copy(
                                    discoverSliders = it.hasDiscoverSliders,
                                    network = it.hasNetworkSettings,
                                    metadata = it.hasMetadataSettings,
                                )
                            } ?: general
                        },
                    requestPolicy = mainDto?.toRequestPolicy(),
                    agents = agents(email.await(), discord.await()),
                    system = system(jobs.await()),
                    services = services(radarr.await(), sonarr.await()),
                )
            }
        }

        private suspend fun SeerrApi.radarrServices(): List<ServerService> = radarrSettings().map { it.toService(ServiceType.Radarr) }

        private suspend fun SeerrApi.sonarrServices(): List<ServerService> = sonarrSettings().map { it.toService(ServiceType.Sonarr) }
    }

/** Null when both fetches failed; otherwise the services from whichever succeeded. */
private fun services(
    radarr: List<ServerService>?,
    sonarr: List<ServerService>?,
): List<ServerService>? = if (radarr == null && sonarr == null) null else radarr.orEmpty() + sonarr.orEmpty()

internal fun SeerrMainSettingsDto.toGeneral(): GeneralSettings =
    GeneralSettings(
        applicationTitle = applicationTitle?.takeIf { it.isNotBlank() },
        applicationUrl = applicationUrl?.takeIf { it.isNotBlank() }?.trimEnd('/'),
        displayLanguage = appLanguage?.takeIf { it.isNotBlank() },
        hideAvailable = hideAvailable,
    )

internal fun SeerrMainSettingsDto.toRequestPolicy(): RequestPolicy =
    RequestPolicy(
        defaultAccess = SeerrDefaultAccess.fromBits(defaultPermissions),
        movieLimit = defaultQuotas?.movie.toLimit(),
        tvLimit = defaultQuotas?.tv.toLimit(),
    )

/** A missing or zero limit is unlimited: no row. */
private fun SeerrDefaultQuotaDto?.toLimit(): RequestLimit? {
    val count = this?.quotaLimit?.takeIf { it > 0 } ?: return null
    return RequestLimit(count = count, days = quotaDays?.takeIf { it > 0 } ?: DEFAULT_QUOTA_DAYS)
}

private fun agents(
    email: Boolean?,
    discord: Boolean?,
): NotificationAgents? = if (email == null && discord == null) null else NotificationAgents(email, discord)

private fun system(jobs: List<SeerrJobDto>?): SystemInfo? {
    if (jobs == null) return null
    return SystemInfo(jobs = jobs.map { it.toJob() })
}

private fun SeerrJobDto.toJob(): ScheduledJob =
    ScheduledJob(
        id = id,
        name = name?.takeIf { it.isNotBlank() } ?: id,
        running = running,
        nextRunMillis = nextExecutionTime?.toEpochMillisOrNull(),
    )

internal fun SeerrServiceSettingsDto.toService(type: ServiceType): ServerService =
    ServerService(
        id = id,
        name = name?.takeIf { it.isNotBlank() } ?: type.name,
        type = type,
        url = browsableUrl(),
        qualityProfile = activeProfileName?.takeIf { it.isNotBlank() },
        rootFolder = activeDirectory?.takeIf { it.isNotBlank() },
        is4k = is4k,
        isDefault = isDefault,
    )
