package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.binge.designsystem.theme.BingeExpressiveTheme
import com.cooper.binge.companion.seerr.util.createSeerrComposeRule
import com.cooper.homelab.core.presentation.editor.EditorState
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val EMAIL_ONLY = NotificationSettings(agents = mapOf(NotificationAgent.Email to AgentSettings(serverEnabled = true)))

/** The notifications page's groups: every agent but Web push, its values in rows, and its events while it is on. */
@RunWith(RobolectricTestRunner::class)
class NotificationsFormTest {
    @get:Rule
    val rule = createSeerrComposeRule()

    private var draft by mutableStateOf(EMAIL_ONLY)

    private fun show(initial: NotificationSettings) {
        draft = initial
        rule.setContent { Notifications(saved = initial) }
    }

    @Composable
    private fun Notifications(saved: NotificationSettings) {
        val current = remember { saved }
        BingeExpressiveTheme(dynamicColor = false) {
            NotificationsSettingsScreen(
                state = EditorState.Ready(draft = draft, saved = current, extras = NotificationExtras()),
                events = emptyFlow(),
                actions = EditorActions(onBack = {}, onRetry = {}, onEdit = { draft = it(draft) }, onSave = {}),
            )
        }
    }

    @Test
    fun `every agent but web push has a group, and only one that is on lists its events`() {
        show(EMAIL_ONLY)

        listOf("EMAIL", "DISCORD", "PUSHBULLET", "PUSHOVER", "TELEGRAM").forEach { rule.onNodeWithText(it).performScrollTo() }
        rule.onNodeWithText("WEB PUSH").assertDoesNotExist()
        rule.onNodeWithText("Request approved").assertExists()
        rule.onNodeWithText("The server has Discord notifications turned off", substring = true).assertExists()
    }

    @Test
    fun `a bad discord id is flagged in its row`() {
        show(EMAIL_ONLY.copy(discordIds = listOf("ann#1234")).update(NotificationAgent.Email) { it.copy(types = 4) })

        rule.onNodeWithText("Enter the numeric ID, not a username.").performScrollTo().assertExists()
    }

    @Test
    fun `a telegram chat sent events needs its chat id`() {
        show(EMAIL_ONLY.update(NotificationAgent.Telegram) { it.copy(serverEnabled = true, types = NotificationType.MediaApproved.bit) })

        rule.onNodeWithText("Required").performScrollTo()
        assertEquals(false, draft.valid)
    }

    @Test
    fun `a second discord id is added from its own row`() {
        show(EMAIL_ONLY.copy(discordIds = listOf("1234"), multipleDiscordIds = true))

        rule.onNodeWithText("Add user ID").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextInput("5678")
        rule.onNodeWithText("Done").performClick()

        assertEquals(listOf("1234", "5678"), draft.discordIds)
    }

    @Test
    fun `clearing a discord id removes it`() {
        show(EMAIL_ONLY.copy(discordIds = listOf("1234", "5678"), multipleDiscordIds = true))

        rule.onNodeWithText("1234").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("")
        rule.onNodeWithText("Done").performClick()

        assertEquals(listOf("5678"), draft.discordIds)
    }

    @Test
    fun `clearing a set pushover app token turns pushover off`() {
        show(EMAIL_ONLY.set(AgentField.PushoverAppToken, "azGDORePK8gMaC0QOYAMyEEuzJnyUi"))

        rule.onNodeWithText("azGDORePK8gMaC0QOYAMyEEuzJnyUi").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("")
        rule.onNodeWithText("Done").performClick()

        assertEquals("", draft.field(AgentField.PushoverAppToken))
        assertEquals(false, draft.isOn(NotificationAgent.Pushover))
    }

    @Test
    fun `a required key pushover still needs cannot be cleared from its sheet`() {
        val token = "azGDORePK8gMaC0QOYAMyEEuzJnyUi"
        show(
            EMAIL_ONLY
                .set(AgentField.PushoverAppToken, token)
                .set(AgentField.PushoverUserKey, "uQiRzpo4DXghDmr9QzzfQu27cmVRsG")
                .update(NotificationAgent.Pushover) { it.copy(types = NotificationType.MediaApproved.bit) },
        )

        rule.onNodeWithText("Application token").performScrollTo().performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("")
        rule.onNodeWithText("Done").performClick()

        assertEquals(token, draft.field(AgentField.PushoverAppToken))
        assertEquals(true, draft.valid)
    }

    @Test
    fun `the telegram topic is offered only where the server keeps one`() {
        show(EMAIL_ONLY)
        rule.onNodeWithText("Thread or topic ID").assertDoesNotExist()
    }

    @Test
    fun `the telegram topic row is there on a server that keeps one`() {
        show(EMAIL_ONLY.copy(telegramTopics = true))
        rule.onNodeWithText("Thread or topic ID").performScrollTo()
    }

    @Test
    fun `a pushover sound is picked from the application's sounds, the device's own first`() {
        show(
            EMAIL_ONLY
                .set(AgentField.PushoverAppToken, "azGDORePK8gMaC0QOYAMyEEuzJnyUi")
                .copy(pushoverSounds = listOf(PushoverSoundChoice("bike", "Bike"))),
        )

        rule.onNodeWithText("Device default").performScrollTo().performClick()
        rule.onNodeWithText("Bike").performClick()

        assertEquals("bike", draft.field(AgentField.PushoverSound))
    }

    /** The page saves as it changes (#930): there is no Save, and the view model never writes a draft that fails its check. */
    @Test
    fun `there is no Save to press`() {
        show(EMAIL_ONLY)

        rule.onNodeWithText("Save").assertDoesNotExist()
    }
}
