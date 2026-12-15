package com.cooper.binge.companion.seerr.ui.users.settings

import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.ui.settings.server.ServerListCatalog
import com.cooper.binge.companion.seerr.ui.users.UserOrigin
import com.cooper.binge.companion.seerr.ui.users.UserSettingsChanges
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.homelab.core.presentation.editor.EditorState
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import com.cooper.homelab.core.presentation.editor.WriteStatus
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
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

class GeneralSettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val seerr = ScriptedSeerr(folder)
    private val viewModels = ViewModelStore()

    @Before
    fun setUp() {
        seerr.start()
        seerr.serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana","permissions":$REQUEST,"userType":3}""")
        seerr.keepRecord(
            "/api/v1/user/8/settings/main",
            """{"username":"Ana","email":"ana@example.com","discordId":"","locale":"en","region":"GB","originalLanguage":"",
               "movieQuotaLimit":5,"movieQuotaDays":7,"globalMovieQuotaLimit":10,"globalMovieQuotaDays":7,
               "globalTvQuotaLimit":0,"globalTvQuotaDays":7,"watchlistSyncMovies":true}""",
        )
    }

    private val settingsChanges = UserSettingsChanges()

    @After
    fun tearDown() {
        viewModels.clear()
        seerr.close()
    }

    private val contentLanguage = ContentLanguage()

    private suspend fun TestScope.viewModel(): GeneralSettingsViewModel {
        val connection = seerr.connection(this)
        val vm =
            GeneralSettingsViewModel(
                connection,
                ServerListCatalog(connection),
                mainDispatcherRule.dispatcher,
                backgroundScope,
                8,
                settingsChanges = settingsChanges,
                contentLanguage = contentLanguage,
            )
        viewModels.put(vm.hashCode().toString(), vm)
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    private suspend fun GeneralSettingsViewModel.awaitReady(): EditorState.Ready<GeneralSettings, UserGeneralExtras> =
        state.first {
            it is EditorState.Ready && it.saveStatus != WriteStatus.Saving
        } as EditorState.Ready<GeneralSettings, UserGeneralExtras>

    /** A user's General saves as it changes: the change goes out once the delay has passed, and the re-read is adopted. */
    private suspend fun TestScope.awaitWritten(vm: GeneralSettingsViewModel) {
        advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
        vm.state.first { it is EditorState.Ready && !it.dirty }
    }

    @Test
    fun `the record reads with the server's defaults alongside, and a manager may edit the quotas`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val draft = viewModel().awaitReady().draft

            assertEquals("Ana", draft.displayName)
            assertEquals(UserOrigin.Jellyfin, draft.accountType)
            assertEquals(UserRole.User, draft.role)
            assertTrue(draft.movieQuotaOverride)
            assertEquals(5, draft.movieQuotaLimit)
            // No override of its own: the switch is off, and turning it on starts from the server's quota.
            assertFalse(draft.tvQuotaOverride)
            assertEquals(0, draft.tvQuotaLimit)
            assertEquals(7, draft.tvQuotaDays)
            assertEquals(QuotaDefault(limit = 10, days = 7), draft.defaultMovieQuota)
            assertEquals(QuotaDefault(limit = 0, days = 7), draft.defaultTvQuota)
            assertEquals(true, draft.watchlistSyncMovies)
            assertNull(draft.watchlistSyncTv)
            assertTrue(draft.canEditQuotas)
            assertTrue(draft.canEditEmail)
        }

    /** A user changing their own language is the signed-in user's: what depends on it is read again once, as they leave the settings (#3225). */
    @Test
    fun `the signed-in user's change of language is acted on once, as the settings are left`() =
        runTest {
            seerr.viewer(id = 8, permissions = REQUEST)
            val vm = viewModel()
            vm.awaitReady()
            val start = contentLanguage.generation.value

            vm.edit { it.copy(locale = "de") }
            awaitWritten(vm)
            assertEquals("not while the settings are open", start, contentLanguage.generation.value)
            vm.edit { it.copy(region = "DE") }
            vm.edit { it.copy(originalLanguage = "de") }
            awaitWritten(vm)
            vm.leaveSettings()
            vm.leaveSettings()

            assertEquals(start + 1, contentLanguage.generation.value)
        }

    /** The user can leave before the write returns, and nothing else would leave the settings after it: the write acts at once, as it lands. */
    @Test
    fun `a change still being saved as the settings are left is acted on when it lands`() =
        runTest {
            seerr.viewer(id = 8, permissions = REQUEST)
            val held = seerr.serveHeld("POST /api/v1/user/8/settings/main")
            val vm = viewModel()
            vm.awaitReady()
            val start = contentLanguage.generation.value

            vm.edit { it.copy(locale = "de") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            seerr.awaitCount("POST", "/api/v1/user/8/settings/main", moreThan = 0)
            vm.leaveSettings()
            assertEquals("the write has not landed", start, contentLanguage.generation.value)

            // The server keeps the change as the held write lands, so the read back after it is the record with it.
            seerr.serve(
                "GET /api/v1/user/8/settings/main",
                """{"username":"Ana","email":"ana@example.com","discordId":"","locale":"de","region":"GB","originalLanguage":"",
                   "movieQuotaLimit":5,"movieQuotaDays":7,"globalMovieQuotaLimit":10,"globalMovieQuotaDays":7,
                   "globalTvQuotaLimit":0,"globalTvQuotaDays":7,"watchlistSyncMovies":true}""",
            )
            held.release()
            vm.state.first { it is EditorState.Ready && !it.dirty }

            assertEquals(start + 1, contentLanguage.generation.value)
        }

    @Test
    fun `a save that changes none of the four, or another user's change, acts on nothing`() =
        runTest {
            seerr.viewer(id = 8, permissions = REQUEST)
            val own = viewModel()
            own.awaitReady()
            val start = contentLanguage.generation.value

            own.edit { it.copy(displayName = "Ana B") }
            awaitWritten(own)
            own.leaveSettings()
            assertEquals(start, contentLanguage.generation.value)

            seerr.viewer(id = 1, permissions = ADMIN)
            val other = viewModel()
            other.awaitReady()
            other.edit { it.copy(locale = "fr") }
            awaitWritten(other)
            other.leaveSettings()
            assertEquals("a change to another user's settings reads nothing", start, contentLanguage.generation.value)
        }

    @Test
    fun `a user editing themself keeps a media-server email read-only and cannot touch the quotas`() =
        runTest {
            seerr.viewer(id = 8, permissions = REQUEST)
            val draft = viewModel().awaitReady().draft
            assertFalse(draft.canEditQuotas)
            assertFalse(draft.canEditEmail)
        }

    /** The server keeps the old quota for a manager's own record or another manager's, so the editor is not offered (#1014). */
    @Test
    fun `a manager may not edit the quotas of themself or of another manager`() =
        runTest {
            seerr.viewer(id = 8, permissions = ADMIN)
            assertFalse(viewModel().awaitReady().draft.canEditQuotas)

            seerr.viewer(id = 1, permissions = MANAGE_USERS)
            seerr.serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana","permissions":$MANAGE_USERS,"userType":3}""")
            assertFalse(viewModel().awaitReady().draft.canEditQuotas)
        }

    @Test
    fun `the placeholder name is what the server would fall back to, never the display name being cleared`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve(
                "GET /api/v1/user/8",
                """{"id":8,"displayName":"Ana","username":"Ana","jellyfinUsername":"ana.j","email":"ana@example.com","userType":3}""",
            )
            assertEquals("ana.j", viewModel().awaitReady().draft.fallbackName)
        }

    @Test
    fun `a user with no media-server account falls back to their email`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana","username":"Ana","email":"ana@example.com","userType":2}""")
            assertEquals("ana@example.com", viewModel().awaitReady().draft.fallbackName)
        }

    @Test
    fun `the web client's email rule, where a Jellyfin user may go without, a local user or the owner may not`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            assertFalse(viewModel().awaitReady().draft.emailRequired)

            seerr.serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana","userType":2,"permissions":$ADMIN}""")
            val local = viewModel().awaitReady().draft
            assertTrue(local.emailRequired)
            assertEquals(UserRole.Admin, local.role)
            assertFalse(local.copy(email = "").valid)
        }

    @Test
    fun `the server's own Discover settings come alongside, for the blank choices to name`() =
        runTest {
            seerr.viewer(
                id = 1,
                permissions = ADMIN,
                settings = """{"locale":"fr","discoverRegion":"FR","streamingRegion":"BE","originalLanguage":"fr|en"}""",
            )
            assertEquals(
                ServerDiscoverDefaults(locale = "fr", region = "FR", streamingRegion = "BE", originalLanguage = "fr|en"),
                viewModel().awaitReady().extras.serverDefaults,
            )
        }

    @Test
    fun `a change sends an override's quota and nulls one that is off, then adopts the server's re-read`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(displayName = "Ana B", movieQuotaOverride = false, tvQuotaOverride = true, tvQuotaLimit = 3) }
            seerr.keepRecord("/api/v1/user/8/settings/main", """{"username":"Ana B","tvQuotaLimit":3,"tvQuotaDays":7}""")
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/user/8/settings/main")).jsonObject
            assertEquals("Ana B", sent.getValue("username").jsonPrimitive.content)
            // An explicit null, not an absent key: the server clears a quota only on one (#3132).
            assertEquals(JsonNull, sent["movieQuotaLimit"])
            assertEquals(JsonNull, sent["movieQuotaDays"])
            assertEquals("3", sent.getValue("tvQuotaLimit").jsonPrimitive.content)
            assertEquals("7", sent.getValue("tvQuotaDays").jsonPrimitive.content)
            val ready = vm.awaitReady()
            assertEquals("Ana B", ready.saved.displayName)
            assertTrue(ready.saved.tvQuotaOverride)
            assertFalse(ready.dirty)
        }

    @Test
    fun `an email typed with capitals is kept, as the lowercased one the server stores`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(email = "Ana@Example.com") }
            seerr.serve("POST /api/v1/user/8/settings/main", "{}")
            seerr.serve(
                "GET /api/v1/user/8/settings/main",
                """{"username":"Ana","email":"ana@example.com","discordId":"","locale":"en","region":"GB","originalLanguage":"",
                   "movieQuotaLimit":5,"movieQuotaDays":7,"globalMovieQuotaLimit":10,"globalMovieQuotaDays":7,
                   "globalTvQuotaLimit":0,"globalTvQuotaDays":7,"watchlistSyncMovies":true}""",
            )
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            vm.state.first { it is EditorState.Ready && (it.saveStatus == WriteStatus.Saved || it.saveFailed) }

            assertFalse(vm.awaitReady().saveFailed)
        }

    @Test
    fun `a write the server took is not reported as failed when the re-read after it fails`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.edit { it.copy(displayName = "Ana B") }
            seerr.serve("GET /api/v1/user/8/settings/main", code = 500)
            awaitWritten(vm)

            val ready = vm.awaitReady()
            assertFalse(ready.saveFailed)
            assertEquals("Ana B", ready.saved.displayName)
            assertFalse(ready.dirty)
        }

    /** #1540: a save says whose settings changed, so the user page beside it reads its quota again. */
    @Test
    fun `a save says this user's settings changed`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()
            val heard = backgroundScope.async(start = CoroutineStart.UNDISPATCHED) { settingsChanges.changes.first() }

            vm.edit { it.copy(movieQuotaOverride = true, movieQuotaLimit = 10) }
            awaitWritten(vm)

            assertEquals(8, heard.await())
        }

    @Test
    fun `the Jellyseerr lineage's split regions read and write, and the Discord ID this page hides survives the save`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            seerr.keepRecord(
                "/api/v1/user/8/settings/main",
                """{"username":"Ana","discoverRegion":"GB","streamingRegion":"IE","locale":"en","discordId":"1234"}""",
            )
            val vm = viewModel()
            val draft = vm.awaitReady().draft
            assertEquals("GB", draft.region)
            assertEquals("IE", draft.streamingRegion)

            vm.edit { it.copy(region = "US", streamingRegion = "all") }
            awaitWritten(vm)

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/user/8/settings/main")).jsonObject
            assertEquals("US", sent.getValue("discoverRegion").jsonPrimitive.content)
            assertEquals("US", sent.getValue("region").jsonPrimitive.content)
            assertEquals("all", sent.getValue("streamingRegion").jsonPrimitive.content)
            assertEquals("1234", sent.getValue("discordId").jsonPrimitive.content)
        }

    @Test
    fun `Overseerr has no streaming region, so the page shows none and sends none`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "1.33.2", settings = "{}")
            val vm = viewModel()
            assertNull(vm.awaitReady().draft.streamingRegion)

            vm.edit { it.copy(displayName = "Ana B") }
            awaitWritten(vm)
            assertNull(Json.parseToJsonElement(seerr.body("POST", "/api/v1/user/8/settings/main")).jsonObject["streamingRegion"])
        }

    /** Jellyseerr split its one region in two at 2.2, not at its first release (#1012). */
    @Test
    fun `Jellyseerr before 2_2 has one region too, so the page shows no streaming region`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN, version = "2.1.0")

            assertNull(viewModel().awaitReady().draft.streamingRegion)
        }

    @Test
    fun `a required email cleared is never written`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            // A local account, whose email the web client requires; the fixture's Jellyfin account may go without one.
            seerr.serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana","permissions":$REQUEST,"userType":2}""")
            val vm = viewModel()
            assertTrue(vm.awaitReady().draft.emailRequired)

            vm.edit { it.copy(email = "") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            runCurrent()

            // A write goes out on OkHttp's threads, so a count taken at once can miss one on its way (#986).
            assertFalse(seerr.awaitCountHoldingTime("POST", "/api/v1/user/8/settings/main", moreThan = 0))
        }

    /** The server keeps an address it has for a blank, so even an account that may go without one cannot clear it (#1020). */
    @Test
    fun `a saved email cannot be cleared, even where the account may go without one`() =
        runTest {
            seerr.viewer(id = 1, permissions = ADMIN)
            val vm = viewModel()
            assertFalse(vm.awaitReady().draft.emailRequired)

            vm.edit { it.copy(email = "") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)

            val draft = vm.awaitReady().draft
            assertEquals("", draft.email)
            assertFalse(draft.valid)
            assertEquals(0, seerr.count("POST", "/api/v1/user/8/settings/main"))
        }
}
