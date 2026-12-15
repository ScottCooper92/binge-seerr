package com.cooper.binge.companion.seerr.ui.settings.server

import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.ui.users.settings.ADMIN
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvent
import com.cooper.binge.companion.seerr.ui.users.settings.ScriptedSeerr
import com.cooper.binge.companion.seerr.ui.users.settings.keepRecord
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.awaitEvent
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import com.cooper.homelab.core.presentation.editor.SaveFailure
import com.cooper.homelab.core.presentation.editor.WriteStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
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

private const val LINEAGE_MAIN =
    """{"apiKey":"old-key","applicationTitle":"Home","applicationUrl":"https://seerr.example","locale":"en",
       "discoverRegion":"GB","streamingRegion":"IE","originalLanguage":"","hideAvailable":true,"hideRequested":false,
       "partialRequestsEnabled":true,"enableSpecialEpisodes":true,"cacheImages":false,"youtubeUrl":"https://yt.example",
       "hideBlocklisted":false,"blocklistRegion":"","blocklistLanguage":"ja","blocklistedTags":"9951,210024",
       "blocklistedTagsLimit":50}"""

private const val OVERSEERR_MAIN =
    """{"apiKey":"old-key","applicationTitle":"Home","region":"US","originalLanguage":"en","hideAvailable":false,
       "partialRequestsEnabled":false,"cacheImages":true,"trustProxy":true,"csrfProtection":false}"""

class ServerGeneralViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val seerr = ScriptedSeerr(folder)
    private val viewModels = ViewModelStore()
    private lateinit var connection: SeerrConnection
    private val contentLanguage = ContentLanguage()

    @Before
    fun setUp() {
        seerr.start()
        seerr.keepRecord("/api/v1/settings/main", LINEAGE_MAIN)
        seerr.serve("POST /api/v1/settings/main/regenerate", """{"apiKey":"new-key"}""")
    }

    @After
    fun tearDown() {
        viewModels.clear()
        seerr.close()
    }

    private suspend fun TestScope.viewModel(): ServerGeneralViewModel {
        connection = seerr.connection(this)
        val vm =
            ServerGeneralViewModel(
                connection,
                ServerListCatalog(connection),
                mainDispatcherRule.dispatcher,
                backgroundScope,
                contentLanguage = contentLanguage,
            )
        viewModels.put(vm.hashCode().toString(), vm)
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    private suspend fun ServerGeneralViewModel.awaitReady(
        where: (EditorState.Ready<ServerGeneralSettings, ServerGeneralExtras>) -> Boolean = { true },
    ): EditorState.Ready<ServerGeneralSettings, ServerGeneralExtras> =
        state.first {
            it is EditorState.Ready && where(it)
        } as EditorState.Ready<ServerGeneralSettings, ServerGeneralExtras>

    /** General saves as it changes: the change goes out once the delay has passed, and the answer is adopted. */
    private suspend fun TestScope.awaitWritten(vm: ServerGeneralViewModel) {
        advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
        vm.awaitReady { !it.dirty }
    }

    @Test
    fun `the server's variant is kept for the display languages it offers`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "1.33.2", settings = "{}")
            seerr.serve("GET /api/v1/settings/main", OVERSEERR_MAIN)

            assertEquals(SeerrVariant.Overseerr, viewModel().awaitReady().extras.variant)
        }

    @Test
    fun `a list is read when a picker asks, and only once`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("GET /api/v1/regions", """[{"iso_3166_1":"GB","english_name":"United Kingdom"},{"iso_3166_1":""}]""")
            val vm = viewModel()
            assertTrue(
                vm
                    .awaitReady()
                    .extras.lists
                    .isEmpty(),
            )

            vm.loadList(ServerList.DiscoverRegions)
            val ready = vm.awaitReady { it.extras.lists[ServerList.DiscoverRegions] is ListChoices.Ready }
            vm.loadList(ServerList.DiscoverRegions)

            assertEquals(
                ListChoices.Ready(listOf(ListEntry("GB", "United Kingdom"))),
                ready.extras.lists[ServerList.DiscoverRegions],
            )
            assertEquals(1, seerr.count("GET", "/api/v1/regions"))
        }

    @Test
    fun `a list that fails to load is tried again on the next ask`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("GET /api/v1/languages", code = 500)
            val vm = viewModel()
            vm.awaitReady()

            vm.loadList(ServerList.Languages)
            vm.awaitReady { it.extras.lists[ServerList.Languages] == ListChoices.Failed }
            seerr.serve("GET /api/v1/languages", """[{"iso_639_1":"fr","english_name":"French"}]""")
            vm.loadList(ServerList.Languages)
            val ready = vm.awaitReady { it.extras.lists[ServerList.Languages] is ListChoices.Ready }

            assertEquals(ListChoices.Ready(listOf(ListEntry("fr", "French"))), ready.extras.lists[ServerList.Languages])
        }

    @Test
    fun `streaming regions come from the watch provider list`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("GET /api/v1/watchproviders/regions", """[{"iso_3166_1":"IE","english_name":"Ireland"}]""")
            val vm = viewModel()
            vm.awaitReady()

            vm.loadList(ServerList.StreamingRegions)
            val ready = vm.awaitReady { it.extras.lists[ServerList.StreamingRegions] is ListChoices.Ready }

            assertEquals(ListChoices.Ready(listOf(ListEntry("IE", "Ireland"))), ready.extras.lists[ServerList.StreamingRegions])
        }

    @Test
    fun `the jellyseerr lineage shows both regions and its own switches, never the proxy ones`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            val draft = vm.awaitReady().draft

            assertEquals("Home", draft.applicationTitle)
            assertEquals("GB", draft.discoverRegion)
            assertEquals("IE", draft.streamingRegion)
            assertEquals(false, draft.hideRequested)
            assertEquals(true, draft.specialEpisodes)
            assertEquals("https://yt.example", draft.youtubeUrl)
            assertNull(draft.trustProxy)
            assertNull(draft.csrfProtection)
            assertNull(draft.versionCheck)
            val extras = vm.awaitReady().extras
            assertEquals("old-key", extras.apiKey.key)
            assertFalse(extras.apiKey.revealed)
        }

    @Test
    fun `overseerr shows one region and the proxy switches`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "1.33.2", settings = "{}")
            seerr.serve("GET /api/v1/settings/main", OVERSEERR_MAIN)
            val draft = viewModel().awaitReady().draft

            assertEquals("US", draft.discoverRegion)
            assertNull(draft.streamingRegion)
            assertNull(draft.hideRequested)
            assertNull(draft.specialEpisodes)
            assertNull(draft.youtubeUrl)
            assertEquals(true, draft.trustProxy)
            assertEquals(false, draft.csrfProtection)
            assertEquals(false, draft.partialRequests)
        }

    @Test
    fun `saving posts only the form's fields, never the key, and adopts the answer`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationTitle = "Cinema", hideAvailable = false) }
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/main")).jsonObject
            assertEquals("Cinema", sent.getValue("applicationTitle").jsonPrimitive.content)
            assertEquals("GB", sent.getValue("discoverRegion").jsonPrimitive.content)
            assertEquals("IE", sent.getValue("streamingRegion").jsonPrimitive.content)
            assertEquals("false", sent.getValue("hideAvailable").jsonPrimitive.content)
            assertNull(sent["apiKey"])
            assertNull(sent["defaultPermissions"])
            assertNull(sent["trustProxy"])
            val ready = vm.awaitReady()
            assertEquals("Cinema", ready.saved.applicationTitle)
            assertFalse(ready.dirty)
        }

    /** #3232: the server's defaults are what a user with no choice of their own is answered in, so a save of them reads titles again. */
    @Test
    fun `saving a default tells the content language when the user chose none of their own`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("GET /api/v1/user/1/settings/main", """{"username":"Scott"}""")
            val vm = viewModel()
            vm.awaitReady()
            val start = contentLanguage.generation.value
            val tag = contentLanguage.tag
            seerr.serve("POST /api/v1/settings/main", LINEAGE_MAIN.replace(""""locale":"en"""", """"locale":"de""""))

            vm.edit { it.copy(locale = "de") }
            awaitWritten(vm)

            assertEquals(start + 1, contentLanguage.generation.value)
            assertTrue(contentLanguage.tag != tag)
        }

    @Test
    fun `saving a default the user chose themselves tells the content language nothing`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve(
                "GET /api/v1/user/1/settings/main",
                """{"username":"Scott","locale":"fr","region":"FR","originalLanguage":"fr","streamingRegion":"FR"}""",
            )
            val vm = viewModel()
            vm.awaitReady()
            val start = contentLanguage.generation.value
            seerr.serve("POST /api/v1/settings/main", LINEAGE_MAIN.replace(""""locale":"en"""", """"locale":"de""""))

            vm.edit { it.copy(locale = "de") }
            awaitWritten(vm)

            assertEquals(start, contentLanguage.generation.value)
        }

    /** #3226: a server that answers 200 and keeps the old value is a save that was not kept, not a "Saved" the next screen contradicts. */
    @Test
    fun `a change the server answers and does not keep is reported as not kept`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("POST /api/v1/settings/main", LINEAGE_MAIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationTitle = "Cinema") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)

            val ready = vm.awaitReady { it.saveFailed }
            assertEquals(SaveFailure.NotKept, ready.saveFailure)
            assertEquals("the draft stays on screen", "Cinema", ready.draft.applicationTitle)
            assertEquals("the record is what the server holds", "Home", ready.saved.applicationTitle)
        }

    /** #930: General saves as it changes. A burst of edits is one write, with no Save pressed. */
    @Test
    fun `a burst of edits is written once, a moment after the last`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationTitle = "Cinema") }
            vm.edit { it.copy(hideAvailable = false) }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS / 2)
            vm.edit { it.copy(hideRequested = true) }
            runCurrent()
            assertEquals("nothing is written while the edits keep coming", 0, seerr.count("POST", "/api/v1/settings/main"))

            awaitWritten(vm)
            assertEquals(1, seerr.count("POST", "/api/v1/settings/main"))
            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/main")).jsonObject
            assertEquals("Cinema", sent.getValue("applicationTitle").jsonPrimitive.content)
            assertEquals("true", sent.getValue("hideRequested").jsonPrimitive.content)
        }

    @Test
    fun `a write that fails keeps the change, says so, and a retry sends it`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("POST /api/v1/settings/main", """{"message":"nope"}""", code = 500)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationTitle = "Cinema") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            val failed = vm.awaitReady { it.saveFailed }
            assertEquals("the change stays, unsent", "Cinema", failed.draft.applicationTitle)
            assertTrue(failed.dirty)
            // The server is back, and keeps what the retry sends.
            seerr.keepRecord("/api/v1/settings/main", LINEAGE_MAIN)
            vm.save()
            val saved = vm.awaitReady { !it.saveFailed && !it.dirty }
            assertEquals("Cinema", saved.saved.applicationTitle)
            assertEquals(2, seerr.count("POST", "/api/v1/settings/main"))
        }

    /** A refusal is kept in the state, as well as sent as an event, so a television page that was not collecting still shows why. */
    @Test
    fun `a write the server refuses puts the change back and keeps the reason until the next change`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("POST /api/v1/settings/main", """{"message":"bad value"}""", code = 400)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationTitle = "Cinema") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)

            val refused = vm.awaitReady { it.extras.refusal != null }
            assertEquals(SeerrError.Rejected, refused.extras.refusal)
            assertFalse("a refusal is not kept for retry", refused.saveFailed)
            assertFalse("back to the saved record", refused.dirty)
            assertEquals(WriteStatus.Idle, refused.saveStatus)

            vm.edit { it.copy(applicationTitle = "Cinema") }
            assertNull("the next change moves past it", vm.awaitReady().extras.refusal)
        }

    @Test
    fun `leaving the page clears a refusal that has no timer to take it down`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("POST /api/v1/settings/main", """{"message":"bad value"}""", code = 400)
            val vm = viewModel()
            vm.awaitReady()
            vm.edit { it.copy(applicationTitle = "Cinema") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            vm.awaitReady { it.extras.refusal != null }

            vm.clearRefusal()

            assertNull(vm.awaitReady().extras.refusal)
        }

    /** Leaving the page straight after a change: the change still goes out, on the application's scope. */
    @Test
    fun `a change still waiting when the page goes is sent then`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationTitle = "Cinema") }
            viewModels.clear()
            advanceUntilIdle()
            // The write is real I/O on the server's thread, so wait for it in real time.
            withContext(Dispatchers.Default) { withTimeout(5_000) { while (seerr.count("POST", "/api/v1/settings/main") == 0) delay(10) } }

            assertEquals(1, seerr.count("POST", "/api/v1/settings/main"))
            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/main")).jsonObject
            assertEquals("Cinema", sent.getValue("applicationTitle").jsonPrimitive.content)
        }

    @Test
    fun `an address that is not a web url is never written`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationUrl = "seerr.example") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            runCurrent()

            assertEquals(0, seerr.count("POST", "/api/v1/settings/main"))
        }

    /** The old key dies with the answer, so an app signed in with it must move to the new one in the same step. */
    @Test
    fun `regenerating reconnects an api-key session with the new key`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            val notice = awaitEvent(vm.events)
            vm.regenerateApiKey()
            assertTrue(notice.await() is PageEvent.Notice)

            assertEquals(
                "new-key",
                vm
                    .awaitReady { it.extras.apiKey.key == "new-key" }
                    .extras.apiKey.key,
            )
            assertEquals(SeerrAuth.ApiKey("new-key"), connection.current().auth)
            val probe = seerr.received.last { it.url.encodedPath == "/api/v1/auth/me" }
            assertEquals("new-key", probe.headers["X-Api-Key"])
        }

    @Test
    fun `a server with an automatic blocklist has its settings, and saving sends them back`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            val draft = vm.awaitReady().draft
            assertEquals(false, draft.hideBlocklisted)
            assertEquals(BlocklistSettings(region = "", languages = "ja", tags = "9951,210024", tagsLimit = "50"), draft.blocklist)

            vm.edit { it.copy(hideBlocklisted = true, blocklist = it.blocklist?.copy(tagsLimit = "100")) }
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/main")).jsonObject
            assertEquals("true", sent.getValue("hideBlocklisted").jsonPrimitive.content)
            assertEquals("100", sent.getValue("blocklistedTagsLimit").jsonPrimitive.content)
            assertEquals("ja", sent.getValue("blocklistLanguage").jsonPrimitive.content)
        }

    @Test
    fun `a server that predates the blocklist region and languages has neither, and is sent neither`() =
        runTest {
            val seerr30Main =
                """{"apiKey":"old-key","applicationTitle":"Home","discoverRegion":"GB","streamingRegion":"IE",
                   "hideBlocklisted":false,"blocklistedTags":"9951","blocklistedTagsLimit":50}"""
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.keepRecord("/api/v1/settings/main", seerr30Main)
            val vm = viewModel()
            val draft = vm.awaitReady().draft
            assertEquals(BlocklistSettings(region = null, languages = null, tags = "9951", tagsLimit = "50"), draft.blocklist)

            vm.edit { it.copy(applicationTitle = "Cinema") }
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/main")).jsonObject
            assertNull(sent["blocklistedTags"])
            assertNull(sent["blocklistRegion"])
            assertNull(sent["blocklistLanguage"])
        }

    @Test
    fun `an application url typed with a trailing slash is kept, not reported as a change the server dropped`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(applicationUrl = "https://seerr.example.com/") }
            awaitWritten(vm)

            assertFalse(vm.awaitReady().saveFailed)
        }

    @Test
    fun `a server without a blocklist has no blocklist settings and is sent none`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "1.33.2", settings = "{}")
            seerr.keepRecord("/api/v1/settings/main", OVERSEERR_MAIN)
            val vm = viewModel()
            val draft = vm.awaitReady().draft
            assertNull(draft.blocklist)
            assertNull(draft.hideBlocklisted)

            vm.edit { it.copy(applicationTitle = "Cinema") }
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/main")).jsonObject
            assertNull(sent["blocklistedTags"])
            assertNull(sent["hideBlocklisted"])
        }

    @Test
    fun `the saved tags are named once`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("GET /api/v1/keyword/9951", """{"id":9951,"name":"kaiju"}""")
            seerr.serve("GET /api/v1/keyword/210024", """{"id":210024,"name":"anime"}""")
            val vm = viewModel()
            vm.awaitReady()

            vm.loadKeywordNames(listOf(9951, 210024))
            val named = vm.awaitReady { it.extras.keywords.names.size == 2 }
            vm.loadKeywordNames(listOf(9951, 210024))
            assertEquals(mapOf(9951 to "kaiju", 210024 to "anime"), named.extras.keywords.names)
            assertEquals(1, seerr.count("GET", "/api/v1/keyword/9951"))
        }

    /** The tags page owns the tags (#930): a Save here leaves them out, so it cannot overwrite what that page wrote. */
    @Test
    fun `saving the general page never sends the tags, under either name`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()
            vm.edit { it.copy(applicationTitle = "Cinema") }

            // The tags page saves a different set after General loaded.
            seerr.serve(
                "GET /api/v1/settings/main",
                LINEAGE_MAIN.replace("\"blocklistedTags\":\"9951,210024\"", "\"blocklistedTags\":\"4344\""),
            )
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/settings/main")).jsonObject
            assertEquals("Cinema", sent.getValue("applicationTitle").jsonPrimitive.content)
            assertNull(sent["blocklistedTags"])
            assertNull(sent["blacklistedTags"])
            assertEquals("50", sent.getValue("blocklistedTagsLimit").jsonPrimitive.content)
        }

    /** The tags page saves them itself; back on General, the saved record and the draft both take what the server holds. */
    @Test
    fun `tags saved elsewhere are re-read into the record without touching the page's other settings`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()
            vm.edit { it.copy(applicationTitle = "Cinema") }
            awaitWritten(vm)

            seerr.serve(
                "GET /api/v1/settings/main",
                LINEAGE_MAIN.replace("\"blocklistedTags\":\"9951,210024\"", "\"blocklistedTags\":\"4344\""),
            )
            vm.refreshBlocklistTags()
            val refreshed = vm.awaitReady { it.saved.blocklist?.tags == "4344" }

            assertEquals("4344", refreshed.draft.blocklist?.tags)
            assertEquals("Cinema", refreshed.draft.applicationTitle)
        }
}
