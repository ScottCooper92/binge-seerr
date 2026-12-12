package com.cooper.binge.companion.seerr.seerr

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.serializer

/**
 * `user/{id}/settings/main`, read and written in the same shape. [username] is the display name.
 * The `global*` quota fields are the server's read-only defaults; the per-user ones override them.
 *
 * All three region keys are carried: Overseerr has [region], and Jellyseerr 2.2 split it into
 * [discoverRegion] and [streamingRegion] (#1012). A key left out of the body clears the setting, so
 * the one this app does not edit is sent back unchanged. The four per-user quota fields are always written, as a value or as
 * `null`, because the server clears a quota only on an explicit `null` (#3132).
 */
@Serializable(with = SeerrUserMainSettingsSerializer::class)
data class SeerrUserMainSettingsDto(
    @SerialName("username") val username: String? = null,
    @SerialName("email") val email: String? = null,
    @SerialName("discordId") val discordId: String? = null,
    @SerialName("locale") val locale: String? = null,
    @SerialName("region") val region: String? = null,
    @SerialName("discoverRegion") val discoverRegion: String? = null,
    @SerialName("streamingRegion") val streamingRegion: String? = null,
    @SerialName("originalLanguage") val originalLanguage: String? = null,
    @SerialName("movieQuotaLimit") val movieQuotaLimit: Int? = null,
    @SerialName("movieQuotaDays") val movieQuotaDays: Int? = null,
    @SerialName("tvQuotaLimit") val tvQuotaLimit: Int? = null,
    @SerialName("tvQuotaDays") val tvQuotaDays: Int? = null,
    @SerialName("globalMovieQuotaLimit") val globalMovieQuotaLimit: Int? = null,
    @SerialName("globalMovieQuotaDays") val globalMovieQuotaDays: Int? = null,
    @SerialName("globalTvQuotaLimit") val globalTvQuotaLimit: Int? = null,
    @SerialName("globalTvQuotaDays") val globalTvQuotaDays: Int? = null,
    @SerialName("watchlistSyncMovies") val watchlistSyncMovies: Boolean? = null,
    @SerialName("watchlistSyncTv") val watchlistSyncTv: Boolean? = null,
)

/** `GET user/{id}/settings/password`: whether the account has one to change. */
@Serializable
data class SeerrUserPasswordInfoDto(
    @SerialName("hasPassword") val hasPassword: Boolean = false,
)

/** `POST user/{id}/settings/password`; the current one is required only for the user's own. */
@Serializable
data class SeerrUserPasswordBody(
    @SerialName("currentPassword") val currentPassword: String? = null,
    @SerialName("newPassword") val newPassword: String,
    @SerialName("confirmPassword") val confirmPassword: String,
)

/**
 * `user/{id}/settings/notifications`, read and written in the same shape: each agent's fields and
 * its type bitmask. The server assigns the user's fields from the body wholesale, so a key left out
 * is that field cleared — which is why the ones this app does not show are carried through.
 *
 * The Discord mention id is [discordId] on Overseerr and up to Seerr 3.2, and the list [discordIds]
 * from Seerr 3.3. Both are sent; the lineage that does not know one ignores it.
 */
@Serializable
data class SeerrUserNotificationSettingsDto(
    @SerialName("emailEnabled") val emailEnabled: Boolean? = null,
    @SerialName("pgpKey") val pgpKey: String? = null,
    @SerialName("discordEnabled") val discordEnabled: Boolean? = null,
    @SerialName("discordId") val discordId: String? = null,
    @SerialName("discordIds") val discordIds: List<String>? = null,
    @SerialName("pushbulletAccessToken") val pushbulletAccessToken: String? = null,
    @SerialName("pushoverApplicationToken") val pushoverApplicationToken: String? = null,
    @SerialName("pushoverUserKey") val pushoverUserKey: String? = null,
    @SerialName("pushoverSound") val pushoverSound: String? = null,
    @SerialName("telegramEnabled") val telegramEnabled: Boolean? = null,
    @SerialName("telegramBotUsername") val telegramBotUsername: String? = null,
    @SerialName("telegramChatId") val telegramChatId: String? = null,
    /** A topic within a Telegram group, from Jellyseerr 2.2; Overseerr has none, so it is edited only where the profile says. */
    @SerialName("telegramMessageThreadId") val telegramMessageThreadId: String? = null,
    @SerialName("telegramSendSilently") val telegramSendSilently: Boolean? = null,
    @SerialName("webPushEnabled") val webPushEnabled: Boolean? = null,
    @SerialName("notificationTypes") val notificationTypes: SeerrNotificationTypesDto? = null,
)

/** The notification-type bitmask per agent; an absent agent means none. */
@Serializable
data class SeerrNotificationTypesDto(
    @SerialName("email") val email: Int? = null,
    @SerialName("discord") val discord: Int? = null,
    @SerialName("pushbullet") val pushbullet: Int? = null,
    @SerialName("pushover") val pushover: Int? = null,
    @SerialName("telegram") val telegram: Int? = null,
    @SerialName("webpush") val webpush: Int? = null,
)

@Serializable
data class SeerrUserPermissionsDto(
    @SerialName("permissions") val permissions: Int = 0,
)

@Serializable
data class SeerrUserPermissionsBody(
    @SerialName("permissions") val permissions: Int,
)

@Serializable
data class SeerrLinkPlexBody(
    @SerialName("authToken") val authToken: String,
)

@Serializable
data class SeerrLinkJellyfinBody(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String,
)

@Serializable
data class SeerrLinkQuickConnectBody(
    @SerialName("secret") val secret: String,
)

/** The wire shape of [SeerrUserMainSettingsDto]: its fields and nothing else, so the encoding can be finished by hand. */
@Serializable
private class UserMainSettingsWire(
    @SerialName("username") val username: String? = null,
    @SerialName("email") val email: String? = null,
    @SerialName("discordId") val discordId: String? = null,
    @SerialName("locale") val locale: String? = null,
    @SerialName("region") val region: String? = null,
    @SerialName("discoverRegion") val discoverRegion: String? = null,
    @SerialName("streamingRegion") val streamingRegion: String? = null,
    @SerialName("originalLanguage") val originalLanguage: String? = null,
    @SerialName("movieQuotaLimit") val movieQuotaLimit: Int? = null,
    @SerialName("movieQuotaDays") val movieQuotaDays: Int? = null,
    @SerialName("tvQuotaLimit") val tvQuotaLimit: Int? = null,
    @SerialName("tvQuotaDays") val tvQuotaDays: Int? = null,
    @SerialName("globalMovieQuotaLimit") val globalMovieQuotaLimit: Int? = null,
    @SerialName("globalMovieQuotaDays") val globalMovieQuotaDays: Int? = null,
    @SerialName("globalTvQuotaLimit") val globalTvQuotaLimit: Int? = null,
    @SerialName("globalTvQuotaDays") val globalTvQuotaDays: Int? = null,
    @SerialName("watchlistSyncMovies") val watchlistSyncMovies: Boolean? = null,
    @SerialName("watchlistSyncTv") val watchlistSyncTv: Boolean? = null,
)

/** The per-user quota keys `POST user/:id/settings/main` assigns from the body: a value, or `null` to clear. */
private val USER_QUOTA_KEYS = listOf("movieQuotaLimit", "movieQuotaDays", "tvQuotaLimit", "tvQuotaDays")

/** Encodes [SeerrUserMainSettingsDto] with the quota keys always present, which `explicitNulls = false` would drop when they are null. */
internal object SeerrUserMainSettingsSerializer : KSerializer<SeerrUserMainSettingsDto> {
    override val descriptor: SerialDescriptor = serializer<UserMainSettingsWire>().descriptor

    override fun deserialize(decoder: Decoder): SeerrUserMainSettingsDto =
        decoder.decodeSerializableValue(serializer<UserMainSettingsWire>()).let {
            SeerrUserMainSettingsDto(
                username = it.username,
                email = it.email,
                discordId = it.discordId,
                locale = it.locale,
                region = it.region,
                discoverRegion = it.discoverRegion,
                streamingRegion = it.streamingRegion,
                originalLanguage = it.originalLanguage,
                movieQuotaLimit = it.movieQuotaLimit,
                movieQuotaDays = it.movieQuotaDays,
                tvQuotaLimit = it.tvQuotaLimit,
                tvQuotaDays = it.tvQuotaDays,
                globalMovieQuotaLimit = it.globalMovieQuotaLimit,
                globalMovieQuotaDays = it.globalMovieQuotaDays,
                globalTvQuotaLimit = it.globalTvQuotaLimit,
                globalTvQuotaDays = it.globalTvQuotaDays,
                watchlistSyncMovies = it.watchlistSyncMovies,
                watchlistSyncTv = it.watchlistSyncTv,
            )
        }

    override fun serialize(
        encoder: Encoder,
        value: SeerrUserMainSettingsDto,
    ) {
        val wire =
            UserMainSettingsWire(
                username = value.username,
                email = value.email,
                discordId = value.discordId,
                locale = value.locale,
                region = value.region,
                discoverRegion = value.discoverRegion,
                streamingRegion = value.streamingRegion,
                originalLanguage = value.originalLanguage,
                movieQuotaLimit = value.movieQuotaLimit,
                movieQuotaDays = value.movieQuotaDays,
                tvQuotaLimit = value.tvQuotaLimit,
                tvQuotaDays = value.tvQuotaDays,
                globalMovieQuotaLimit = value.globalMovieQuotaLimit,
                globalMovieQuotaDays = value.globalMovieQuotaDays,
                globalTvQuotaLimit = value.globalTvQuotaLimit,
                globalTvQuotaDays = value.globalTvQuotaDays,
                watchlistSyncMovies = value.watchlistSyncMovies,
                watchlistSyncTv = value.watchlistSyncTv,
            )
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder == null) {
            encoder.encodeSerializableValue(serializer<UserMainSettingsWire>(), wire)
            return
        }
        val fields = jsonEncoder.json.encodeToJsonElement(serializer<UserMainSettingsWire>(), wire).jsonObject
        val cleared = USER_QUOTA_KEYS.filterNot { it in fields }.associateWith { JsonNull }
        jsonEncoder.encodeJsonElement(JsonObject(fields + cleared))
    }
}
