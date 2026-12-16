package com.cooper.binge.companion.seerr.ui.settings.server

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.cooper.binge.companion.seerr.ui.Choice
import com.cooper.binge.companion.seerr.ui.settings.ServiceType
import com.cooper.binge.companion.seerr.ui.users.settings.ADMIN
import com.cooper.binge.companion.seerr.ui.users.settings.PageEvent
import com.cooper.binge.companion.seerr.ui.users.settings.ScriptedSeerr
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.afterProcessDeath
import com.cooper.binge.companion.seerr.util.awaitEvent
import com.cooper.homelab.core.presentation.editor.SAVE_AS_MADE_DELAY_MILLIS
import com.cooper.homelab.core.telemetry.NoOpCrashBreadcrumbs
import com.cooper.homelab.core.testing.RecordingAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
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
import java.util.Locale

private const val RADARR =
    """[{"id":1,"name":"Movies","hostname":"radarr.local","port":7878,"apiKey":"r-key","activeProfileId":4,"activeDirectory":"/movies"},
        {"id":2,"name":"Movies 4K","hostname":"radarr4k.local","port":7879,"apiKey":"r4-key","activeProfileId":6,"activeDirectory":"/movies-4k","is4k":true}]"""

private const val RULES =
    """[{"id":11,"radarrServiceId":2,"sonarrServiceId":null,"users":"3,5","genre":"28,12","language":"en|fr","keywords":null,
         "profileId":6,"rootFolder":"/movies-4k","tags":"1,2"}]"""

private const val TEST_RESULT =
    """{"profiles":[{"id":4,"name":"HD-1080p"},{"id":6,"name":"Ultra-HD"}],"rootFolders":[{"id":1,"path":"/movies"},{"id":2,"path":"/movies-4k"}],
        "tags":[{"id":1,"label":"binge"},{"id":2,"label":"kids"}]}"""

/** A Sonarr instance, and its choices, which differ from every Radarr one's (#1021). */
private const val SONARR =
    """[{"id":7,"name":"Shows","hostname":"sonarr.local","port":8989,"apiKey":"s-key","activeProfileId":9,"activeDirectory":"/tv"}]"""

private const val SONARR_TEST_RESULT =
    """{"profiles":[{"id":9,"name":"Any"}],"rootFolders":[{"id":5,"path":"/tv"}],"tags":[]}"""

/** Long enough for a second pick to land while the first instance's test is still out. */
private const val SLOW_TEST_MILLIS = 400L

private const val USERS = """{"results":[{"id":3,"displayName":"Ann"},{"id":5,"username":"bob"}]}"""

/** Either rule view model, a new rule's or an existing one's, as the tests drive them. */
private class RulePage(
    private val editing: OverrideRuleEditing,
    val events: Flow<PageEvent>,
    val uiState: Flow<PageState<OverrideRuleForm, OverrideRuleExtras>>,
    private val onEdit: ((OverrideRuleForm) -> OverrideRuleForm) -> Unit,
    private val onSave: () -> Unit,
    private val onDelete: () -> Unit = {},
) {
    fun edit(transform: (OverrideRuleForm) -> OverrideRuleForm) = onEdit(transform)

    fun save() = onSave()

    fun delete() = onDelete()

    fun selectInstance(instance: DvrSummary) = editing.selectInstance(instance)

    fun toggleUser(id: Int) = editing.toggleUser(id)

    fun toggleTag(id: Int) = editing.toggleTag(id)

    fun toggleGenre(id: Int) = editing.toggleGenre(id)

    fun toggleKeyword(id: Int) = editing.toggleKeyword(id)

    fun selectLanguages(codes: String) = editing.selectLanguages(codes)

    fun loadKeywordNames(ids: List<Int>) = editing.loadKeywordNames(ids)
}

class OverrideRuleViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val seerr = ScriptedSeerr(folder)
    private val viewModels = ViewModelStore()
    private val analytics = RecordingAnalytics()

    @Before
    fun setUp() {
        seerr.start()
        seerr.viewer(id = 1, permissions = ADMIN)
        seerr.serve("GET /api/v1/settings/radarr", RADARR)
        seerr.serve("GET /api/v1/settings/sonarr", "[]")
        seerr.serve("POST /api/v1/settings/radarr/test", TEST_RESULT)
        seerr.serve("GET /api/v1/overrideRule", RULES)
        seerr.serve("GET /api/v1/user", USERS)
        // An existing rule saves as it changes (#930): the server answers with what it was sent, under the rule's id. A save
        // left unanswered would be refused and put the saved rule back (#1475), under the edits a test is checking.
        seerr.serveFrom("PUT /api/v1/overrideRule/11") { request ->
            val sent =
                request.body
                    ?.utf8()
                    .orEmpty()
                    .removePrefix("{")
            if (sent.startsWith("}")) """{"id":11}""" else """{"id":11,$sent"""
        }
    }

    @After
    fun tearDown() {
        viewModels.clear()
        seerr.close()
    }

    private suspend fun TestScope.viewModel(
        id: Int?,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): RulePage {
        val connection = seerr.connection(this)
        val catalog = ServerListCatalog(connection)
        val page =
            if (id == null) {
                NewOverrideRuleViewModel(
                    connection,
                    catalog,
                    mainDispatcherRule.dispatcher,
                    savedState,
                    analytics,
                    NoOpCrashBreadcrumbs,
                ).let { vm ->
                    viewModels.put(vm.hashCode().toString(), vm)
                    RulePage(vm.editing, vm.events, vm.state.map { it.toPage() }, vm::edit, vm::save, vm::delete)
                }
            } else {
                EditOverrideRuleViewModel(connection, catalog, mainDispatcherRule.dispatcher, id, backgroundScope, analytics).let { vm ->
                    viewModels.put(vm.hashCode().toString(), vm)
                    RulePage(vm.editing, vm.events, vm.state.map { it.toPage() }, vm::edit, vm::save, vm::delete)
                }
            }
        backgroundScope.launch { page.uiState.collect {} }
        return page
    }

    private suspend fun RulePage.awaitReady(
        where: (PageState.Ready<OverrideRuleForm, OverrideRuleExtras>) -> Boolean = { true },
    ): PageState.Ready<OverrideRuleForm, OverrideRuleExtras> =
        uiState.first { it is PageState.Ready && !it.saving && where(it) } as PageState.Ready<OverrideRuleForm, OverrideRuleExtras>

    @Test
    fun `an existing rule decodes its conditions and loads its instance's choices with the stored key`() =
        runTest {
            val vm = viewModel(id = 11)
            val draft = vm.awaitReady().draft
            assertEquals(ServiceType.Radarr, draft.serviceType)
            assertEquals(2, draft.serviceId)
            assertEquals(setOf(3, 5), draft.userIds)
            assertEquals("28,12", draft.genres)
            assertEquals("en, fr", draft.languages)
            assertEquals("", draft.keywords)
            assertEquals(6, draft.profileId)
            assertEquals(setOf(1, 2), draft.tagIds)

            val extras = vm.awaitReady { it.extras.choices != null && !it.extras.loadingChoices }.extras
            assertEquals(listOf("Movies", "Movies 4K"), extras.instances.map { it.name })
            assertEquals(listOf("Ann", "bob"), extras.users.map { it.label })
            assertEquals(
                "r4-key",
                Json
                    .parseToJsonElement(
                        seerr.body("POST", "/api/v1/settings/radarr/test"),
                    ).jsonObject
                    .getValue("apiKey")
                    .jsonPrimitive.content,
            )
        }

    @Test
    fun `the user picker masks an email-named user and falls back to the id for a blank one`() =
        runTest {
            seerr.serve(
                "GET /api/v1/user",
                """{"results":[{"id":3,"displayName":"","email":"ann@example.com"},{"id":5,"displayName":" ","username":""}]}""",
            )
            val vm = viewModel(id = 11)
            val extras = vm.awaitReady { it.extras.users.isNotEmpty() }.extras
            assertEquals(listOf("ann", "5"), extras.users.map { it.label })
        }

    @Test
    fun `an instance's kind decides which genres are read, named in the device's language`() =
        runTest {
            seerr.serve("GET /api/v1/genres/movie", """[{"id":28,"name":"Action"},{"id":12,"name":"Adventure"}]""")
            seerr.serve("GET /api/v1/genres/tv", """[{"id":10759,"name":"Action & Adventure"}]""")
            seerr.serve(
                "GET /api/v1/settings/sonarr",
                """[{"id":7,"name":"Shows","hostname":"sonarr.local","port":8989,"apiKey":"s-key"}]""",
            )

            val vm = viewModel(id = 11)
            val movie = vm.awaitReady { it.extras.genres is GenreChoices.Ready }.extras.genres as GenreChoices.Ready
            assertEquals(listOf("Action", "Adventure"), movie.genres.map { it.label })
            assertEquals(
                Locale.getDefault().toLanguageTag(),
                seerr.received
                    .first { it.url.encodedPath == "/api/v1/genres/movie" }
                    .url
                    .queryParameter("language"),
            )

            vm.selectInstance(
                vm
                    .awaitReady()
                    .extras.instances
                    .first { it.type == ServiceType.Sonarr },
            )
            val tv = vm.awaitReady { (it.extras.genres as? GenreChoices.Ready)?.genres?.size == 1 }.extras.genres as GenreChoices.Ready
            assertEquals("Action & Adventure", tv.genres.single().label)
        }

    @Test
    fun `a server that cannot send the genres leaves the condition typed`() =
        runTest {
            seerr.serve("GET /api/v1/genres/movie", "{}", code = 500)

            val vm = viewModel(id = 11)

            assertEquals(GenreChoices.Failed, vm.awaitReady { it.extras.genres != GenreChoices.Loading }.extras.genres)
            assertEquals("28,12", vm.awaitReady().draft.genres)
        }

    @Test
    fun `genres, languages and keywords are picked into the draft as the rule keeps them`() =
        runTest {
            seerr.serve("GET /api/v1/keyword/9951", """{"id":9951,"name":"kaiju"}""")
            val vm = viewModel(id = 11)
            vm.awaitReady()

            vm.toggleGenre(16)
            vm.toggleGenre(28)
            assertEquals("12,16", vm.awaitReady().draft.genres)

            vm.selectLanguages("ja|es")
            assertEquals("ja, es", vm.awaitReady().draft.languages)

            vm.toggleKeyword(9951)
            // The page names what it shows, as its row does through keywordSettingItem.
            vm.loadKeywordNames(
                vm
                    .awaitReady()
                    .draft.keywords
                    .tagIds(),
            )
            val ready =
                vm.awaitReady {
                    it.extras.keywords.names
                        .isNotEmpty()
                }
            assertEquals("9951", ready.draft.keywords)
            assertEquals("kaiju", ready.extras.keywords.names[9951])

            assertEquals("ja|es", ready.draft.toDto().language)
        }

    @Test
    fun `a saved genre the list lacks is still offered, so Done keeps it`() {
        val listed = listOf(Choice(28, "Action"), Choice(12, "Adventure"))

        assertEquals(listOf("99", "Action", "Adventure"), genreChecklist(listed, setOf(28, 99)).map { it.label })
        assertEquals(listOf("Action", "Adventure"), genreChecklist(listed, emptySet()).map { it.label })
    }

    @Test
    fun `a new rule cannot be saved without an instance, and picking one clears the overrides`() =
        runTest {
            val vm = viewModel(id = null)
            val ready = vm.awaitReady()
            assertFalse(ready.draft.valid)
            assertNull(ready.extras.choices)

            vm.selectInstance(vm.awaitReady { it.extras.instances.isNotEmpty() }.extras.instances[0])
            val draft = vm.awaitReady().draft
            assertEquals(1, draft.serviceId)
            assertNull(draft.profileId)
            assertEquals(
                listOf("HD-1080p", "Ultra-HD"),
                vm
                    .awaitReady { it.extras.choices != null }
                    .extras.choices
                    ?.profiles
                    ?.map { it.label },
            )
        }

    @Test
    fun `a rule on an instance is not saved until it has a condition and an override`() =
        runTest {
            val vm = viewModel(id = null)
            vm.awaitReady()
            vm.selectInstance(vm.awaitReady { it.extras.instances.isNotEmpty() }.extras.instances[0])
            vm.awaitReady { it.extras.choices != null }
            vm.save()
            vm.toggleUser(3)
            vm.save()
            assertFalse(vm.awaitReady().draft.valid)
            assertEquals(0, seerr.count("POST", "/api/v1/overrideRule"))

            vm.toggleTag(2)
            assertTrue(vm.awaitReady().draft.valid)
        }

    @Test
    fun `saving encodes users and tags with commas, languages with pipes, and leaves empty conditions out`() =
        runTest {
            seerr.serve("POST /api/v1/overrideRule", """{"id":12,"radarrServiceId":1,"users":"3","language":"en|de","tags":"2"}""")
            val vm = viewModel(id = null)
            vm.awaitReady()
            vm.selectInstance(vm.awaitReady { it.extras.instances.isNotEmpty() }.extras.instances[0])
            vm.awaitReady { it.extras.choices != null }
            vm.toggleUser(3)
            vm.toggleTag(2)
            vm.edit { it.copy(languages = "en, de", genres = " ", keywords = "abc") }
            val saved = awaitEvent(vm.events)
            vm.save()
            assertEquals(PageEvent.Committed, saved.await())

            val sent = Json.parseToJsonElement(seerr.body("POST", "/api/v1/overrideRule")).jsonObject
            assertEquals("1", sent.getValue("radarrServiceId").jsonPrimitive.content)
            assertNull(sent["sonarrServiceId"])
            assertEquals("3", sent.getValue("users").jsonPrimitive.content)
            assertEquals("en|de", sent.getValue("language").jsonPrimitive.content)
            assertEquals("2", sent.getValue("tags").jsonPrimitive.content)
            assertNull(sent["genre"])
            assertNull(sent["keywords"])
            assertEquals(12, vm.awaitReady().saved.id)
            assertEquals(listOf("override_rule_changed" to mapOf("action" to "created")), analytics.events)
        }

    /** A slow answer for the instance picked first must not land under the one picked after it (#1021). */
    @Test
    fun `picking a second instance while the first one's choices load keeps the second one's choices`() =
        runTest {
            seerr.serve("GET /api/v1/settings/sonarr", SONARR)
            seerr.serve("POST /api/v1/settings/sonarr/test", SONARR_TEST_RESULT)
            seerr.serveFrom("POST /api/v1/settings/radarr/test", delayMillis = SLOW_TEST_MILLIS) { TEST_RESULT }
            val vm = viewModel(null)
            val instances = vm.awaitReady { it.extras.instances.isNotEmpty() }.extras.instances

            vm.selectInstance(instances.first { it.type == ServiceType.Radarr })
            seerr.awaitCount("POST", "/api/v1/settings/radarr/test", moreThan = 0)
            vm.selectInstance(instances.first { it.type == ServiceType.Sonarr })
            vm.awaitReady { it.extras.choices != null }
            // Real time, since the slow answer comes back on OkHttp's own threads.
            withContext(Dispatchers.IO) { delay(SLOW_TEST_MILLIS * 2) }

            val ready = vm.awaitReady()
            assertEquals(7, ready.draft.serviceId)
            assertEquals(listOf("/tv"), ready.extras.choices?.rootFolders)
        }

    @Test
    fun `deleting a rule removes it and reports the page done`() =
        runTest {
            seerr.serve("DELETE /api/v1/overrideRule/11")
            val vm = viewModel(id = 11)
            vm.awaitReady()
            val deleted = awaitEvent(vm.events)
            vm.delete()
            assertEquals(PageEvent.Deleted, deleted.await())
            assertEquals(listOf("override_rule_changed" to mapOf("action" to "deleted")), analytics.events)
        }

    @Test
    fun `deleting a just-created rule uses the id the server just assigned, not the still-null constructor id`() =
        runTest {
            seerr.serve("POST /api/v1/overrideRule", """{"id":12,"radarrServiceId":1}""")
            seerr.serve("DELETE /api/v1/overrideRule/12")
            val vm = viewModel(id = null)
            vm.awaitReady()
            vm.selectInstance(vm.awaitReady { it.extras.instances.isNotEmpty() }.extras.instances[0])
            vm.awaitReady { it.extras.choices != null }
            vm.toggleUser(3)
            vm.toggleTag(2)
            val saved = awaitEvent(vm.events)
            vm.save()
            assertEquals(PageEvent.Committed, saved.await())
            assertEquals(12, vm.awaitReady().saved.id)

            val deleted = awaitEvent(vm.events)
            vm.delete()
            assertEquals(PageEvent.Deleted, deleted.await())
            assertEquals(1, seerr.count("DELETE", "/api/v1/overrideRule/12"))
        }

    /** A rule created on this page has no id to read again, so a failed delete leaves it as it is (#930). */
    @Test
    fun `a failed delete of a just-created rule keeps the rule on the page`() =
        runTest {
            seerr.serve("POST /api/v1/overrideRule", """{"id":12,"radarrServiceId":1,"users":"3"}""")
            seerr.serve("DELETE /api/v1/overrideRule/12", """{"message":"nope"}""", code = 500)
            val vm = viewModel(id = null)
            vm.awaitReady()
            vm.selectInstance(vm.awaitReady { it.extras.instances.isNotEmpty() }.extras.instances[0])
            vm.awaitReady { it.extras.choices != null }
            vm.toggleUser(3)
            vm.toggleTag(2)
            val saved = awaitEvent(vm.events)
            vm.save()
            assertEquals(PageEvent.Committed, saved.await())
            val created = vm.awaitReady { it.saved.id == 12 }

            val failed = awaitEvent(vm.events)
            vm.delete()
            assertTrue(failed.await() is PageEvent.Failed)
            val after = vm.awaitReady()
            assertEquals(created.draft, after.draft)
            assertEquals(12, after.draft.id)
            assertEquals(setOf(3), after.draft.userIds)
        }

    /** An existing rule saves as it changes (#930): the saved rule with the change in it, after the delay, with no Save. */
    @Test
    fun `an existing rule writes a change as made, and keeps it through a failed write until a retry sends it`() =
        runTest {
            seerr.serve("PUT /api/v1/overrideRule/11", """{"message":"nope"}""", code = 500)
            val vm = viewModel(id = 11)
            vm.awaitReady { it.extras.choices != null }

            vm.toggleUser(5)
            runCurrent()
            assertEquals("nothing is written before the delay", 0, seerr.count("PUT", "/api/v1/overrideRule/11"))
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            val failed = vm.awaitReady { it.saveFailed }
            assertEquals(setOf(3), failed.draft.userIds)
            assertTrue(failed.dirty)

            seerr.serve(
                "PUT /api/v1/overrideRule/11",
                RULES
                    .trim()
                    .removePrefix("[")
                    .removeSuffix("]")
                    .replace("\"users\":\"3,5\"", "\"users\":\"3\""),
            )
            vm.save()
            val saved = vm.awaitReady { !it.saveFailed && !it.dirty }
            assertEquals(setOf(3), saved.saved.userIds)
            val sent = Json.parseToJsonElement(seerr.body("PUT", "/api/v1/overrideRule/11")).jsonObject
            assertEquals("3", sent.getValue("users").jsonPrimitive.content)
            assertEquals("en|fr", sent.getValue("language").jsonPrimitive.content)
            assertEquals("1,2", sent.getValue("tags").jsonPrimitive.content)
        }

    @Test
    fun `a failed delete after a failed write shows the rule as the server holds it`() =
        runTest {
            seerr.serve("PUT /api/v1/overrideRule/11", """{"message":"nope"}""", code = 500)
            seerr.serve("DELETE /api/v1/overrideRule/11", """{"message":"nope"}""", code = 500)
            val vm = viewModel(id = 11)
            vm.awaitReady { it.extras.choices != null }
            vm.toggleUser(5)
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            vm.awaitReady { it.saveFailed }

            // The failed write above left its own event waiting, so the one wanted is the delete's.
            val failed = awaitEvent(vm.events) { it is PageEvent.Failed }
            vm.delete()
            assertTrue(failed.await() is PageEvent.Failed)
            val reread = vm.awaitReady { !it.saveFailed && !it.dirty }
            assertEquals(reread.saved.userIds, reread.draft.userIds)
            assertEquals(setOf(3, 5), reread.draft.userIds)
        }

    /** `PUT overrideRule/:id` assigns every field from the body and skips an absent key, so a cleared one must be an explicit null. */
    @Test
    fun `an update that clears a condition sends the key as null, and a create still leaves it out`() =
        runTest {
            val vm = viewModel(id = 11)
            vm.awaitReady { it.extras.choices != null }

            vm.edit { it.copy(userIds = emptySet()) }
            vm.save()
            vm.awaitReady { !it.saveFailed && !it.dirty }

            val sent = Json.parseToJsonElement(seerr.body("PUT", "/api/v1/overrideRule/11")).jsonObject
            assertEquals(JsonNull, sent["users"])
            assertEquals(JsonNull, sent["sonarrServiceId"])
            assertEquals("en|fr", sent.getValue("language").jsonPrimitive.content)
            assertNull(sent["id"])
        }

    @Test
    fun `a rule's languages typed loosely are saved as the server stores them`() =
        runTest {
            val vm = viewModel(id = 11)
            vm.awaitReady { it.extras.choices != null }

            vm.edit { it.copy(languages = " de,fr ") }
            vm.save()

            assertFalse(vm.awaitReady { !it.dirty }.saveFailed)
        }

    @Test
    fun `a rule the server answered unchanged is a save it did not keep`() =
        runTest {
            seerr.serve("PUT /api/v1/overrideRule/11", RULES.trim().removePrefix("[").removeSuffix("]"))
            val vm = viewModel(id = 11)
            vm.awaitReady { it.extras.choices != null }

            vm.edit { it.copy(genres = "28") }
            vm.save()

            assertTrue(vm.awaitReady { it.saveFailed }.dirty)
        }

    @Test
    fun `an existing rule left without a condition is not written`() =
        runTest {
            seerr.serve("PUT /api/v1/overrideRule/11", RULES.trim().removePrefix("[").removeSuffix("]"))
            val vm = viewModel(id = 11)
            vm.awaitReady { it.extras.choices != null }

            vm.edit { it.copy(userIds = emptySet(), genres = "", languages = "", keywords = "") }
            advanceTimeBy(SAVE_AS_MADE_DELAY_MILLIS + 1)
            runCurrent()

            assertEquals(0, seerr.count("PUT", "/api/v1/overrideRule/11"))
        }

    @Test
    fun `a new rule's unsaved draft survives the process being killed`() =
        runTest {
            val savedState = SavedStateHandle()
            val vm = viewModel(id = null, savedState = savedState)
            vm.awaitReady()
            vm.edit { it.copy(genres = "28", languages = "de") }
            vm.awaitReady()

            val back = viewModel(id = null, savedState = savedState.afterProcessDeath()).awaitReady()

            assertEquals("de", back.draft.languages)
            assertEquals("28", back.draft.genres)
            assertTrue(back.dirty)
        }
}
