package com.cooper.binge.companion.seerr.ui.settings.server

import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.users.settings.ADMIN
import com.cooper.binge.companion.seerr.ui.users.settings.NotificationType
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvent
import com.cooper.binge.companion.seerr.ui.users.settings.ScriptedSeerr
import com.cooper.binge.companion.seerr.ui.users.settings.keepRecord
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.awaitEvent
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import com.cooper.homelab.core.presentation.editor.WriteStatus
import com.cooper.homelab.core.testing.RecordingAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Base64
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val EMAIL =
    """{"enabled":true,"types":6,"options":{"emailFrom":"seerr@example.com","senderName":"Seerr","smtpHost":"smtp.example.com",
        "smtpPort":465,"secure":true,"ignoreTls":false,"requireTls":false,"allowSelfSigned":false,"authUser":"","authPass":"",
        "pgpMode":"legacy"}}"""

private const val NTFY =
    """{"enabled":true,"types":2,"options":{"url":"https://ntfy.example.com","topic":"seerr",
        "authMethodUsernamePassword":true,"username":"me","password":"pw",
        "authMethodToken":true,"token":"tk"}}"""

private const val PUSHOVER = """{"enabled":false,"types":0,"options":{"accessToken":"","userToken":"","sound":""}}"""

private const val TELEGRAM = """{"enabled":true,"types":0,"options":{"botAPI":"t","chatId":"1","messageThreadId":""}}"""

private const val SOUNDS = """[{"name":"pushover","description":"Pushover (default)"},{"name":"bike","description":"Bike"}]"""

/** Long enough for a keystroke to land while a sounds fetch is still out. */
private const val SLOW_SOUNDS_MILLIS = 400L

class NotificationAgentViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val seerr = ScriptedSeerr(folder)
    private val viewModels = ViewModelStore()
    private val analytics = RecordingAnalytics()
    private val agentChanges = NotificationAgentChanges()

    @Before
    fun setUp() {
        seerr.start()
        seerr.viewer(id = 1, permissions = ADMIN)
        seerr.keepRecord("/api/v1/settings/notifications/email", EMAIL)
        seerr.serve("POST /api/v1/settings/notifications/email/test", "", code = 204)
        seerr.keepRecord("/api/v1/settings/notifications/ntfy", NTFY)
        seerr.serve("GET /api/v1/settings/notifications/pushover", PUSHOVER)
        // Saved as typed (#930): the server answers with what it was sent. A save left unanswered would be refused and
        // put the saved record back (#1475), taking the typed token with it.
        seerr.serveFrom("POST /api/v1/settings/notifications/pushover") { it.body?.utf8().orEmpty() }
        seerr.serve("GET /api/v1/settings/notifications/pushover/sounds", SOUNDS)
        seerr.serve("GET /api/v1/settings/notifications/telegram", TELEGRAM)
    }

    @After
    fun tearDown() {
        viewModels.clear()
        seerr.close()
    }

    private suspend fun TestScope.viewModel(agent: ServerAgent): NotificationAgentViewModel {
        val vm =
            NotificationAgentViewModel(
                seerr.connection(this),
                mainDispatcherRule.dispatcher,
                agent,
                analytics,
                backgroundScope,
                agentChanges = agentChanges,
            )
        vm.soundsDebounceMillis = 10
        viewModels.put(vm.hashCode().toString(), vm)
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    private suspend fun NotificationAgentViewModel.awaitReady(
        where: (EditorState.Ready<AgentForm, AgentExtras>) -> Boolean = { true },
    ): EditorState.Ready<AgentForm, AgentExtras> =
        state.first {
            it is EditorState.Ready && where(it)
        } as EditorState.Ready<AgentForm, AgentExtras>

    /** The page saves as it changes: the change goes out once the delay has passed, and the answer is adopted. */
    private suspend fun TestScope.awaitWritten(vm: NotificationAgentViewModel) {
        advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
        vm.awaitReady { !it.dirty && it.saveStatus == WriteStatus.Saved }
    }

    /** Lets the delay pass, so a change that may be sent would have been. */
    private fun TestScope.letTheDelayPass() {
        advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
        runCurrent()
    }

    @Test
    fun `a change is written as made, and a failed write keeps it until a retry sends it`() =
        runTest {
            seerr.serve("POST /api/v1/settings/notifications/email", """{"message":"nope"}""", code = 500)
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()

            vm.toggleType(NotificationType.MediaAvailable.bit)
            runCurrent()
            assertEquals("nothing is written before the delay", 0, seerr.count("POST", "/api/v1/settings/notifications/email"))
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            val failed = vm.awaitReady { it.saveFailed }
            assertTrue("the change stays, unsent", failed.dirty)

            seerr.serve(
                "POST /api/v1/settings/notifications/email",
                EMAIL.replace("\"types\":6", "\"types\":${6 xor NotificationType.MediaAvailable.bit}"),
            )
            vm.save()
            val saved = vm.awaitReady { !it.saveFailed && !it.dirty }
            assertEquals(6 xor NotificationType.MediaAvailable.bit, saved.saved.types)
            assertEquals(2, seerr.count("POST", "/api/v1/settings/notifications/email"))
        }

    /** A refusal is kept in the state, as well as sent as an event, so a television page that was not collecting still shows why. */
    @Test
    fun `a write the server refuses puts the change back and keeps the reason until the next change`() =
        runTest {
            seerr.serve("POST /api/v1/settings/notifications/email", """{"message":"bad value"}""", code = 400)
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()

            vm.toggleType(NotificationType.MediaAvailable.bit)
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)

            val refused = vm.awaitReady { it.extras.refusal != null }
            assertEquals(SeerrError.Rejected, refused.extras.refusal)
            assertFalse("a refusal is not kept for retry", refused.saveFailed)
            assertFalse("back to the saved record", refused.dirty)

            vm.toggleType(NotificationType.MediaAvailable.bit)
            assertNull("the next change moves past it", vm.awaitReady().extras.refusal)
        }

    /** #1556: the agents list reads again only once the server has taken a write, never on a refused one. */
    @Test
    fun `a write the server takes is said to the agents list, and a refused one is not`() =
        runTest {
            val said = mutableListOf<ServerAgent>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { agentChanges.changes.collect { said += it } }
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()
            seerr.serve("POST /api/v1/settings/notifications/email", """{"message":"nope"}""", code = 500)

            vm.toggleType(NotificationType.MediaAvailable.bit)
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            vm.awaitReady { it.saveFailed }
            assertEquals(emptyList<ServerAgent>(), said)

            seerr.serve(
                "POST /api/v1/settings/notifications/email",
                EMAIL.replace("\"types\":6", "\"types\":${6 xor NotificationType.MediaAvailable.bit}"),
            )
            vm.save()
            vm.awaitReady { !it.saveFailed && !it.dirty }
            assertEquals(listOf(ServerAgent.Email), said)
        }

    @Test
    fun `only the options holding a username opt out of autocorrect`() {
        assertEquals(
            setOf(AgentOption.EmailAuthUser, AgentOption.NtfyUsername),
            AgentOption.entries.filterNot { it.autoCorrect }.toSet(),
        )
    }

    @Test
    fun `an agent's options are read as typed, and written back typed with the unknown ones kept`() =
        runTest {
            val vm = viewModel(ServerAgent.Email)
            val draft = vm.awaitReady().draft
            assertTrue(draft.enabled)
            assertEquals("465", draft.option(AgentOption.EmailSmtpPort))
            assertTrue(draft.switched(AgentOption.EmailSecure))
            assertEquals("", draft.option(AgentOption.EmailAuthUser))
            assertTrue(draft.types and NotificationType.MediaApproved.bit != 0)

            vm.setOption(AgentOption.EmailSmtpPort, "587")
            vm.setOption(AgentOption.EmailSecure, "false")
            vm.setOption(AgentOption.EmailAuthUser, " mailer ")
            vm.toggleType(NotificationType.MediaAvailable.bit)
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/email")).jsonObject
            assertEquals("true", sent.getValue("enabled").jsonPrimitive.content)
            assertEquals(
                6 xor NotificationType.MediaAvailable.bit,
                sent
                    .getValue("types")
                    .jsonPrimitive.content
                    .toInt(),
            )
            val options = sent.getValue("options").jsonObject
            assertEquals("587", options.getValue("smtpPort").jsonPrimitive.content)
            assertFalse(options.getValue("smtpPort").jsonPrimitive.isString)
            assertEquals("false", options.getValue("secure").jsonPrimitive.content)
            assertFalse(options.getValue("secure").jsonPrimitive.isString)
            assertEquals("mailer", options.getValue("authUser").jsonPrimitive.content)
            assertEquals("legacy", options.getValue("pgpMode").jsonPrimitive.content)
            assertEquals(
                listOf("notification_agent_changed" to mapOf("agent" to "email", "action" to "updated")),
                analytics.events,
            )
        }

    @Test
    fun `an agent that is on is not written without what it sends through, and one that is off is`() =
        runTest {
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()
            vm.setOption(AgentOption.EmailSmtpHost, "")
            assertFalse(vm.awaitReady().draft.valid)
            letTheDelayPass()
            assertEquals(0, seerr.count("POST", "/api/v1/settings/notifications/email"))

            vm.setEnabled(false)
            assertTrue(vm.awaitReady().draft.valid)
            awaitWritten(vm)
            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/email")).jsonObject
            assertEquals("false", sent.getValue("enabled").jsonPrimitive.content)
            assertEquals("6", sent.getValue("types").jsonPrimitive.content)
        }

    @Test
    fun `a required number option that does not parse is held the same as a blank one`() =
        runTest {
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()
            vm.setOption(AgentOption.EmailSmtpPort, "abcd")
            assertFalse(vm.awaitReady().draft.valid)
            letTheDelayPass()
            assertEquals(0, seerr.count("POST", "/api/v1/settings/notifications/email"))
        }

    @Test
    fun `an optional number option left blank is sent as null, not an empty string`() =
        runTest {
            seerr.keepRecord(
                "/api/v1/settings/notifications/ntfy",
                """{"enabled":false,"types":0,"options":{"url":"","topic":"","priority":5}}""",
            )
            val vm = viewModel(ServerAgent.Ntfy)
            assertEquals("5", vm.awaitReady().draft.option(AgentOption.NtfyPriority))

            vm.setOption(AgentOption.NtfyPriority, "")
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/ntfy")).jsonObject
            assertEquals(JsonNull, sent.getValue("options").jsonObject.getValue("priority"))
        }

    @Test
    fun `a number option typed with a leading zero is kept, as the number it is sent as`() =
        runTest {
            seerr.keepRecord(
                "/api/v1/settings/notifications/ntfy",
                """{"enabled":false,"types":0,"options":{"url":"","topic":"","priority":5}}""",
            )
            val vm = viewModel(ServerAgent.Ntfy)
            vm.awaitReady()

            vm.setOption(AgentOption.NtfyPriority, "03")
            awaitWritten(vm)

            assertFalse(vm.awaitReady().saveFailed)
        }

    @Test
    fun `each ntfy priority level is saved as its number, and an unknown stored one is left as found`() =
        runTest {
            seerr.keepRecord(
                "/api/v1/settings/notifications/ntfy",
                """{"enabled":false,"types":0,"options":{"url":"","topic":"","priority":7}}""",
            )
            val vm = viewModel(ServerAgent.Ntfy)
            assertEquals("7", vm.awaitReady().draft.option(AgentOption.NtfyPriority))
            assertEquals(listOf("1", "2", "3", "4", "5"), NtfyPriorityLevel.entries.map { it.value })

            vm.setOption(AgentOption.NtfyPriority, NtfyPriorityLevel.High.value)
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/ntfy")).jsonObject
            assertEquals(
                "4",
                sent
                    .getValue("options")
                    .jsonObject
                    .getValue("priority")
                    .jsonPrimitive.content,
            )
        }

    @Test
    fun `a pushover sound can be put back to the device default`() =
        runTest {
            seerr.keepRecord(
                "/api/v1/settings/notifications/pushover",
                """{"enabled":false,"types":0,"options":{"accessToken":"","userToken":"","sound":"bike"}}""",
            )
            val vm = viewModel(ServerAgent.Pushover)
            assertEquals("bike", vm.awaitReady().draft.option(AgentOption.PushoverSound))

            vm.setOption(AgentOption.PushoverSound, "")
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/pushover")).jsonObject
            assertEquals(
                "",
                sent
                    .getValue("options")
                    .jsonObject
                    .getValue("sound")
                    .jsonPrimitive.content,
            )
        }

    @Test
    fun `turning on one ntfy auth method turns the other off, and a server holding both stays fixable`() =
        runTest {
            val vm = viewModel(ServerAgent.Ntfy)
            // The server is already holding both, which this app could write before this change.
            val loaded = vm.awaitReady().draft
            assertTrue(loaded.switched(AgentOption.NtfyAuthByPassword))
            assertTrue(loaded.switched(AgentOption.NtfyAuthByToken))

            vm.setOption(AgentOption.NtfyAuthByToken, true.toString())

            val draft = vm.awaitReady().draft
            assertTrue(draft.switched(AgentOption.NtfyAuthByToken))
            assertFalse(draft.switched(AgentOption.NtfyAuthByPassword))

            vm.setOption(AgentOption.NtfyAuthByPassword, true.toString())
            val swapped = vm.awaitReady().draft
            assertTrue(swapped.switched(AgentOption.NtfyAuthByPassword))
            assertFalse(swapped.switched(AgentOption.NtfyAuthByToken))
        }

    @Test
    fun `the email TLS trio reads as one choice, and a pick writes exactly one of the three`() =
        runTest {
            // The server is holding a pair the web client cannot produce, which this app could write before this change.
            seerr.serve(
                "GET /api/v1/settings/notifications/email",
                """{"enabled":true,"types":6,"options":{"emailFrom":"seerr@example.com","smtpHost":"smtp.example.com",
                    "smtpPort":587,"secure":false,"ignoreTls":true,"requireTls":true}}""",
            )
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()
            assertEquals(EmailEncryption.StartTlsAlways, EmailEncryption.of(vm.awaitReady().draft))

            vm.setEncryption(EmailEncryption.None)
            awaitWritten(vm)

            val options =
                Json
                    .parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/email"))
                    .jsonObject
                    .getValue("options")
                    .jsonObject
            assertEquals("true", options.getValue("ignoreTls").jsonPrimitive.content)
            assertEquals("false", options.getValue("requireTls").jsonPrimitive.content)
            assertEquals("false", options.getValue("secure").jsonPrimitive.content)
        }

    /**
     * Inside the save's delay the draft is ahead of the saved form, and a test sends the draft (#1457). Waiting with the
     * thread blocked holds virtual time, so the save cannot go out first however the two would otherwise interleave (#1454).
     */
    @Test
    fun `a test inside the save's delay sends the unsaved draft, not the saved form`() =
        runTest {
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()
            vm.setOption(AgentOption.EmailSenderName, "Test sender")
            runCurrent()

            vm.test()

            assertTrue(
                seerr.awaitCountHoldingTime(
                    "POST",
                    "/api/v1/settings/notifications/email/test",
                    moreThan = 0,
                    timeoutMillis = seerr.expectedCallWaitMillis(),
                    pump = ::runCurrent,
                ),
            )
            assertEquals("no save has gone out yet", 0, seerr.count("POST", "/api/v1/settings/notifications/email"))
            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/email/test")).jsonObject
            assertEquals(
                "Test sender",
                sent
                    .getValue("options")
                    .jsonObject
                    .getValue("senderName")
                    .jsonPrimitive.content,
            )
        }

    @Test
    fun `a test sends the draft as typed and reports either way`() =
        runTest {
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()
            // The page saves as it changes (#930), so the edit has a save of its own. Let it land first, so what follows
            // measures the test alone, however the save and the test would otherwise interleave (#1454).
            seerr.serve(
                "POST /api/v1/settings/notifications/email",
                EMAIL.replace("\"senderName\":\"Seerr\"", "\"senderName\":\"Test sender\""),
            )
            vm.setOption(AgentOption.EmailSenderName, "Test sender")
            awaitWritten(vm)
            assertEquals(1, seerr.count("POST", "/api/v1/settings/notifications/email"))
            val notice = awaitEvent(vm.events)
            vm.test()
            assertEquals(PageEvent.Notice(AdminR.string.server_settings_agent_tested), notice.await())
            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/email/test")).jsonObject
            assertEquals(
                "Test sender",
                sent
                    .getValue("options")
                    .jsonObject
                    .getValue("senderName")
                    .jsonPrimitive.content,
            )
            assertEquals("a test is not a save", 1, seerr.count("POST", "/api/v1/settings/notifications/email"))
            assertEquals(
                listOf(
                    "notification_agent_changed" to mapOf("agent" to "email", "action" to "updated"),
                    "notification_agent_changed" to mapOf("agent" to "email", "action" to "tested"),
                ),
                analytics.events,
            )

            seerr.serve("POST /api/v1/settings/notifications/email/test", """{"message":"boom"}""", code = 500)
            val failed = awaitEvent(vm.events)
            vm.test()
            assertEquals("the server's reason, not a generic failure", PageEvent.TestFailed("boom"), failed.await())
            // `test()` reports the outcome before it clears `testing`, so await the flag rather
            // than sampling it the moment the event lands.
            assertFalse(vm.awaitReady { !it.extras.testing }.extras.testing)
            // The failed test above must not have added an event of its own.
            assertEquals(2, analytics.events.size)
        }

    @Test
    fun `a failed test with no reason from the server stays the generic failure`() =
        runTest {
            val vm = viewModel(ServerAgent.Email)
            vm.awaitReady()
            seerr.serve("POST /api/v1/settings/notifications/email/test", "", code = 500)
            val failed = awaitEvent(vm.events)
            vm.test()
            assertEquals(PageEvent.Failed(SeerrError.Server), failed.await())
        }

    @Test
    fun `pushover asks for the sounds of the application token once it is typed`() =
        runTest {
            val vm = viewModel(ServerAgent.Pushover)
            assertTrue(
                vm
                    .awaitReady()
                    .extras.sounds
                    .isEmpty(),
            )
            vm.setOption(AgentOption.PushoverAccessToken, "app-token")
            val sounds = vm.awaitReady { it.extras.sounds.isNotEmpty() }.extras.sounds
            assertEquals(listOf("pushover", "bike"), sounds.map { it.name })
            assertEquals(
                "app-token",
                seerr.received
                    .last { it.url.encodedPath.endsWith("/sounds") }
                    .url
                    .queryParameter("token"),
            )
        }

    /** A keystroke cancels the sounds fetch in flight; the cancellation must not empty the picker on its way out (#1025). */
    @Test
    fun `a token edited while its sounds load keeps the picker full until the next answer`() =
        runTest {
            val vm = viewModel(ServerAgent.Pushover)
            vm.awaitReady()
            vm.setOption(AgentOption.PushoverAccessToken, "app-token")
            vm.awaitReady { it.extras.sounds.isNotEmpty() }
            val seen = mutableListOf<Int>()
            backgroundScope.launch {
                vm.state.collect { state -> (state as? EditorState.Ready)?.let { seen += it.extras.sounds.size } }
            }
            seerr.serveFrom("GET /api/v1/settings/notifications/pushover/sounds", delayMillis = SLOW_SOUNDS_MILLIS) { SOUNDS }

            vm.setOption(AgentOption.PushoverAccessToken, "app-token-2")
            seerr.awaitCount("GET", "/api/v1/settings/notifications/pushover/sounds", moreThan = 1)
            vm.setOption(AgentOption.PushoverAccessToken, "app-token-3")
            seerr.awaitCount("GET", "/api/v1/settings/notifications/pushover/sounds", moreThan = 2)
            withContext(Dispatchers.IO) { delay(SLOW_SOUNDS_MILLIS * 2) }
            vm.awaitReady { it.draft.option(AgentOption.PushoverAccessToken) == "app-token-3" }

            assertFalse("the picker emptied mid-fetch: $seen", 0 in seen)
        }

    @Test
    fun `the webhook template is sent as typed, since the server checks it parses and stores it encoded itself`() =
        runTest {
            val template = "{\n  \"subject\": \"{{subject}}\"\n}"
            seerr.keepRecord(
                "/api/v1/settings/notifications/webhook",
                """{"enabled":false,"types":0,"options":{"webhookUrl":"","jsonPayload":${Json.encodeToString(template)}}}""",
            )
            val stored = Base64.getEncoder().encodeToString(Json.encodeToString("{\"event\": \"{{event}}\"}").toByteArray())
            // The server keeps what it is sent, and stores the template encoded itself.
            seerr.serveFrom("POST /api/v1/settings/notifications/webhook") { request ->
                val sent = Json.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject
                val options = sent.getValue("options").jsonObject + ("jsonPayload" to JsonPrimitive(stored))
                JsonObject(sent + ("options" to JsonObject(options))).toString()
            }
            val vm = viewModel(ServerAgent.Webhook)
            assertEquals(template, vm.awaitReady().draft.option(AgentOption.WebhookJsonPayload))

            vm.setOption(AgentOption.WebhookJsonPayload, "{\"event\": \"{{event}}\"}")
            awaitWritten(vm)
            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/webhook")).jsonObject
            val payload =
                sent
                    .getValue("options")
                    .jsonObject
                    .getValue("jsonPayload")
                    .jsonPrimitive.content
            assertEquals("{\"event\": \"{{event}}\"}", payload)

            // The response holds the server's encoding; the form keeps the text, so the next write sends text.
            assertEquals("{\"event\": \"{{event}}\"}", vm.awaitReady().draft.option(AgentOption.WebhookJsonPayload))
            vm.setOption(AgentOption.WebhookUrl, "https://hooks.example/x")
            awaitWritten(vm)
            val again = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/webhook")).jsonObject
            assertEquals(
                "{\"event\": \"{{event}}\"}",
                again
                    .getValue("options")
                    .jsonObject
                    .getValue("jsonPayload")
                    .jsonPrimitive.content,
            )
        }

    @Test
    fun `Overseerr and Seerr before 3_3 get the webhook template JSON-encoded, on save and on test`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "1.35.0", settings = "{}")
            seerr.keepRecord(
                "/api/v1/settings/notifications/webhook",
                """{"enabled":false,"types":0,"options":{"webhookUrl":"","jsonPayload":"{}"}}""",
            )
            seerr.serve("POST /api/v1/settings/notifications/webhook/test", "{}")
            val vm = viewModel(ServerAgent.Webhook)
            vm.awaitReady()
            val template = "{\"event\": \"{{event}}\"}"

            vm.setOption(AgentOption.WebhookJsonPayload, template)
            awaitWritten(vm)

            fun payload(path: String) =
                Json
                    .parseToJsonElement(seerr.body("POST", path))
                    .jsonObject
                    .getValue("options")
                    .jsonObject
                    .getValue("jsonPayload")
                    .jsonPrimitive.content
            assertEquals(Json.encodeToString(template), payload("/api/v1/settings/notifications/webhook"))

            vm.test()
            vm.awaitReady { !it.extras.testing }
            assertEquals(Json.encodeToString(template), payload("/api/v1/settings/notifications/webhook/test"))
        }

    @Test
    fun `an agent's embedPoster goes back as it was read, though no page shows it`() =
        runTest {
            seerr.keepRecord(
                "/api/v1/settings/notifications/slack",
                """{"enabled":false,"embedPoster":true,"types":0,"options":{"webhookUrl":"","locale":"en"}}""",
            )
            val vm = viewModel(ServerAgent.Slack)
            vm.awaitReady()

            vm.setOption(AgentOption.SlackWebhookUrl, "https://hooks.example/x")
            awaitWritten(vm)
            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/notifications/slack")).jsonObject
            assertEquals(true, sent.getValue("embedPoster").jsonPrimitive.boolean)
        }

    @Test
    fun `Overseerr's Telegram agent has no topic, so the page does not offer one`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "1.33.2", settings = "{}")
            val vm = viewModel(ServerAgent.Telegram)
            assertTrue(
                AgentOption.TelegramMessageThreadId in
                    vm.awaitReady { AgentOption.TelegramMessageThreadId in it.extras.withheld }.extras.withheld,
            )
        }

    @Test
    fun `Jellyseerr before 2_2 has no Telegram topic on the agent either`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "2.1.0", settings = "{}")
            val vm = viewModel(ServerAgent.Telegram)
            assertTrue(
                AgentOption.TelegramMessageThreadId in
                    vm.awaitReady { AgentOption.TelegramMessageThreadId in it.extras.withheld }.extras.withheld,
            )
        }

    @Test
    fun `Seerr's Telegram agent keeps its topic`() =
        runTest {
            val vm = viewModel(ServerAgent.Telegram)
            assertTrue(
                vm
                    .awaitReady()
                    .extras.withheld
                    .isEmpty(),
            )
        }
}
