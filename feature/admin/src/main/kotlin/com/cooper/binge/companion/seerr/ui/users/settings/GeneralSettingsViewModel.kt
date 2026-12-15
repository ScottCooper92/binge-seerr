package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.lifecycle.viewModelScope
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.ContentLanguageKey
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrPublicSettings
import com.cooper.binge.companion.seerr.seerr.SeerrUserDto
import com.cooper.binge.companion.seerr.seerr.SeerrUserMainSettingsDto
import com.cooper.binge.companion.seerr.seerr.isAdminBitmask
import com.cooper.binge.companion.seerr.seerr.toPermissions
import com.cooper.binge.companion.seerr.ui.settings.server.ListChoicesLoader
import com.cooper.binge.companion.seerr.ui.settings.server.ServerList
import com.cooper.binge.companion.seerr.ui.settings.server.ServerListCatalog
import com.cooper.binge.companion.seerr.ui.users.OWNER_USER_ID
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.ui.users.UserSettingsChanges
import com.cooper.binge.companion.seerr.ui.users.toUserOrigin
import com.cooper.binge.companion.seerr.ui.users.userRole
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.NoOpAnalytics
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * The general page: how the account signs in and its role, the display name and email, the display language and
 * Discover filters, and, for a manager, the user's request quotas. The server's own read after a write is what is
 * adopted, since it answers with the quotas re-applied against its defaults. Beside the form it keeps the server's own
 * Discover settings, which a blank user setting falls back to, and the region and language lists, each read only when
 * its picker opens.
 */
@HiltViewModel(assistedFactory = GeneralSettingsViewModel.Factory::class)
class GeneralSettingsViewModel
    @AssistedInject
    constructor(
        private val connection: SeerrConnection,
        private val listCatalog: ServerListCatalog,
        @IoDispatcher private val dispatcher: CoroutineDispatcher,
        @ApplicationScope appScope: CoroutineScope,
        @Assisted private val userId: Int,
        private val settingsChanges: UserSettingsChanges = UserSettingsChanges(),
        private val contentLanguage: ContentLanguage = ContentLanguage(),
        private val analytics: Analytics = NoOpAnalytics,
    ) : SettingsEditorViewModel<GeneralSettings, UserGeneralExtras>(
            UserGeneralExtras(),
            dispatcher,
            appScope,
            WriteReporting(analytics, connection, "user_general_save"),
            userGeneralReadBack(),
        ) {
        init {
            // A page made now is open: a save is not the last word until it is left (see [leaveSettings]).
            contentLanguage.entered()
            reload()
        }

        override fun refusal(error: SeerrError?) = editExtras { it.copy(refusal = error) }

        /** Drops the refusal a sheet was showing, as it is closed. */
        fun clearRefusal() = editExtras { it.copy(refusal = null) }

        override suspend fun load(): GeneralSettings =
            coroutineScope {
                val api = connection.api()
                val viewer = async { connection.authenticatedUser() }
                val target = async { api.user(userId) }
                val profile = async { connection.profile() }
                // The defaults only label the blank choices, so a server that can't send them still loads the page.
                val public = async { attempt { api.publicSettings() }.getOrNull() }
                val settings = api.userMainSettings(userId)
                val viewerUser = viewer.await()
                val permissions = viewerUser.toPermissions()
                val user = target.await()
                val server = profile.await()
                val variant = server.variant
                val defaults = public.await().toDiscoverDefaults()
                // What the screens under the settings were loaded with, for the one reading that follows a change.
                if (viewerUser.id == userId) contentLanguage.read(settings.toContentLanguageKey(), defaults.toContentLanguageKey())
                editExtras { it.copy(variant = variant, serverDefaults = defaults) }
                settings
                    .toGeneralSettings(
                        // The server assigns the quota fields only when the target is neither the viewer nor a manager, and
                        // silently keeps the old values otherwise, so the editor is offered under the same rule.
                        canEditQuotas = permissions.canManageUsers && viewerUser.id != userId && !user.toPermissions().canManageUsers,
                        canEditEmail = permissions.canManageUsers || user.userType.toUserOrigin() == UserOrigin.Local,
                        fallbackName = user.fallbackName(),
                        // The profile's capability, not the lineage: Jellyseerr before 2.2 has one region too (#1012).
                        streamingRegions = server.hasStreamingRegion,
                    ).withAccount(user)
            }

        override suspend fun write(draft: GeneralSettings): GeneralSettings {
            connection.api().updateUserMainSettings(userId, draft.toDto())
            analytics.userSettingChanged("general")
            settingsChanges.changed(userId)
            if (attempt { connection.authenticatedUser().id }.getOrNull() == userId) {
                contentLanguage.saved(draft.toContentLanguageKey())
            }
            // The server has the change by now: a failed re-read keeps the draft shown rather than reporting the save as failed.
            return attempt { load() }.getOrElse { draft }
        }

        override fun canSave(draft: GeneralSettings): Boolean = draft.valid

        /**
         * The user has left the settings: what depends on the language, region or Discover language is read again, once, if they changed.
         * The phone's page does it as it is left for good ([onCleared], which a rotation does not reach); the TV's sheet calls it as it closes.
         */
        fun leaveSettings() = contentLanguage.settled()

        /** The settings are open again, on a view model that outlived the last time they were left (the TV's sheet): a save is not the last word. */
        fun enterSettings() = contentLanguage.entered()

        override fun onCleared() {
            leaveSettings()
            super.onCleared()
        }

        private val lists =
            ListChoicesLoader(
                scope = viewModelScope,
                dispatcher = dispatcher,
                catalog = listCatalog,
                held = { currentExtras().lists[it] },
                set = { kind, choices -> editExtras { it.copy(lists = it.lists + (kind to choices)) } },
            )

        /** Reads [kind]'s list for its picker, once; a failed read can be asked for again. */
        fun loadList(kind: ServerList) = lists.load(kind)

        @AssistedFactory
        interface Factory {
            fun create(userId: Int): GeneralSettingsViewModel
        }
    }

private fun SeerrUserMainSettingsDto.toContentLanguageKey(): ContentLanguageKey =
    ContentLanguageKey(
        locale = locale.orEmpty().trim(),
        region = (region ?: discoverRegion).orEmpty().trim(),
        streamingRegion = streamingRegion.orEmpty().trim(),
        originalLanguage = originalLanguage.orEmpty().trim(),
    )

private fun ServerDiscoverDefaults.toContentLanguageKey(): ContentLanguageKey =
    ContentLanguageKey(
        locale = locale.trim(),
        region = region.trim(),
        streamingRegion = streamingRegion.trim(),
        originalLanguage = originalLanguage.trim(),
    )

private fun GeneralSettings.toContentLanguageKey(): ContentLanguageKey =
    ContentLanguageKey(
        locale = locale.trim(),
        region = region.trim(),
        streamingRegion = streamingRegion.orEmpty().trim(),
        originalLanguage = originalLanguage.trim(),
    )

private fun SeerrPublicSettings?.toDiscoverDefaults(): ServerDiscoverDefaults =
    ServerDiscoverDefaults(
        locale = this?.locale.orEmpty(),
        region = (this?.discoverRegion ?: this?.region).orEmpty(),
        streamingRegion = this?.streamingRegion.orEmpty(),
        originalLanguage = this?.originalLanguage.orEmpty(),
    )

fun SeerrUserDto.role(): UserRole = userRole(id, isAdminBitmask(permissions ?: 0))

/**
 * What Seerr shows a user as once they have no display name: their media-server username, else their
 * email. Deliberately not [SeerrUserDto.displayName], which is the stored name where there is one —
 * the placeholder has to answer "or what?" for a field the user is in the middle of clearing.
 */
fun SeerrUserDto.fallbackName(): String = listOfNotNull(plexUsername, jellyfinUsername, email).firstOrNull { it.isNotBlank() }.orEmpty()

fun SeerrUserMainSettingsDto.toGeneralSettings(
    canEditQuotas: Boolean,
    canEditEmail: Boolean,
    fallbackName: String = "",
    streamingRegions: Boolean = true,
): GeneralSettings =
    GeneralSettings(
        displayName = username.orEmpty(),
        fallbackName = fallbackName,
        email = email.orEmpty(),
        loadedEmail = email.orEmpty(),
        discordId = discordId.orEmpty(),
        locale = locale.orEmpty(),
        region = (region ?: discoverRegion).orEmpty(),
        streamingRegion = streamingRegion.orEmpty().takeIf { streamingRegions },
        originalLanguage = originalLanguage.orEmpty(),
        movieQuotaOverride = movieQuotaLimit != null && movieQuotaDays != null,
        tvQuotaOverride = tvQuotaLimit != null && tvQuotaDays != null,
        movieQuotaLimit = movieQuotaLimit ?: globalMovieQuotaLimit ?: 0,
        movieQuotaDays = movieQuotaDays ?: globalMovieQuotaDays ?: DEFAULT_QUOTA_DAYS,
        tvQuotaLimit = tvQuotaLimit ?: globalTvQuotaLimit ?: 0,
        tvQuotaDays = tvQuotaDays ?: globalTvQuotaDays ?: DEFAULT_QUOTA_DAYS,
        watchlistSyncMovies = watchlistSyncMovies,
        watchlistSyncTv = watchlistSyncTv,
        defaultMovieQuota = quotaDefault(globalMovieQuotaLimit, globalMovieQuotaDays),
        defaultTvQuota = quotaDefault(globalTvQuotaLimit, globalTvQuotaDays),
        canEditQuotas = canEditQuotas,
        canEditEmail = canEditEmail,
    )

/** How [user] signs in, their role, and whether the web client would require their email. */
fun GeneralSettings.withAccount(user: SeerrUserDto): GeneralSettings {
    val origin = user.userType.toUserOrigin()
    return copy(
        accountType = origin,
        role = user.role(),
        emailRequired = user.id == OWNER_USER_ID || origin !in MEDIA_SERVER_ORIGINS,
    )
}

/** The accounts the web client lets go without an email, unless they are the owner's. */
private val MEDIA_SERVER_ORIGINS = setOf(UserOrigin.Jellyfin, UserOrigin.Emby)

/**
 * A quota whose override is off is sent as null, which the server reads as "use the default". The one region field
 * goes out under both lineages' names. The Discord ID this page does not show is sent back as it was read: the server
 * assigns every key from the body, so one it does not find is cleared.
 */
fun GeneralSettings.toDto(): SeerrUserMainSettingsDto =
    SeerrUserMainSettingsDto(
        username = displayName.trim(),
        email = email.trim().takeIf { it.isNotEmpty() },
        discordId = discordId.trim(),
        locale = locale.trim(),
        region = region.trim(),
        discoverRegion = region.trim(),
        streamingRegion = streamingRegion?.trim(),
        originalLanguage = originalLanguage.trim(),
        movieQuotaLimit = movieQuotaLimit.takeIf { movieQuotaOverride },
        movieQuotaDays = movieQuotaDays.takeIf { movieQuotaOverride },
        tvQuotaLimit = tvQuotaLimit.takeIf { tvQuotaOverride },
        tvQuotaDays = tvQuotaDays.takeIf { tvQuotaOverride },
        watchlistSyncMovies = watchlistSyncMovies,
        watchlistSyncTv = watchlistSyncTv,
    )

private fun quotaDefault(
    limit: Int?,
    days: Int?,
): QuotaDefault? = if (limit != null && days != null) QuotaDefault(limit, days) else null
