package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import com.binge.designsystem.tv.component.TvSideSheetStack
import com.cooper.binge.companion.seerr.preview.SeerrTvScreenPreviews
import com.cooper.binge.companion.seerr.preview.SeerrTvSpanishScreenPreviews
import com.cooper.binge.companion.seerr.ui.users.settings.AgentField
import com.cooper.binge.companion.seerr.ui.users.settings.AgentSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationAgent
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationExtras
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationSettings
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationType
import com.cooper.homelab.core.presentation.editor.EditorState

/**
 * The account's notifications on a TV: a row per agent that says where it stands, and an agent's page of the events it is told about.
 * Email has two events on, Discord is off on the server, Telegram has none, Pushbullet needs a token typed on the phone, and Pushover
 * is set up with every event on.
 */
class TvAccountNotificationsScreenshotTest {
    /** Each way an agent can stand, on its own row's second line. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun Agents() {
        AgentsFrame()
    }

    /** The same rows in Spanish, whose second lines run longer. */
    @PreviewTest
    @SeerrTvSpanishScreenPreviews
    @Composable
    fun AgentsSpanish() {
        AgentsFrame()
    }

    /** One agent's events: the request ones, then the issue ones, with the moderator's left out for a user who is not one. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AgentEvents() {
        AgentFrame(NotificationAgent.Email, moderator = false)
    }

    /** A moderator's page for the same agent, where the moderation events are offered too. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AgentEventsModerator() {
        AgentFrame(NotificationAgent.Email, moderator = true)
    }

    /** The events in Spanish. */
    @PreviewTest
    @SeerrTvSpanishScreenPreviews
    @Composable
    fun AgentEventsSpanish() {
        AgentFrame(NotificationAgent.Email, moderator = false)
    }

    /** An agent the server has off: the page says what the phone's does and offers no switch. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AgentOffOnServer() {
        AgentFrame(NotificationAgent.Discord, moderator = false)
    }

    /** An agent that needs a value typed: the page sends the user to the phone and offers no switch. */
    @PreviewTest
    @SeerrTvScreenPreviews
    @Composable
    fun AgentSetUpOnPhone() {
        AgentFrame(NotificationAgent.Pushbullet, moderator = false)
    }

    @Composable
    private fun AgentsFrame() {
        TvSideSheetStack(root = PAGE_NOTIFICATIONS, onDismissRequest = {}) { nav ->
            TvAccountNotificationsPage(nav, ready(moderator = false), onReload = {})
        }
    }

    @Composable
    private fun AgentFrame(
        agent: NotificationAgent,
        moderator: Boolean,
    ) {
        TvSideSheetStack(root = agent.page(), onDismissRequest = {}) { nav ->
            TvAccountAgentPage(nav, agent, ready(moderator), onEdit = {}, onRetry = {}, onReload = {})
        }
    }

    private fun ready(moderator: Boolean): EditorState<NotificationSettings, NotificationExtras> =
        notifications(moderator).let { EditorState.Ready(draft = it, saved = it, extras = NotificationExtras()) }

    private fun notifications(moderator: Boolean) =
        NotificationSettings(
            agents =
                mapOf(
                    NotificationAgent.Email to
                        AgentSettings(
                            serverEnabled = true,
                            types = NotificationType.MediaApproved.bit or NotificationType.IssueComment.bit,
                        ),
                    NotificationAgent.Discord to AgentSettings(serverEnabled = false, types = NotificationType.MediaAvailable.bit),
                    NotificationAgent.Telegram to
                        AgentSettings(serverEnabled = true, fields = mapOf(AgentField.TelegramChatId to "-1001234")),
                    NotificationAgent.Pushover to
                        AgentSettings(
                            fields =
                                mapOf(
                                    AgentField.PushoverAppToken to "azGDORePK8gMaC0QOYAMyEEuzJnyUi",
                                    AgentField.PushoverUserKey to "uQiRzpo4DXghDmr9QzzfQu27cmVRsG",
                                ),
                            types = NotificationType.entries.fold(0) { mask, type -> mask or type.bit },
                        ),
                ),
            discordIds = listOf("123456789012345678"),
            isModerator = moderator,
        )
}
