package com.cooper.binge.companion.seerr.ui.users.settings

import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.di.IoDispatcher
import com.cooper.binge.companion.seerr.notifications.ApplicationScope
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrNotificationTypesDto
import com.cooper.binge.companion.seerr.seerr.SeerrUserNotificationSettingsDto
import com.cooper.binge.companion.seerr.seerr.toPermissions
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
import java.io.IOException

/**
 * The notifications page: each agent the user may be reached through, its own fields, and the
 * events it is sent as a bitmask. The moderation events are offered only to a user the server
 * would send them to, which is one who manages requests. The Pushover sounds are the saved
 * application's, as the web client lists them, for a viewer the server would list them to;
 * otherwise the device's own sound and the current one are the choices.
 */
@HiltViewModel(assistedFactory = NotificationsViewModel.Factory::class)
class NotificationsViewModel
    @AssistedInject
    constructor(
        private val connection: SeerrConnection,
        @IoDispatcher dispatcher: CoroutineDispatcher,
        @ApplicationScope appScope: CoroutineScope,
        @Assisted private val userId: Int,
        private val analytics: Analytics = NoOpAnalytics,
    ) : SettingsEditorViewModel<NotificationSettings, NotificationExtras>(
            NotificationExtras(),
            dispatcher,
            appScope,
            WriteReporting(analytics, connection, "user_notifications_save"),
        ) {
        init {
            reload()
        }

        override suspend fun load(): NotificationSettings = read().settings

        /** The record as the server holds it, and whether it reported the events at all, which an old server may not. */
        private suspend fun read(): ReadBack =
            coroutineScope {
                val api = connection.api()
                val target = async { api.user(userId) }
                val settings = api.userNotificationSettings(userId)
                val sounds =
                    settings.pushoverApplicationToken
                        ?.takeIf { it.isNotBlank() }
                        ?.let { pushoverSounds(it) }
                        .orEmpty()
                ReadBack(
                    settings
                        .toNotificationSettings(isModerator = target.await().toPermissions().canManageRequests)
                        .copy(telegramTopics = connection.profile().hasTelegramTopics, pushoverSounds = sounds),
                    reportsEvents = settings.notificationTypes != null,
                )
            }

        /**
         * The sounds [token]'s application offers. The server registers this route ahead of its admin-only settings, so
         * any signed-in user may read it; it is asked for only where the server has it, and a failure leaves the
         * device's own sound.
         */
        private suspend fun pushoverSounds(token: String): List<PushoverSoundChoice> {
            if (!connection.profile().hasPushoverSounds) return emptyList()
            return attempt { connection.api().pushoverSounds(token) }
                .getOrDefault(emptyList())
                .map { PushoverSoundChoice(name = it.name, description = it.description ?: it.name) }
        }

        /**
         * The endpoint assigns every field it is sent, so each write carries the whole record (#930). "Saved" is the server's
         * word: a record read back without the events that were sent is a save that was not kept, and is reported as one.
         */
        override suspend fun write(draft: NotificationSettings): NotificationSettings {
            connection.api().updateUserNotificationSettings(userId, draft.toDto())
            analytics.userSettingChanged("notifications")
            // The server has the change by now: a failed re-read keeps the draft shown rather than reporting the save as failed.
            val back = attempt { read() }.getOrElse { return draft }
            if (back.reportsEvents && !back.settings.keepsEventsOf(draft)) throw NotKeptException()
            return back.settings
        }

        override fun canSave(draft: NotificationSettings): Boolean = draft.valid

        override fun refusal(error: SeerrError?) = editExtras { it.copy(refusal = error) }

        /** Drops the refusal a sheet was showing, as it is closed. */
        fun clearRefusal() = editExtras { it.copy(refusal = null) }

        @AssistedFactory
        interface Factory {
            fun create(userId: Int): NotificationsViewModel
        }
    }

private class ReadBack(
    val settings: NotificationSettings,
    val reportsEvents: Boolean,
)

/** The server answered a save and still holds other events than the ones sent. */
class NotKeptException : IOException("The server did not keep the notification events that were sent")

private fun NotificationSettings.keepsEventsOf(sent: NotificationSettings): Boolean =
    NotificationAgent.entries.all { agent(it).types == sent.agent(it).types }

fun SeerrUserNotificationSettingsDto.toNotificationSettings(isModerator: Boolean): NotificationSettings {
    val types = notificationTypes ?: SeerrNotificationTypesDto()
    return NotificationSettings(
        agents =
            mapOf(
                NotificationAgent.Email to
                    AgentSettings(
                        serverEnabled = emailEnabled == true,
                        fields = fields(AgentField.PgpKey to pgpKey),
                        types = types.email ?: 0,
                    ),
                NotificationAgent.Discord to AgentSettings(serverEnabled = discordEnabled == true, types = types.discord ?: 0),
                NotificationAgent.Pushbullet to
                    AgentSettings(
                        serverEnabled = true,
                        fields = fields(AgentField.PushbulletToken to pushbulletAccessToken),
                        types = types.pushbullet ?: 0,
                    ),
                NotificationAgent.Pushover to
                    AgentSettings(
                        serverEnabled = true,
                        fields =
                            fields(
                                AgentField.PushoverAppToken to pushoverApplicationToken,
                                AgentField.PushoverUserKey to pushoverUserKey,
                                AgentField.PushoverSound to pushoverSound,
                            ),
                        types = types.pushover ?: 0,
                    ),
                NotificationAgent.Telegram to
                    AgentSettings(
                        serverEnabled = telegramEnabled == true,
                        fields =
                            fields(
                                AgentField.TelegramChatId to telegramChatId,
                                AgentField.TelegramThreadId to telegramMessageThreadId,
                            ),
                        sendSilently = telegramSendSilently == true,
                        types = types.telegram ?: 0,
                    ),
                NotificationAgent.WebPush to AgentSettings(serverEnabled = webPushEnabled == true, types = types.webpush ?: 0),
            ),
        telegramBotUsername = telegramBotUsername?.takeIf { it.isNotBlank() },
        discordIds = discordIds ?: listOfNotNull(discordId?.takeIf { it.isNotBlank() }),
        multipleDiscordIds = discordIds != null,
        isModerator = isModerator,
    )
}

/**
 * Every field the user chooses goes out, a cleared one as `""` as the web client sends it. The server assigns each key from the body, and a
 * missing one is `undefined`, which its database layer skips on save, so a cleared token would come back (#1020). The agents' own
 * switches (`emailEnabled` and the rest) are the server's, which ignores them in a save, so they are not sent (#3224).
 */
fun NotificationSettings.toDto(): SeerrUserNotificationSettingsDto {
    fun sent(of: AgentField): String = field(of).trim()
    val ids = discordIds.map { it.trim() }.filter { it.isNotEmpty() }
    return SeerrUserNotificationSettingsDto(
        pgpKey = sent(AgentField.PgpKey),
        discordId = ids.firstOrNull().orEmpty(),
        discordIds = ids,
        pushbulletAccessToken = sent(AgentField.PushbulletToken),
        pushoverApplicationToken = sent(AgentField.PushoverAppToken),
        pushoverUserKey = sent(AgentField.PushoverUserKey),
        pushoverSound = sent(AgentField.PushoverSound),
        telegramChatId = sent(AgentField.TelegramChatId),
        telegramMessageThreadId = sent(AgentField.TelegramThreadId),
        telegramSendSilently = agent(NotificationAgent.Telegram).sendSilently,
        notificationTypes =
            SeerrNotificationTypesDto(
                email = agent(NotificationAgent.Email).types,
                discord = agent(NotificationAgent.Discord).types,
                pushbullet = agent(NotificationAgent.Pushbullet).types,
                pushover = agent(NotificationAgent.Pushover).types,
                telegram = agent(NotificationAgent.Telegram).types,
                webpush = agent(NotificationAgent.WebPush).types,
            ),
    )
}

private fun fields(vararg entries: Pair<AgentField, String?>): Map<AgentField, String> =
    entries.associate { (field, value) -> field to value.orEmpty() }
