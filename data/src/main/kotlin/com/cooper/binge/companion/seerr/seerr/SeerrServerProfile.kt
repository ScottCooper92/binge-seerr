package com.cooper.binge.companion.seerr.seerr

import com.binge.companion.sdk.attempt
import com.cooper.homelab.core.foundation.ServerVersion
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.security.MessageDigest

/**
 * Seerr's `MediaServerType`; Overseerr predates the field and is always Plex. [Unknown] is a server
 * whose type was never read, which is not the same as [NotConfigured] and must not be shown as Plex.
 */
enum class SeerrMediaServer {
    Plex,
    Jellyfin,
    Emby,
    NotConfigured,
    Unknown,
    ;

    companion object {
        private const val PLEX = 1
        private const val JELLYFIN = 2
        private const val EMBY = 3

        fun fromCode(code: Int?): SeerrMediaServer =
            when (code) {
                PLEX -> Plex
                null -> Unknown
                JELLYFIN -> Jellyfin
                EMBY -> Emby
                else -> NotConfigured
            }
    }
}

/** A way of signing in the connected server accepts. The API key is every server's. */
enum class SeerrSignInMode { ApiKey, Local, Plex, Jellyfin, Emby, QuickConnect }

/**
 * What the connected server is and what it can do, read once per connection from `/status` and
 * `/settings/public`. The one place a version is compared: every screen and the Service ask for a
 * named capability, and never for the number. `docs/server-compatibility.md` is the policy.
 */
data class SeerrServerProfile(
    val variant: SeerrVariant,
    /** [ServerVersion.Unknown] for a development build, which is taken to have everything its lineage has released. */
    val version: ServerVersion = ServerVersion.Unknown(""),
    val commitTag: String? = null,
    val updateAvailable: Boolean = false,
    val commitsBehind: Int = 0,
    val settings: SeerrPublicSettings = SeerrPublicSettings(),
    /** False when a call failed, so the lineage or the settings are guesses; an incomplete profile is not cached. */
    val complete: Boolean = true,
) {
    /**
     * A name for this server instance that holds across every address it is reached by; null where the server sends
     * nothing to name it by. Its own identifier where it sends one, else a short hash of its web-push key, so the same
     * server reads the same on the TV and the phone and the code stays short.
     */
    val instanceId: String?
        get() =
            settings.instanceId?.takeIf { it.isNotBlank() }
                ?: settings.vapidPublic?.takeIf { it.isNotBlank() }?.let { "v" + sha256Hex(it).take(VAPID_ID_LENGTH) }

    /**
     * The name the app shows for this server: the title its administrator set, else the edition's name. The one choice Home, Settings and
     * Setup share. [serverTitle] is the same name for a caller that wants null where the edition is not recognised.
     */
    val displayTitle: String
        get() = settings.applicationTitle?.takeIf { it.isNotBlank() } ?: variant.displayName

    /**
     * What the user calls this server: the title its administrator set, else the edition's name, else null for an
     * edition not recognised (#1913). A name for the user to read, so never a version or an address.
     */
    val serverTitle: String?
        get() =
            settings.applicationTitle?.trim()?.takeIf { it.isNotEmpty() }
                ?: variant.takeUnless { it == SeerrVariant.Unknown }?.displayName

    /**
     * False only when the server says it has not finished its first-run setup: it has no accounts and no media server, so
     * there is nothing to sign in to. A server that does not say, as older releases and forks do not, is set up. This is
     * the server's own answer and never a version comparison.
     */
    val isSetUp: Boolean get() = settings.initialized != false

    /** An unknown lineage hides nothing, as [unknown] promises: it is taken as the family's latest, never as Overseerr. */
    private val jellyseerrLineage: Boolean get() = variant.isJellyseerrLineage || variant == SeerrVariant.Unknown

    /** The blocklist arrived with Jellyseerr 2.0; Overseerr never had one. */
    val hasBlocklist: Boolean get() = jellyseerrLineage && atLeast(2, 0)

    /** Jellyseerr 2.x served it at `/blacklist`; Seerr 3.0 renamed it and keeps the old path as an alias. */
    val blocklistPath: String get() = if (atLeast(3, 0)) "blocklist" else "blacklist"

    /** Seerr 3.2 requires the media type on an unblock; an earlier server's validator rejects it as an unknown query parameter. */
    fun unblockMediaType(mediaType: String): String? = mediaType.takeIf { atLeast(major = 3, minor = 2) }

    val canBlockCollections: Boolean get() = jellyseerrLineage && atLeast(3, 2)

    /** Tag-driven blocking, and with it the list's `filter`, came with the rename at Seerr 3.0. */
    val hasBlocklistFilters: Boolean get() = jellyseerrLineage && atLeast(3, 0)

    /** Overseerr grew issues at 1.28 and their counts at 1.30; the Jellyseerr lineage always had both. */
    val hasIssues: Boolean get() = jellyseerrLineage || atLeast(1, 28)

    val hasCounts: Boolean get() = jellyseerrLineage || atLeast(1, 30)

    val hasOverrideRules: Boolean get() = jellyseerrLineage && atLeast(2, 2)

    /**
     * Jellyseerr split its one `region` into `discoverRegion` and `streamingRegion` at 2.2, not at its first release
     * (#1012). Before it, and on Overseerr, the server keeps one region and ignores a streaming one.
     */
    val hasStreamingRegion: Boolean get() = jellyseerrLineage && atLeast(2, 2)

    val hasNetworkSettings: Boolean get() = jellyseerrLineage && atLeast(2, 4)

    /** Choosing TMDB or TVDB for series and anime arrived with Seerr 3.0. */
    val hasMetadataSettings: Boolean get() = jellyseerrLineage && atLeast(3, 0)

    val hasLinkedAccounts: Boolean get() = jellyseerrLineage && atLeast(2, 4)

    val hasQuickConnect: Boolean get() = jellyseerrLineage && atLeast(3, 4)

    /** The slider routes arrived with Overseerr 1.32 and with Jellyseerr 1.4; Jellyseerr 1.0 to 1.3 answer 404. */
    val hasDiscoverSliders: Boolean get() = if (jellyseerrLineage) atLeast(1, 4) else atLeast(1, 32)

    /** `/search/company` arrived with the slider routes, in the same releases. */
    val hasCompanySearch: Boolean get() = hasDiscoverSliders

    /**
     * The discover variants that arrived after the base calls. Each version is the first release tag whose
     * `server/routes/discover.ts` registers the route, in Overseerr and in Jellyseerr; `docs/server-compatibility.md` has them.
     */
    val hasUpcomingTv: Boolean get() = jellyseerrLineage || atLeast(1, 20)

    /** `discover/{movies,tv}` by genre, language, studio and network. */
    val hasDiscoverByCategory: Boolean get() = jellyseerrLineage || atLeast(1, 21)

    val hasKeywordDiscover: Boolean get() = jellyseerrLineage || atLeast(1, 9)

    /** `movie/{id}/ratingscombined`: Rotten Tomatoes and IMDb in one call, from Jellyseerr 1.7 and Overseerr 1.34 (its `v1.33.2` tag has no such route). */
    val hasCombinedRatings: Boolean get() = if (jellyseerrLineage) atLeast(1, 7) else atLeast(1, 34)

    val hasGenreSliders: Boolean get() = jellyseerrLineage || atLeast(1, 22)

    /** `media` filtered to what is in the library, newest first: Overseerr 1.18 and the Jellyseerr lineage from the start. */
    val hasRecentlyAdded: Boolean get() = jellyseerrLineage || atLeast(1, 18)

    /** The streaming service filter on `discover/{movies,tv}` (`watchRegion` and `watchProviders`), which arrived with the sliders. */
    val hasWatchProviderDiscover: Boolean get() = hasDiscoverSliders

    /**
     * The filter and sort parameters on `discover/{movies,tv}`: genre, studio or network, keywords, language, dates, runtime, rating,
     * vote count and the streaming services. The first release tag whose `discover.ts` takes them is Overseerr 1.32 and Jellyseerr 1.4.
     */
    val hasDiscoverFilters: Boolean get() = hasDiscoverSliders

    /**
     * `discover/trending` takes `mediaType` and `timeWindow`. Seerr's own `discover.ts` first has them at 3.2.0 (3.1.1 does not). Jellyseerr
     * has them only on its development branch, never in a release, and Overseerr never does. A development build reads as the newest of its
     * lineage, which `jellyseerrLineage` already says.
     */
    val hasTrendingFilters: Boolean get() = jellyseerrLineage && atLeast(3, 2)

    /** The TV `status` filter: Jellyseerr 2.0, and not Overseerr. */
    val hasDiscoverStatusFilter: Boolean get() = jellyseerrLineage && atLeast(2, 0)

    /** The certification filter (`certification*`): Jellyseerr 2.6, and not Overseerr. */
    val hasDiscoverCertification: Boolean get() = jellyseerrLineage && atLeast(2, 6)

    /** Keywords to leave out (`excludeKeywords`): the 3.0 release of the Jellyseerr lineage. */
    val hasDiscoverExcludeKeywords: Boolean get() = jellyseerrLineage && atLeast(3, 0)

    /** The Plex watchlist, to read (`GET /discover/watchlist`); whether the signed-in user may use it is a permission, not this. */
    val hasDiscoverWatchlist: Boolean get() = if (jellyseerrLineage) atLeast(1, 2) else atLeast(1, 30)

    /** Adding to and removing from the watchlist (`POST /watchlist`, `DELETE /watchlist/{tmdbId}`): Jellyseerr 1.6, and never Overseerr. */
    val hasWatchlistEdit: Boolean get() = jellyseerrLineage && atLeast(1, 6)

    /** The ntfy agent arrived with Jellyseerr 2.6; Overseerr never had it. */
    val hasNtfy: Boolean get() = jellyseerrLineage && atLeast(2, 6)

    /** LunaSea is Overseerr's alone: the Jellyseerr lineage dropped the agent. */
    val hasLunaSea: Boolean get() = variant == SeerrVariant.Overseerr

    /** Gotify: Overseerr 1.29, and the Jellyseerr lineage from 1.1. */
    val hasGotify: Boolean get() = if (jellyseerrLineage) atLeast(1, 1) else atLeast(1, 29)

    /** A Telegram topic, per user and on the server's agent: Jellyseerr 2.2 added one, and Overseerr never had it. */
    val hasTelegramTopics: Boolean get() = jellyseerrLineage && atLeast(2, 2)

    /**
     * The webhook template goes up as typed from Seerr 3.3 (seerr-team/seerr#2641). Before that, and on Overseerr,
     * the server base64-encodes the string it is sent, so the template must arrive JSON-encoded as one string.
     */
    val sendsWebhookPayloadRaw: Boolean get() = jellyseerrLineage && atLeast(3, 3)

    /** Pushover's sound list: Overseerr 1.34, and the Jellyseerr lineage from 1.8. */
    val hasPushoverSounds: Boolean get() = if (jellyseerrLineage) atLeast(1, 8) else atLeast(1, 34)

    /** Deleting a title's files from Radarr or Sonarr arrived with Jellyseerr 1.5; Overseerr never had it. */
    val hasDeleteMediaFiles: Boolean get() = jellyseerrLineage && atLeast(1, 5)

    /** Tautulli watch data: Overseerr 1.29, and the Jellyseerr lineage from 1.1. */
    val hasWatchData: Boolean get() = if (jellyseerrLineage) atLeast(1, 1) else atLeast(1, 29)

    /** Auto-Request, View Recently Added and View Watchlists: Jellyseerr 1.2 and Overseerr 1.30 added the three together. */
    val hasWatchlistPermissions: Boolean get() = if (jellyseerrLineage) atLeast(1, 2) else atLeast(1, 30)

    /** Overseerr has no such field and is always Plex; on any other lineage a missing type is unknown. */
    val mediaServer: SeerrMediaServer
        get() =
            if (variant == SeerrVariant.Overseerr && settings.mediaServerType == null) {
                SeerrMediaServer.Plex
            } else {
                SeerrMediaServer.fromCode(settings.mediaServerType)
            }

    /** The sign-in modes the form offers: what the lineage can do, narrowed by what the admin turned on. */
    val signInModes: Set<SeerrSignInMode>
        get() =
            buildSet {
                add(SeerrSignInMode.ApiKey)
                if (settings.localLogin) add(SeerrSignInMode.Local)
                val mediaServerLogin = if (jellyseerrLineage) settings.mediaServerLogin else true
                if (mediaServerLogin) {
                    when (mediaServer) {
                        SeerrMediaServer.Plex -> add(SeerrSignInMode.Plex)
                        SeerrMediaServer.Jellyfin -> {
                            add(SeerrSignInMode.Jellyfin)
                            if (hasQuickConnect) add(SeerrSignInMode.QuickConnect)
                        }
                        SeerrMediaServer.Emby -> add(SeerrSignInMode.Emby)
                        SeerrMediaServer.NotConfigured, SeerrMediaServer.Unknown -> Unit
                    }
                }
            }

    /** The version as `major.minor.patch`, or null where the server's could not be read (a development build). */
    val versionLabel: String? get() = (version as? ServerVersion.Known)?.label(minParts = 3)

    private fun atLeast(
        major: Int,
        minor: Int,
    ): Boolean = version >= ServerVersion.of(major, minor)

    companion object {
        /**
         * The lineage from the version's major, as [SeerrVariant.fromVersion], except that a `1.x` is
         * both Overseerr and early Jellyseerr, so it and a development build (which has no version at
         * all) are decided by the public settings: `mediaServerType` exists only on the Jellyseerr
         * lineage. Without settings a `1.x` stays Overseerr, a development build takes [fallback],
         * and either way the profile is incomplete and read again.
         */
        fun from(
            status: SeerrStatusDto,
            settings: SeerrPublicSettings?,
            fallback: SeerrVariant = SeerrVariant.Unknown,
        ): SeerrServerProfile {
            val version = ServerVersion.parse(status.version)
            val byVersion = SeerrVariant.fromVersion(status.version)
            val hasMediaServerType = settings?.mediaServerType != null
            val variant =
                when {
                    version is ServerVersion.Unknown && settings == null -> fallback
                    version is ServerVersion.Unknown -> if (hasMediaServerType) SeerrVariant.Seerr else SeerrVariant.Overseerr
                    byVersion == SeerrVariant.Overseerr && hasMediaServerType -> SeerrVariant.Jellyseerr
                    else -> byVersion
                }
            return SeerrServerProfile(
                variant = variant,
                version = version,
                commitTag = status.commitTag,
                updateAvailable = status.updateAvailable,
                commitsBehind = status.commitsBehind,
                settings = settings ?: SeerrPublicSettings(),
                complete = settings != null,
            )
        }

        /** Neither call answered: the lineage the credentials recorded, taken at its latest. */
        fun unknown(variant: SeerrVariant): SeerrServerProfile = SeerrServerProfile(variant = variant, complete = false)
    }
}

/**
 * Reads the profile off the live server. `/status` and `/settings/public` are both unauthenticated
 * and each best-effort: a failed `/status` leaves the lineage to the settings or to [fallback], and
 * failed settings leave their defaults. The failure is the `/status` one, and only when neither
 * call answered: that is the setup form's "not a Seerr server, or not reachable".
 *
 * The two calls do not depend on each other, so they run concurrently: an unreachable server costs
 * one timeout rather than two. Cancellation still propagates, from either call.
 */
suspend fun SeerrApi.inspectProfile(fallback: SeerrVariant): Result<SeerrServerProfile> {
    val (status, settings) =
        coroutineScope {
            val settingsRead = async { attempt { publicSettings() }.getOrNull() }
            attempt { status() } to settingsRead.await()
        }
    val statusDto = status.getOrNull()
    return when {
        statusDto != null -> Result.success(SeerrServerProfile.from(statusDto, settings, fallback))
        settings?.mediaServerType != null -> Result.success(SeerrServerProfile.from(SeerrStatusDto(), settings))
        settings != null -> Result.success(SeerrServerProfile.unknown(fallback).copy(settings = settings))
        else -> Result.failure(status.exceptionOrNull() ?: IllegalStateException("No status"))
    }
}

/** [inspectProfile] for a server that already connected: a profile is always produced, at the lineage's latest. */
suspend fun SeerrApi.readProfile(fallback: SeerrVariant): SeerrServerProfile =
    inspectProfile(fallback).getOrElse { SeerrServerProfile.unknown(fallback) }

private const val VAPID_ID_LENGTH = 16
private const val BYTE_MASK = 0xff
private const val HEX_RADIX = 16

private fun sha256Hex(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") {
        (it.toInt() and BYTE_MASK).toString(HEX_RADIX).padStart(2, '0')
    }
