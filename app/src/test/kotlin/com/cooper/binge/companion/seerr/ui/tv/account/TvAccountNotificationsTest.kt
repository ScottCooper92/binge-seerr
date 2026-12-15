package com.cooper.binge.companion.seerr.ui.tv.account

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.settings.DisplayLanguages
import com.cooper.binge.companion.seerr.ui.settings.server.ServerListCatalog
import com.cooper.binge.companion.seerr.ui.users.settings.ADMIN
import com.cooper.binge.companion.seerr.ui.users.settings.GeneralSettingsViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationsViewModel
import com.cooper.binge.companion.seerr.ui.users.settings.REQUEST
import com.cooper.binge.companion.seerr.ui.users.settings.ScriptedSeerr
import com.cooper.binge.companion.seerr.ui.users.settings.ServedUserNotificationSettings
import com.cooper.binge.companion.seerr.ui.users.settings.keepRecord
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val AWAIT_MILLIS = 10_000L
private const val POLL_MILLIS = 25L
private const val MEDIA_APPROVED = 1 shl 2
private const val MEDIA_AVAILABLE = 1 shl 3

/**
 * The account's notifications on a TV against a server that behaves as the real one: it keeps the events a user chooses and ignores
 * the agents' own switches, which are the server's. Each agent is a row that opens its own page of events, and a press stays pressed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvAccountNotificationsTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val seerr = ScriptedSeerr(folder)
    private val viewModels = ViewModelStore()
    private lateinit var served: ServedUserNotificationSettings

    @Before
    fun setUp() {
        seerr.start()
        seerr.viewer(id = 1, permissions = ADMIN)
        seerr.serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana","permissions":$REQUEST,"userType":3}""")
        seerr.keepRecord("/api/v1/user/8/settings/main", """{"locale":"","region":"","originalLanguage":""}""")
        served =
            ServedUserNotificationSettings(
                seerr,
                8,
                """{"emailEnabled":true,"discordEnabled":false,"discordId":"1234","telegramEnabled":true,"telegramChatId":"99",
                   "pushbulletAccessToken":null,"notificationTypes":{"email":4,"telegram":0}}""",
            )
    }

    @After
    fun tearDown() {
        viewModels.clear()
        seerr.close()
    }

    private fun show(awaitRows: Boolean = true) {
        val scope = TestScope(UnconfinedTestDispatcher())
        val connection = runBlocking { seerr.connection(scope) }
        val dispatcher = mainDispatcherRule.dispatcher
        val notifications = NotificationsViewModel(connection, dispatcher, scope.backgroundScope, 8)
        val general = GeneralSettingsViewModel(connection, ServerListCatalog(connection), dispatcher, scope.backgroundScope, 8)
        viewModels.put("n", notifications)
        viewModels.put("g", general)
        composeTestRule.setContent {
            BingeTvTheme { TvAccountSettingsSheet(general, notifications, restoreTo = null, onClosed = {}) }
        }
        if (awaitRows) await("the settings") { has(string(R.string.tv_account_notifications)) }
    }

    private fun has(
        text: String,
        also: SemanticsMatcher = SemanticsMatcher("any") { true },
    ) = composeTestRule.onAllNodes(hasText(text) and also).fetchSemanticsNodes().isNotEmpty()

    private fun storedEmailEvents(): Int =
        served
            .stored()
            .getValue("notificationTypes")
            .jsonObject
            .getValue("email")
            .jsonPrimitive.int

    private fun await(
        what: String,
        done: () -> Boolean,
    ) {
        val deadline = System.nanoTime() + AWAIT_MILLIS * NANOS_PER_MILLI
        while (!done()) {
            composeTestRule.waitForIdle()
            check(System.nanoTime() < deadline) { "$what: still not there" }
            Thread.sleep(POLL_MILLIS)
        }
    }

    private fun row(text: String) = composeTestRule.onNode(hasText(text) and isFocusable())

    private fun openNotifications() {
        row(string(R.string.tv_account_notifications)).performClick()
        await("the agents") { has(string(AdminR.string.settings_agent_email)) }
    }

    private fun openEmail() {
        openNotifications()
        row(string(AdminR.string.settings_agent_email)).performClick()
        await("the email events") { has(string(AdminR.string.user_settings_type_media_approved)) }
    }

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    private fun isSwitch(state: ToggleableState) =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch) and
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    @Test
    fun `every agent is a row that says where it stands`() {
        show()
        openNotifications()

        row(string(AdminR.string.settings_agent_email)).assert(hasText(string(R.string.tv_account_agent_count, 1, 7)))
        row(string(AdminR.string.settings_agent_discord)).assert(hasText(string(R.string.tv_account_agent_off_on_server)))
        row(string(AdminR.string.user_settings_agent_telegram)).assert(hasText(string(R.string.tv_account_agent_none)))
        row(string(AdminR.string.user_settings_agent_pushbullet)).assert(hasText(string(R.string.tv_account_agent_set_up_on_phone)))
    }

    /** What failed on a device: the press said Saved and sprang back, because the server keeps no switch of its own for a user. */
    @Test
    fun `an event switched on is kept by the server and stays on`() {
        show()
        openEmail()

        row(string(AdminR.string.user_settings_type_media_available)).performClick()
        // Notifications save as they change: the press goes out once the delay has passed.
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
        await("the save to be kept") { storedEmailEvents() != MEDIA_APPROVED }

        assertEquals(MEDIA_APPROVED or MEDIA_AVAILABLE, storedEmailEvents())
        await("the switch on") { has(string(AdminR.string.user_settings_type_media_available), isSwitch(ToggleableState.On)) }
    }

    @Test
    fun `an agent the server has off says so and offers a dimmed switch that holds focus`() {
        show()
        openNotifications()

        row(string(AdminR.string.settings_agent_discord)).performClick()

        await("the note") { has(string(R.string.tv_account_agent_off_note, string(AdminR.string.settings_agent_discord))) }
        composeTestRule
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertCountEquals(1)
        row(string(AdminR.string.settings_agent_discord)).assert(isSwitch(ToggleableState.Off)).assertIsNotEnabled().assertIsFocused()
    }

    @Test
    fun `an agent that needs a value typed says to set it up on the phone`() {
        show()
        openNotifications()

        row(string(AdminR.string.user_settings_agent_pushbullet)).performClick()

        await("the note") { has(string(R.string.tv_settings_agent_setup_first)) }
        row(string(AdminR.string.user_settings_agent_pushbullet)).assert(isSwitch(ToggleableState.Off)).assertIsFocused()
    }

    private fun settle() {
        // Notifications and the account's settings save as they change: the press goes out once the delay has passed.
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
    }

    @Test
    fun `an event that could not be saved says so on the agent's page, and Retry saves it`() {
        show()
        openEmail()
        seerr.unreachable()

        row(string(AdminR.string.user_settings_type_media_available)).performClick()
        settle()
        await("the failure") { has(string(DesR.string.save_status_failed)) }

        seerr.reachable()
        row(string(DesR.string.save_status_retry)).performClick()
        settle()
        await("Saved") { has(string(DesR.string.save_status_saved)) }
        assertEquals(MEDIA_APPROVED or MEDIA_AVAILABLE, storedEmailEvents())
    }

    @Test
    fun `a setting that could not be saved says so on the account's first page, and Retry saves it`() {
        show()
        row(string(R.string.tv_account_display_language)).performClick()
        val spanish = DisplayLanguages.nativeName("es")
        await("the languages") { has(spanish) }
        seerr.unreachable()

        row(spanish).performClick()
        settle()
        pressBack()
        await("the failure") { has(string(DesR.string.save_status_failed)) }

        seerr.reachable()
        row(string(DesR.string.save_status_retry)).performClick()
        settle()
        await("Saved") { has(string(DesR.string.save_status_saved)) }
    }

    private fun settingsUnavailable() = has(string(R.string.tv_account_settings_unavailable))

    /** Both reads failed together: the page shows one failure, and its Try again has to ask for the notification read too. */
    @Test
    fun `Try again after both reads failed brings back every row, Notifications too`() {
        seerr.serve("GET /api/v1/user/8/settings/main", code = 500)
        seerr.serve("GET /api/v1/user/8/settings/notifications", code = 500)
        show(awaitRows = false)
        await("the failure") { settingsUnavailable() }

        seerr.serve("GET /api/v1/user/8/settings/main", """{"locale":"","region":"","originalLanguage":""}""")
        seerr.serve("GET /api/v1/user/8/settings/notifications", served.stored().toString())
        row(string(UiR.string.action_try_again)).performClick()

        await("the rows") { has(string(R.string.tv_account_notifications)) }
        openNotifications()
    }

    /** Only the notification read failed: its row stays, and its page says it could not be read, with a Try again of its own. */
    @Test
    fun `a notification read that failed leaves its row, and its page can try again`() {
        seerr.serve("GET /api/v1/user/8/settings/notifications", code = 500)
        show()

        row(string(R.string.tv_account_notifications)).performClick()
        await("the failure") { settingsUnavailable() }
        seerr.serve("GET /api/v1/user/8/settings/notifications", served.stored().toString())
        row(string(UiR.string.action_try_again)).performClick()

        await("the agents") { has(string(AdminR.string.settings_agent_email)) }
    }

    /** The notification read finishes second: the rows do not move, and focus stays on the row it was on. */
    @Test
    fun `a notification read that finishes after the general one moves no row and no focus`() {
        val held = seerr.serveHeld("GET /api/v1/user/8/settings/notifications")
        show()
        val first = string(R.string.tv_account_display_language)
        row(first).assertIsFocused()

        held.release(served.stored().toString())
        await("the read to finish") { seerr.count("GET", "/api/v1/user/8/settings/notifications") > 0 }
        composeTestRule.waitForIdle()

        row(first).assertIsFocused()
        assertTrue(has(string(R.string.tv_account_notifications)))
    }

    @Test
    fun `Back from an agent's page returns focus to its row`() {
        show()
        openEmail()

        pressBack()

        await("the agents") { has(string(AdminR.string.user_settings_agent_pushbullet)) }
        row(string(AdminR.string.settings_agent_email)).assertIsFocused()
    }
}

private const val NANOS_PER_MILLI = 1_000_000L
