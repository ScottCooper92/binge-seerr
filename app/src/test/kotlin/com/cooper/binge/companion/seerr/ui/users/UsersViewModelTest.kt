package com.cooper.binge.companion.seerr.ui.users

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import androidx.paging.testing.asSnapshot
import com.cooper.binge.companion.seerr.auth.LegacyCredentialStore
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.data.FakeUserStore
import com.cooper.binge.companion.seerr.seerr.ManageablePermission
import com.cooper.binge.companion.seerr.seerr.PERMISSION_MANAGE_USERS
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.util.FakeRequest
import com.cooper.binge.companion.seerr.util.FakeResponse
import com.cooper.binge.companion.seerr.util.FakeSeerrServer
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.PlainCipher
import com.cooper.binge.companion.seerr.util.awaitEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

private const val ADMIN = 2
private const val HTTP_OK = 200
private const val HTTP_NOT_FOUND = 404
private val USER_PATH = Regex("/api/v1/user/(\\d+)")
private const val HTTP_SERVER_ERROR = 500

/** A real bit the editor does not manage (`VOTE`, which no editor offers), to prove a save preserves it. */
private const val UNMANAGED_VOTE_BIT = 1 shl 6

/** Ana's permissions as the server already has them: two managed bits plus one the editor never shows. */
private val ANA_INITIAL =
    ManageablePermission.Request.bit or ManageablePermission.ManageIssues.bit or UNMANAGED_VOTE_BIT

/** The browser over an in-memory connection into a path-scripted Seerr, paging through the fake cache. */
class UsersViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val seerr = FakeSeerrServer()
    private val received = CopyOnWriteArrayList<FakeRequest>()
    private val viewModels = ViewModelStore()
    private val cache = FakeUserStore()

    /** The viewer's permissions as the server currently has them; a test can change them mid-run. */
    private val viewerPermissions = AtomicInteger(ADMIN)

    /** What `auth/me` answers once connected; anything but 200 fails the ViewModel's own read. */
    private val authStatus = AtomicInteger(HTTP_OK)

    @Before
    fun setUp() {
        seerr.dispatcher = { request ->
            received += request
            when (request.method + " " + request.url.encodedPath) {
                "GET /api/v1/auth/me" ->
                    if (authStatus.get() == HTTP_OK) {
                        json("""{"id":7,"displayName":"Scott","permissions":${viewerPermissions.get()}}""")
                    } else {
                        FakeResponse(code = authStatus.get())
                    }
                "GET /api/v1/status" -> json("""{"version":"3.1.0"}""")
                "GET /api/v1/settings/public" -> json("""{"mediaServerType":2}""")
                "GET /api/v1/user" ->
                    json(
                        """{"pageInfo":{"pages":1,"results":2},"results":[
                           {"id":7,"displayName":"Scott","permissions":2,"userType":3,"requestCount":12},
                           {"id":8,"displayName":"Ana","email":"ana@example.com","permissions":$ANA_INITIAL,"userType":3,"requestCount":3}]}""",
                    )
                "PUT /api/v1/user" -> json("[]")
                else -> FakeResponse(code = 404)
            }
        }
    }

    @After
    fun tearDown() {
        viewModels.clear()
        seerr.awaitIdle()
    }

    /** [authAfterConnect] is what `auth/me` answers once the `connect()` probe has passed. */
    private suspend fun TestScope.viewModel(authAfterConnect: Int = HTTP_OK): UsersViewModel {
        val connection =
            SeerrConnection(
                store =
                    LegacyCredentialStore(
                        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("u.preferences_pb") },
                        PlainCipher,
                        UnconfinedTestDispatcher(testScheduler),
                    ),
                apis = SeerrApiFactory(logRequests = false, testTransport = seerr::interceptor, testDispatcher = seerr::newDispatcher),
            )
        connection.connect(seerr.url("/"), SeerrAuth.ApiKey("k3y")).getOrThrow()
        authStatus.set(authAfterConnect)
        serveUsersFromList()
        val vm = UsersViewModel(connection, cache, mainDispatcherRule.dispatcher)
        viewModels.put("users", vm)
        backgroundScope.launch { vm.uiState.collect {} }
        return vm
    }

    /**
     * Answers `GET user/{id}` with the user of that id from whatever list the test's dispatcher serves, as the server does,
     * unless the test routes that path itself (the server's answer then differs from the list's).
     */
    private fun serveUsersFromList() {
        val inner = checkNotNull(seerr.dispatcher)
        seerr.dispatcher = { request ->
            val own = inner(request)
            val id =
                USER_PATH
                    .matchEntire(request.url.encodedPath)
                    ?.groupValues
                    ?.get(1)
                    ?.toInt()
            if (request.method == "GET" && id != null && own.code == HTTP_NOT_FOUND) userFromList(inner, request, id) ?: own else own
        }
    }

    private fun userFromList(
        inner: (FakeRequest) -> FakeResponse,
        request: FakeRequest,
        id: Int,
    ): FakeResponse? {
        val listUrl =
            request.url
                .newBuilder()
                .encodedPath("/api/v1/user")
                .build()
        val list = inner(request.copy(url = listUrl))
        val rows =
            Json
                .parseToJsonElement(list.body)
                .jsonObject
                .getValue("results")
                .jsonArray
        val row =
            rows.firstOrNull {
                it.jsonObject
                    .getValue("id")
                    .jsonPrimitive.int == id
            }
        return row?.let { json(it.toString()) }
    }

    private suspend fun UsersViewModel.awaitReady(match: (UsersUiState.Ready) -> Boolean = { true }): UsersUiState.Ready =
        uiState.first { it is UsersUiState.Ready && match(it) } as UsersUiState.Ready

    /** The import lists live under `/settings`, which needs ADMIN; a manager may still add an account (#1009). */
    @Test
    fun `importing is offered to an admin only, and adding to any manager`() =
        runTest {
            viewerPermissions.set(PERMISSION_MANAGE_USERS)
            val vm = viewModel()
            val manager = vm.awaitReady { it.canAdmit }
            assertNull(manager.importSource)

            viewerPermissions.set(ADMIN)
            vm.setScreenVisible(true)
            assertEquals(UserOrigin.Jellyfin, vm.awaitReady { it.importSource != null }.importSource)
        }

    /** Not a list whose viewer may add no one, which hides the add action without a word (#1073). */
    @Test
    fun `a failed auth me is an error the screen can show, and retry recovers from it`() =
        runTest {
            val seen = CopyOnWriteArrayList<UsersUiState>()
            val vm = viewModel(authAfterConnect = HTTP_SERVER_ERROR)
            backgroundScope.launch { vm.uiState.collect { seen += it } }

            assertEquals(UsersUiState.Error(SeerrError.Server), vm.uiState.first { it is UsersUiState.Error })
            assertTrue(seen.none { it is UsersUiState.Ready })

            authStatus.set(HTTP_OK)
            vm.retry()

            assertTrue(vm.awaitReady().canAdmit)
        }

    @Test
    fun `becoming visible re-reads the scope, so a permission revoked on the server lands`() =
        runTest {
            val vm = viewModel()
            assertTrue(vm.awaitReady { it.canAdmit }.canAdmit)

            // Revoked in the web client while this screen was elsewhere.
            viewerPermissions.set(0)
            vm.setScreenVisible(true)

            assertFalse(vm.awaitReady { !it.canAdmit }.canAdmit)
        }

    @Test
    fun `the list reads through the cache in the chosen order, and the jellyseerr lineage offers the blocklist toggles`() =
        runTest {
            val vm = viewModel()
            val ready = vm.awaitReady { ManageablePermission.ViewBlocklist in it.offered }
            assertTrue(ManageablePermission.ViewBlocklist in ready.offered)

            val rows = vm.users.asSnapshot()

            assertEquals(listOf("Scott", "Ana"), rows.map { it.name })
            assertTrue(rows.first().isAdmin)
            assertFalse(rows.last().isAdmin)
            assertEquals(UserOrigin.Jellyfin, rows.last().origin)
            assertEquals("created", received.first { it.url.encodedPath == "/api/v1/user" }.url.queryParameter("sort"))

            vm.setSort(UserSort.Requests)
            vm.awaitReady { it.sort == UserSort.Requests }
            vm.users.asSnapshot()
            assertTrue(received.any { it.url.encodedPath == "/api/v1/user" && it.url.queryParameter("sort") == "requests" })
        }

    @Test
    fun `a bulk edit seeds from the selection's current permissions and preserves what it does not manage`() =
        runTest {
            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()

            vm.toggleSelected(8)
            vm.toggleSelected(7)
            vm.toggleSelected(7)
            assertEquals(setOf(8), vm.awaitReady { it.selection == setOf(8) }.selection)
            vm.startBulkEdit()
            assertEquals(
                setOf(ManageablePermission.Request, ManageablePermission.ManageIssues),
                vm.awaitReady { it.edit?.selected?.isNotEmpty() == true }.edit?.selected,
            )

            // Ticking only the one new permission must not drop Request/ManageIssues, which the sheet
            // already showed as granted, nor the 4K-movie bit the editor never shows at all.
            vm.togglePermission(ManageablePermission.CreateIssues)
            assertEquals(
                setOf(ManageablePermission.Request, ManageablePermission.ManageIssues, ManageablePermission.CreateIssues),
                vm.awaitReady { it.edit?.selected?.size == 3 }.edit?.selected,
            )

            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(1), permissionsSaved.await())
            val put = received.single { it.method == "PUT" }.body
            val expected = ANA_INITIAL or ManageablePermission.CreateIssues.bit
            assertTrue(put, put.contains("\"ids\":[8]"))
            assertTrue(put, put.contains("\"permissions\":$expected"))
            val settled = vm.awaitReady { it.edit == null }
            assertTrue(settled.selection.isEmpty())
            assertNull(settled.edit)
            assertEquals(expected, cache.rows.first { it.id == 8 }.permissions)
            assertEquals(ADMIN, cache.rows.first { it.id == 7 }.permissions)
        }

    /** The server's own bitmask for user 8, served at `user/8` while the cache is empty or says something else. */
    private fun serveAnaOnServer(permissions: Int) {
        val inner = checkNotNull(seerr.dispatcher)
        seerr.dispatcher = { request ->
            if (request.method == "GET" && request.url.encodedPath == "/api/v1/user/8") {
                received += request
                json("""{"id":8,"displayName":"Ana","permissions":$permissions,"userType":3}""")
            } else {
                inner(request)
            }
        }
    }

    private fun anaRow(
        listKey: String,
        permissions: Int,
    ) = com.cooper.binge.companion.seerr.data.UserEntity(
        listKey = listKey,
        id = 8,
        name = "Ana",
        email = null,
        handle = null,
        avatarUrl = null,
        origin = "JELLYFIN",
        permissions = permissions,
        requestCount = 0,
        createdAtMillis = null,
        orderIndex = 0,
    )

    @Test
    fun `a selected user who is no longer cached keeps the rest of their permissions from the server`() =
        runTest {
            serveAnaOnServer(ANA_INITIAL)
            val vm = viewModel()
            vm.awaitReady()

            vm.toggleSelected(8)
            vm.awaitReady { it.selection == setOf(8) }
            vm.startBulkEdit()
            vm.awaitReady { it.edit?.saving == false }
            vm.togglePermission(ManageablePermission.CreateIssues)
            vm.awaitReady { it.edit?.selected?.contains(ManageablePermission.CreateIssues) == true }

            val saved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(1), saved.await())
            val put = received.single { it.method == "PUT" }.body
            assertTrue(put, put.contains("\"permissions\":${ANA_INITIAL or ManageablePermission.CreateIssues.bit}"))
        }

    @Test
    fun `an older sort's stale copy does not re-grant a permission the server has revoked`() =
        runTest {
            val request = ManageablePermission.Request.bit
            val onServer = ManageablePermission.ManageIssues.bit
            serveAnaOnServer(onServer)
            cache.append("created", listOf(anaRow("created", onServer)), null)
            cache.append("requests", listOf(anaRow("requests", onServer or request)), null)
            val vm = viewModel()
            vm.awaitReady()

            vm.toggleSelected(8)
            vm.awaitReady { it.selection == setOf(8) }
            vm.startBulkEdit()
            vm.awaitReady { it.edit?.saving == false }
            vm.togglePermission(ManageablePermission.CreateIssues)
            vm.awaitReady { it.edit?.selected?.contains(ManageablePermission.CreateIssues) == true }

            val saved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(1), saved.await())
            val put = received.single { it.method == "PUT" }.body
            assertTrue(put, put.contains("\"permissions\":${onServer or ManageablePermission.CreateIssues.bit}"))
        }

    @Test
    fun `a bulk edit across users never carries one user's unmanaged bit onto another`() =
        runTest {
            // Ida (10) and Jo (11) already agree on every *managed* bit the editor shows (Request,
            // ManageIssues), so seeding the sheet from their union introduces nothing extra to
            // propagate. Jo alone has the unmanaged vote bit. A shared, OR-folded baseline would
            // leak that bit onto Ida's write even though Ida never had it and the editor never showed it.
            val sharedManaged = ManageablePermission.Request.bit or ManageablePermission.ManageIssues.bit
            seerr.dispatcher = { request ->
                received += request
                when (request.method + " " + request.url.encodedPath) {
                    "GET /api/v1/auth/me" -> json("""{"id":1,"displayName":"Admin","permissions":$ADMIN}""")
                    "GET /api/v1/status" -> json("""{"version":"3.1.0"}""")
                    "GET /api/v1/settings/public" -> json("""{"mediaServerType":2}""")
                    "GET /api/v1/user" ->
                        json(
                            """{"pageInfo":{"pages":1,"results":2},"results":[
                               {"id":10,"displayName":"Ida","permissions":$sharedManaged,"userType":3,"requestCount":0},
                               {"id":11,"displayName":"Jo","permissions":${sharedManaged or UNMANAGED_VOTE_BIT},
                                "userType":3,"requestCount":0}]}""",
                        )
                    "PUT /api/v1/user" -> json("[]")
                    else -> FakeResponse(code = 404)
                }
            }

            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()

            vm.toggleSelected(10)
            vm.toggleSelected(11)
            assertEquals(setOf(10, 11), vm.awaitReady { it.selection == setOf(10, 11) }.selection)
            vm.startBulkEdit()
            assertEquals(
                setOf(ManageablePermission.Request, ManageablePermission.ManageIssues),
                vm.awaitReady { it.edit?.selected?.isNotEmpty() == true }.edit?.selected,
            )

            vm.togglePermission(ManageablePermission.CreateIssues)
            vm.awaitReady { it.edit?.selected?.size == 3 }

            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(2), permissionsSaved.await())
            val puts = received.filter { it.method == "PUT" }
            assertEquals(2, puts.size)

            val idaExpected = sharedManaged or ManageablePermission.CreateIssues.bit
            val joExpected = idaExpected or UNMANAGED_VOTE_BIT

            val idaPut = puts.single { it.body.contains("\"ids\":[10]") }.body
            assertTrue(idaPut, idaPut.contains("\"permissions\":$idaExpected"))

            val joPut = puts.single { it.body.contains("\"ids\":[11]") }.body
            assertTrue(joPut, joPut.contains("\"permissions\":$joExpected"))

            vm.awaitReady { it.edit == null }
            assertEquals(idaExpected, cache.rows.first { it.id == 10 }.permissions)
            assertEquals(joExpected, cache.rows.first { it.id == 11 }.permissions)
        }

    @Test
    fun `a bulk edit never carries a managed bit the server hides from one user onto another`() =
        runTest {
            // 4K movies is off here, so the editor offers no Request4kMovies toggle and nobody can untick it.
            // Jo kept it from when it was on; pooling it into the selection would write it onto Ida too.
            val shared = ManageablePermission.Request.bit
            val hidden = ManageablePermission.Request4kMovies.bit
            seerr.dispatcher = { request ->
                received += request
                when (request.method + " " + request.url.encodedPath) {
                    "GET /api/v1/auth/me" -> json("""{"id":1,"displayName":"Admin","permissions":$ADMIN}""")
                    "GET /api/v1/status" -> json("""{"version":"3.1.0"}""")
                    "GET /api/v1/settings/public" -> json("""{"mediaServerType":2}""")
                    "GET /api/v1/user" ->
                        json(
                            """{"pageInfo":{"pages":1,"results":2},"results":[
                               {"id":10,"displayName":"Ida","permissions":$shared,"userType":3,"requestCount":0},
                               {"id":11,"displayName":"Jo","permissions":${shared or hidden},"userType":3,"requestCount":0}]}""",
                        )
                    "PUT /api/v1/user" -> json("[]")
                    else -> FakeResponse(code = 404)
                }
            }

            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()

            vm.toggleSelected(10)
            vm.toggleSelected(11)
            assertEquals(setOf(10, 11), vm.awaitReady { it.selection == setOf(10, 11) }.selection)
            vm.startBulkEdit()
            assertEquals(
                setOf(ManageablePermission.Request),
                vm.awaitReady { it.edit?.selected?.isNotEmpty() == true }.edit?.selected,
            )

            vm.togglePermission(ManageablePermission.CreateIssues)
            vm.awaitReady { it.edit?.selected?.size == 2 }

            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(2), permissionsSaved.await())
            val puts = received.filter { it.method == "PUT" }
            val idaExpected = shared or ManageablePermission.CreateIssues.bit

            val idaPut = puts.single { it.body.contains("\"ids\":[10]") }.body
            assertTrue(idaPut, idaPut.contains("\"permissions\":$idaExpected"))
            val joPut = puts.single { it.body.contains("\"ids\":[11]") }.body
            assertTrue(joPut, joPut.contains("\"permissions\":${idaExpected or hidden}"))
        }

    @Test
    fun `a bulk edit filters the save against what the editor offered when it opened`() =
        runTest {
            // The profile is old enough to offer no blocklist toggles when the edit starts, then a refresh
            // lands a newer one before the save. The bit the seed left out must not be cleared by the save.
            val blocklist = ManageablePermission.ManageBlocklist.bit
            val request = ManageablePermission.Request.bit
            val version = AtomicReference("1.5.0")
            seerr.dispatcher = { req ->
                received += req
                when (req.method + " " + req.url.encodedPath) {
                    "GET /api/v1/auth/me" -> json("""{"id":1,"displayName":"Admin","permissions":$ADMIN}""")
                    "GET /api/v1/status" -> json("""{"version":"${version.get()}"}""")
                    "GET /api/v1/settings/public" -> json("""{"mediaServerType":2}""")
                    "GET /api/v1/user" ->
                        json(
                            """{"pageInfo":{"pages":1,"results":2},"results":[
                               {"id":10,"displayName":"Ida","permissions":${request or blocklist},"userType":3,"requestCount":0},
                               {"id":11,"displayName":"Jo","permissions":${request or blocklist},"userType":3,"requestCount":0}]}""",
                        )
                    "PUT /api/v1/user" -> json("[]")
                    else -> FakeResponse(code = 404)
                }
            }

            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()
            vm.toggleSelected(10)
            vm.toggleSelected(11)
            vm.awaitReady { it.selection == setOf(10, 11) }
            assertFalse(ManageablePermission.ManageBlocklist in vm.awaitReady().offered)

            vm.startBulkEdit()
            vm.awaitReady { it.edit?.selected?.isNotEmpty() == true }

            version.set("3.1.0")
            vm.setScreenVisible(true)
            vm.awaitReady { ManageablePermission.ManageBlocklist in it.offered }
            vm.togglePermission(ManageablePermission.CreateIssues)
            vm.awaitReady { it.edit?.touched?.isNotEmpty() == true }

            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(2), permissionsSaved.await())
            val put = received.single { it.method == "PUT" }.body
            assertTrue(put, put.contains("\"permissions\":${request or blocklist or ManageablePermission.CreateIssues.bit}"))
        }

    /** Ida holds Request; Jo holds Request and Manage Issues. Their permissions differ, which is where the union seed widened them (#1007). */
    private fun serveIdaAndJoWhoDiffer() {
        val request = ManageablePermission.Request.bit
        val manageIssues = ManageablePermission.ManageIssues.bit
        seerr.dispatcher = { req ->
            received += req
            when (req.method + " " + req.url.encodedPath) {
                "GET /api/v1/auth/me" -> json("""{"id":1,"displayName":"Admin","permissions":$ADMIN}""")
                "GET /api/v1/status" -> json("""{"version":"3.1.0"}""")
                "GET /api/v1/settings/public" -> json("""{"mediaServerType":2}""")
                "GET /api/v1/user" ->
                    json(
                        """{"pageInfo":{"pages":1,"results":2},"results":[
                           {"id":10,"displayName":"Ida","permissions":$request,"userType":3,"requestCount":0},
                           {"id":11,"displayName":"Jo","permissions":${request or manageIssues},"userType":3,"requestCount":0}]}""",
                    )
                "PUT /api/v1/user" -> json("[]")
                else -> FakeResponse(code = 404)
            }
        }
    }

    @Test
    fun `a bulk edit over users who differ ticks only what they share, and an untouched save changes no one`() =
        runTest {
            serveIdaAndJoWhoDiffer()
            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()
            vm.toggleSelected(10)
            vm.toggleSelected(11)
            vm.awaitReady { it.selection == setOf(10, 11) }

            vm.startBulkEdit()
            val edit = vm.awaitReady { it.edit?.saving == false }.edit
            assertEquals(setOf(ManageablePermission.Request), edit?.selected)
            assertEquals(setOf(ManageablePermission.ManageIssues), edit?.mixed)

            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(2), permissionsSaved.await())
            assertTrue(received.none { it.method == "PUT" })
            assertEquals(ManageablePermission.Request.bit, cache.rows.first { it.id == 10 }.permissions)
        }

    /** The list and the cache say both users hold ManageIssues; the server says Ida's was revoked since, and 12 is not in the list. */
    private fun serveStaleListAndFreshUsers() {
        val request = ManageablePermission.Request.bit
        val manageIssues = ManageablePermission.ManageIssues.bit
        seerr.dispatcher = { req ->
            received += req
            when (req.method + " " + req.url.encodedPath) {
                "GET /api/v1/auth/me" -> json("""{"id":1,"displayName":"Admin","permissions":$ADMIN}""")
                "GET /api/v1/status" -> json("""{"version":"3.1.0"}""")
                "GET /api/v1/settings/public" -> json("""{"mediaServerType":2}""")
                "GET /api/v1/user" ->
                    json(
                        """{"pageInfo":{"pages":1,"results":2},"results":[
                           {"id":10,"displayName":"Ida","permissions":${request or manageIssues},"userType":3,"requestCount":0},
                           {"id":11,"displayName":"Jo","permissions":${request or manageIssues},"userType":3,"requestCount":0}]}""",
                    )
                "GET /api/v1/user/10" -> json("""{"id":10,"displayName":"Ida","permissions":$request,"userType":3,"requestCount":0}""")
                "GET /api/v1/user/11" ->
                    json("""{"id":11,"displayName":"Jo","permissions":${request or manageIssues},"userType":3,"requestCount":0}""")
                "GET /api/v1/user/12" ->
                    json("""{"id":12,"displayName":"Kit","permissions":$request,"userType":3,"requestCount":0}""")
                else -> FakeResponse(code = 404)
            }
        }
    }

    @Test
    fun `a bulk edit opens with each user's permissions as the server has them, not as a cached copy says`() =
        runTest {
            serveStaleListAndFreshUsers()
            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()
            vm.toggleSelected(10)
            vm.toggleSelected(11)
            vm.awaitReady { it.selection == setOf(10, 11) }

            vm.startBulkEdit()
            val edit = vm.awaitReady { it.edit?.saving == false }.edit

            assertEquals(setOf(ManageablePermission.Request), edit?.selected)
            assertEquals(setOf(ManageablePermission.ManageIssues), edit?.mixed)
        }

    @Test
    fun `a selected user with no cached row still counts in what the users share`() =
        runTest {
            serveStaleListAndFreshUsers()
            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()
            vm.toggleSelected(11)
            vm.toggleSelected(12)
            vm.awaitReady { it.selection == setOf(11, 12) }

            vm.startBulkEdit()
            val edit = vm.awaitReady { it.edit?.saving == false }.edit

            assertEquals(setOf(ManageablePermission.Request), edit?.selected)
            assertEquals(setOf(ManageablePermission.ManageIssues), edit?.mixed)
        }

    @Test
    fun `a bulk edit over users who differ writes only what was toggled, and each keeps the rest of their own`() =
        runTest {
            serveIdaAndJoWhoDiffer()
            val vm = viewModel()
            vm.awaitReady()
            vm.users.asSnapshot()
            vm.toggleSelected(10)
            vm.toggleSelected(11)
            vm.awaitReady { it.selection == setOf(10, 11) }
            vm.startBulkEdit()
            vm.awaitReady { it.edit?.saving == false }

            vm.togglePermission(ManageablePermission.CreateIssues)
            vm.awaitReady { it.edit?.touched?.isNotEmpty() == true }
            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(2), permissionsSaved.await())
            val puts = received.filter { it.method == "PUT" }
            val idaExpected = ManageablePermission.Request.bit or ManageablePermission.CreateIssues.bit
            val joExpected = idaExpected or ManageablePermission.ManageIssues.bit
            assertTrue(puts.single { it.body.contains("\"ids\":[10]") }.body.contains("\"permissions\":$idaExpected"))
            assertTrue(puts.single { it.body.contains("\"ids\":[11]") }.body.contains("\"permissions\":$joExpected"))
        }

    @Test
    fun `a mixed permission cycled on, off and back is untouched again, so the user who had it keeps it`() =
        runTest {
            val vm = bulkEditIdaAndJo()

            // Manage issues is Jo's alone, so it opens as each user has it: three taps go round to there again (#1100).
            vm.togglePermission(ManageablePermission.ManageIssues)
            vm.awaitReady { ManageablePermission.ManageIssues in it.edit?.selected.orEmpty() }
            vm.togglePermission(ManageablePermission.ManageIssues)
            vm.awaitReady { ManageablePermission.ManageIssues !in it.edit?.selected.orEmpty() }
            vm.togglePermission(ManageablePermission.ManageIssues)
            val back = vm.awaitReady { ManageablePermission.ManageIssues in it.edit?.undecided.orEmpty() }
            assertEquals(emptySet<ManageablePermission>(), back.edit?.touched)
            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(2), permissionsSaved.await())
            assertTrue(received.none { it.method == "PUT" })
            val jo = ManageablePermission.decode(cache.rows.first { it.id == 11 }.permissions)
            assertTrue(ManageablePermission.ManageIssues in jo)
        }

    @Test
    fun `a mixed permission set off for everyone is taken from the users who had it, and no one else is written`() =
        runTest {
            val vm = bulkEditIdaAndJo()

            // On for everyone, then off for everyone (#1100).
            vm.togglePermission(ManageablePermission.ManageIssues)
            vm.awaitReady { ManageablePermission.ManageIssues in it.edit?.selected.orEmpty() }
            vm.togglePermission(ManageablePermission.ManageIssues)
            val off = vm.awaitReady { ManageablePermission.ManageIssues !in it.edit?.selected.orEmpty() }
            assertEquals(setOf(ManageablePermission.ManageIssues), off.edit?.touched)
            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            assertEquals(UsersEvent.PermissionsSaved(2), permissionsSaved.await())
            val put = received.single { it.method == "PUT" }.body
            assertTrue(put, put.contains("\"ids\":[11]"))
            assertTrue(put, put.contains("\"permissions\":${ManageablePermission.Request.bit}"))
        }

    /** Ida and Jo selected and the bulk sheet open, settled. */
    private suspend fun TestScope.bulkEditIdaAndJo(): UsersViewModel {
        serveIdaAndJoWhoDiffer()
        val vm = viewModel()
        vm.awaitReady()
        vm.users.asSnapshot()
        vm.toggleSelected(10)
        vm.toggleSelected(11)
        vm.awaitReady { it.selection == setOf(10, 11) }
        vm.startBulkEdit()
        vm.awaitReady { it.edit?.saving == false }
        return vm
    }

    /**
     * The viewer is Scott (7), an admin who is not the owner. The list holds the owner (1), another admin (12) and Bo (13),
     * who holds Request alone (#1008).
     */
    private fun serveOwnerAdminAndBo() {
        val request = ManageablePermission.Request.bit
        seerr.dispatcher = { req ->
            received += req
            when (req.method + " " + req.url.encodedPath) {
                "GET /api/v1/auth/me" -> json("""{"id":7,"displayName":"Scott","permissions":$ADMIN}""")
                "GET /api/v1/status" -> json("""{"version":"3.1.0"}""")
                "GET /api/v1/settings/public" -> json("""{"mediaServerType":2}""")
                "GET /api/v1/user" ->
                    json(
                        """{"pageInfo":{"pages":1,"results":3},"results":[
                           {"id":1,"displayName":"Owner","permissions":$ADMIN,"userType":3,"requestCount":0},
                           {"id":12,"displayName":"Ada","permissions":${ADMIN or request},"userType":3,"requestCount":0},
                           {"id":13,"displayName":"Bo","permissions":$request,"userType":3,"requestCount":0}]}""",
                    )
                "PUT /api/v1/user" -> json("[]")
                else -> FakeResponse(code = 404)
            }
        }
    }

    @Test
    fun `a viewer who is not the owner sees Admin locked in the bulk editor, and cannot tick it`() =
        runTest {
            serveOwnerAdminAndBo()
            val vm = viewModel()
            vm.users.asSnapshot()
            assertTrue(ManageablePermission.Admin in vm.awaitReady { it.canAdmit }.locked)
            vm.toggleSelected(13)
            vm.awaitReady { it.selection == setOf(13) }
            vm.startBulkEdit()
            vm.awaitReady { it.edit?.saving == false }

            vm.togglePermission(ManageablePermission.Admin)

            val edit = vm.awaitReady().edit
            assertFalse(ManageablePermission.Admin in edit?.selected.orEmpty())
            assertTrue(edit?.touched.orEmpty().isEmpty())
        }

    @Test
    fun `a bulk save by a viewer who is not the owner leaves the owner and admins alone, and saves the rest`() =
        runTest {
            serveOwnerAdminAndBo()
            val vm = viewModel()
            vm.users.asSnapshot()
            vm.awaitReady { it.canAdmit }
            listOf(1, 12, 13).forEach(vm::toggleSelected)
            vm.awaitReady { it.selection == setOf(1, 12, 13) }
            vm.startBulkEdit()
            vm.awaitReady { it.edit?.saving == false }

            vm.togglePermission(ManageablePermission.CreateIssues)
            vm.awaitReady { it.edit?.touched?.isNotEmpty() == true }
            val permissionsSaved = awaitEvent(vm.events)
            vm.applyBulkEdit()

            // The server would refuse a mask carrying Admin from anyone but the owner, and drop user 1 without a word.
            assertEquals(UsersEvent.PermissionsSaved(1), permissionsSaved.await())
            val put = received.single { it.method == "PUT" }.body
            val expected = ManageablePermission.Request.bit or ManageablePermission.CreateIssues.bit
            assertTrue(put, put.contains("\"ids\":[13]"))
            assertTrue(put, put.contains("\"permissions\":$expected"))
            assertEquals(ADMIN, cache.rows.first { it.id == 1 }.permissions)
            assertEquals(ADMIN or ManageablePermission.Request.bit, cache.rows.first { it.id == 12 }.permissions)
        }

    @Test
    fun `the owner may tick Admin in the bulk editor`() =
        runTest {
            serveIdaAndJoWhoDiffer()
            val vm = viewModel()
            vm.users.asSnapshot()

            assertFalse(ManageablePermission.Admin in vm.awaitReady { it.canAdmit }.locked)
        }

    private fun json(body: String) = FakeResponse(code = 200, headers = headersOf("Content-Type", "application/json"), body = body)
}
