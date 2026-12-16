package com.cooper.binge.companion.seerr.ui.users

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import androidx.paging.testing.asSnapshot
import com.cooper.binge.companion.seerr.auth.LegacyCredentialStore
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.data.FakeRequestStore
import com.cooper.binge.companion.seerr.data.FakeUserStore
import com.cooper.binge.companion.seerr.data.TitleKey
import com.cooper.binge.companion.seerr.data.TitleStatusStore
import com.cooper.binge.companion.seerr.data.TitleStatuses
import com.cooper.binge.companion.seerr.data.TitleType
import com.cooper.binge.companion.seerr.data.UserEntity
import com.cooper.binge.companion.seerr.discover.ContentLanguage
import com.cooper.binge.companion.seerr.discover.ContentLanguageKey
import com.cooper.binge.companion.seerr.seerr.ManageablePermission
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrServerProfile
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.seerr.TitleCache
import com.cooper.binge.companion.seerr.ui.hub.HubQuotaBucket
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.util.FakeRequest
import com.cooper.binge.companion.seerr.util.FakeResponse
import com.cooper.binge.companion.seerr.util.FakeSeerrServer
import com.cooper.binge.companion.seerr.util.FakeTitleDao
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.PlainCipher
import com.cooper.binge.companion.seerr.util.awaitEvent
import com.cooper.homelab.core.foundation.ServerVersion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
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
import java.util.concurrent.CountDownLatch

private const val ADMIN = 2
private const val MANAGE_USERS = 1 shl 3
private const val MANAGE_REQUESTS = 1 shl 4
private const val REQUEST = 1 shl 5
private const val REQUEST_VIEW = 1 shl 14

/** The user page over an in-memory connection into a path-scripted Seerr. */
class UserDetailViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val seerr = FakeSeerrServer()
    private val received = CopyOnWriteArrayList<FakeRequest>()
    private val responses = mutableMapOf<String, () -> FakeResponse>()
    private val viewModels = ViewModelStore()
    private val cache = FakeUserStore()
    private val settingsChanges = UserSettingsChanges()
    private val contentLanguage = ContentLanguage()
    private val english = ContentLanguageKey(locale = "en", region = "GB", streamingRegion = "GB", originalLanguage = "")
    private val german = english.copy(locale = "de")
    private var stores = 0

    @Before
    fun setUp() {
        seerr.dispatcher = { request ->
            received += request
            responses[request.method + " " + request.url.encodedPath]?.invoke() ?: FakeResponse(code = 404)
        }
    }

    @After
    fun tearDown() {
        viewModels.clear()
        seerr.awaitIdle()
    }

    private fun serve(
        key: String,
        body: String,
        code: Int = 200,
    ) {
        responses[key] = { FakeResponse(code = code, headers = headersOf("Content-Type", "application/json"), body = body) }
    }

    private val requestStore = FakeRequestStore()

    private fun server(
        viewerId: Int,
        permissions: Int,
    ) {
        serve("GET /api/v1/auth/me", """{"id":$viewerId,"displayName":"Viewer","permissions":$permissions}""")
        serve("GET /api/v1/status", """{"version":"3.1.0"}""")
        serve("GET /api/v1/settings/public", """{"mediaServerType":2}""")
        serve(
            "GET /api/v1/user/8",
            """{"id":8,"displayName":"Ana","email":"ana@example.com","jellyfinUsername":"ana","permissions":${REQUEST or (1 shl 21)},
               "userType":3,"requestCount":3,"createdAt":"2026-01-05T10:00:00.000Z"}""",
        )
        serve("GET /api/v1/user/8/quota", """{"movie":{"days":7,"limit":10,"used":3,"remaining":7},"tv":{"days":7,"limit":0}}""")
        serve("GET /api/v1/user/8/watch_data", """{"playCount":42,"recentlyWatched":[{"id":1,"tmdbId":100,"mediaType":"movie"}]}""")
        serve("GET /api/v1/user/8/watchlist", """{"page":1,"totalPages":1,"totalResults":1,"results":[{"tmdbId":200,"mediaType":"tv"}]}""")
        serve(
            "GET /api/v1/request",
            """{"pageInfo":{"pages":1,"results":1},"results":[{"id":11,"status":2,"media":{"tmdbId":100,"mediaType":"movie","status":3}}]}""",
        )
        serve("GET /api/v1/movie/100", """{"title":"Heat","posterPath":"/heat.jpg","releaseDate":"1995-12-15"}""")
        serve("GET /api/v1/tv/200", """{"name":"Severance","posterPath":"/sev.jpg","firstAirDate":"2022-02-18"}""")
        serve("DELETE /api/v1/user/8", "{}")
    }

    private suspend fun TestScope.viewModel(
        userId: Int = 8,
        statuses: TitleStatusStore = TitleStatusStore(),
    ): UserDetailViewModel {
        val connection =
            SeerrConnection(
                store =
                    LegacyCredentialStore(
                        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("d${stores++}.preferences_pb") },
                        PlainCipher,
                        UnconfinedTestDispatcher(testScheduler),
                    ),
                apis = SeerrApiFactory(logRequests = false, testTransport = seerr::interceptor, testDispatcher = seerr::newDispatcher),
            )
        connection.connect(seerr.url("/"), SeerrAuth.ApiKey("k3y")).getOrThrow()
        val vm =
            UserDetailViewModel(
                connection,
                TitleCache(FakeTitleDao()),
                cache,
                requestStore,
                mainDispatcherRule.dispatcher,
                userId,
                settingsChanges = settingsChanges,
                statuses = statuses,
                contentLanguage = contentLanguage,
            )
        viewModels.put(vm.hashCode().toString(), vm)
        backgroundScope.launch { vm.uiState.collect {} }
        return vm
    }

    private suspend fun UserDetailViewModel.awaitReady(): UserDetailUiState.Ready =
        uiState.first { it is UserDetailUiState.Ready } as UserDetailUiState.Ready

    /** #3232: the rows' titles are read in the account's language, so a change to it reads the list again, from its first page. */
    @Test
    fun `the request list is read again when the account's language changed`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()
            assertEquals(1, vm.requests.asSnapshot().size)
            val reads = received.count { it.url.encodedPath == "/api/v1/request" }

            contentLanguage.read(english)
            contentLanguage.saved(german)
            contentLanguage.settled()

            // The screen's own collector is what loads a page; the shared stream hands it the list the change made.
            assertEquals(1, vm.requests.asSnapshot().size)
            assertTrue(received.count { it.url.encodedPath == "/api/v1/request" } > reads)
        }

    /** The record is what tells an empty list from one whose rows are still on their way (#3028). */
    @Test
    fun `an empty request list records a refresh that wrote no rows`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            serve("GET /api/v1/request", """{"pageInfo":{"pages":1,"results":0},"results":[]}""")
            val vm = viewModel()

            assertTrue(vm.requests.asSnapshot().isEmpty())

            val refresh = vm.uiState.first { it is UserDetailUiState.Ready && it.requestsRefresh != null }
            assertEquals(0, (refresh as UserDetailUiState.Ready).requestsRefresh?.rowsWritten)
        }

    @Test
    fun `a request list with rows records a refresh that wrote them`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()

            assertEquals(1, vm.requests.asSnapshot().size)

            val refresh = vm.uiState.first { it is UserDetailUiState.Ready && it.requestsRefresh != null }
            assertEquals(1, (refresh as UserDetailUiState.Ready).requestsRefresh?.rowsWritten)
        }

    /** The request list does not wait on the profile: a failed profile read leaves the record where the TV rows can read it (#3037). */
    @Test
    fun `a failed profile read still carries the request list's refresh`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            serve("GET /api/v1/user/8", "", code = 503)
            serve("GET /api/v1/request", """{"pageInfo":{"pages":1,"results":0},"results":[]}""")
            val vm = viewModel()

            assertTrue(vm.requests.asSnapshot().isEmpty())

            val failed = vm.uiState.first { it is UserDetailUiState.Error && it.requestsRefresh != null }
            assertEquals(0, failed.requestsRefresh?.rowsWritten)
        }

    @Test
    fun `a failed profile read carries the refresh of a list with rows`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            serve("GET /api/v1/user/8", "", code = 503)
            val vm = viewModel()

            assertEquals(1, vm.requests.asSnapshot().size)

            val failed = vm.uiState.first { it is UserDetailUiState.Error && it.requestsRefresh != null }
            assertEquals(1, failed.requestsRefresh?.rowsWritten)
        }

    @Test
    fun `the page reads as the profile, the quota, the permissions, and the sections the server returned, titled`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()

            val detail = vm.awaitReady().detail

            assertEquals("Ana", detail.item.name)
            assertEquals("ana", detail.item.handle)
            assertEquals(UserOrigin.Jellyfin, detail.item.origin)
            assertEquals(setOf(ManageablePermission.Request, ManageablePermission.ViewIssues), detail.permissions)
            assertEquals(HubQuotaBucket(limit = 10, remaining = 7, days = 7), detail.quota?.movie)
            assertNull(detail.quota?.tv)
            assertEquals(42, detail.watch?.playCount)
            assertEquals(
                TitleCardItem(100, RequestMediaType.Movie, "Heat", "https://image.tmdb.org/t/p/w342/heat.jpg"),
                detail.watch?.recentlyWatched?.single(),
            )
            assertEquals("Severance", detail.watchlist.single().title)
            assertFalse(detail.isSelf)
            assertTrue(detail.canDelete)
            assertEquals(seerr.url("/") + "users/8", detail.webUrl)

            val requests = vm.requests.asSnapshot()
            assertEquals("Heat", requests.single().title)
            val asked = received.first { it.url.encodedPath == "/api/v1/request" }.url
            assertEquals("20", asked.queryParameter("take"))
            assertEquals("8", asked.queryParameter("requestedBy"))

            // #1667: the list reads the request cache, so a moderation's write reaches it without a refresh.
            requestStore.updateStatus(11, SeerrRequestStatusCode.Declined.raw)
            assertEquals(
                SeerrRequestStatusCode.Declined,
                vm.requests
                    .asSnapshot()
                    .single()
                    .status,
            )
        }

    /** #2462: a title blocked elsewhere shows blocked on this user's request row, as it does on the Requests list. */
    @Test
    fun `a title blocked elsewhere shows blocked on the user's request row`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val statuses = TitleStatusStore()
            val vm = viewModel(statuses = statuses)
            vm.awaitReady()
            val before = vm.requests.asSnapshot().single()
            assertEquals(SeerrMediaStatusCode.Processing, before.mediaStatus)

            statuses.seed(TitleKey(TitleType.Movie, 100), TitleStatuses(SeerrMediaStatusCode.Blocklisted), statuses.beginRead())

            val after = vm.requests.asSnapshot().single()
            assertEquals(SeerrMediaStatusCode.Blocklisted, after.mediaStatus)
        }

    /** #1239: "joined" and each request's time age while the page shows, and the clock stops when it leaves. */
    @Test
    fun `the page's clock moves on each minute while it is showing, and stops when it leaves`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()
            var now = 1_789_275_660_000L
            vm.clock = { now }
            vm.setScreenVisible(true)
            vm.uiState.first { (it as? UserDetailUiState.Ready)?.now == now }

            now += 60_000L
            testScheduler.advanceTimeBy(60_001L)
            vm.uiState.first { (it as? UserDetailUiState.Ready)?.now == now }

            vm.setScreenVisible(false)
            val left = now
            now += 60_000L
            testScheduler.advanceTimeBy(60_001L)
            assertEquals(left, (vm.uiState.value as UserDetailUiState.Ready).now)
        }

    /** The server reads another user's quota only with both permissions, so a manager of users alone is not sent to be refused (#1093). */
    @Test
    fun `a manager of users alone is not shown another user's quota, and the server is not asked`() =
        runTest {
            server(viewerId = 1, permissions = MANAGE_USERS)

            assertNull(viewModel().awaitReady().detail.quota)
            assertTrue(received.none { it.url.encodedPath == "/api/v1/user/8/quota" })
        }

    @Test
    fun `a manager of users and requests reads another user's quota`() =
        runTest {
            server(viewerId = 1, permissions = MANAGE_USERS or MANAGE_REQUESTS)

            assertEquals(
                HubQuotaBucket(limit = 10, remaining = 7, days = 7),
                viewModel()
                    .awaitReady()
                    .detail.quota
                    ?.movie,
            )
        }

    /** #1540: a save on the user's General page brings the page's quota up to date, and the rest of the page stands. */
    @Test
    fun `a save to this user's settings reads the quota again`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()
            assertEquals(
                7,
                vm
                    .awaitReady()
                    .detail.quota
                    ?.movie
                    ?.remaining,
            )
            serve("GET /api/v1/user/8/quota", """{"movie":{"days":7,"limit":20,"used":3,"remaining":17},"tv":{"days":7,"limit":0}}""")

            settingsChanges.changed(8)

            val updated =
                vm.uiState.first {
                    (it as? UserDetailUiState.Ready)
                        ?.detail
                        ?.quota
                        ?.movie
                        ?.remaining == 17
                }
            assertEquals("Ana", (updated as UserDetailUiState.Ready).detail.item.name)
        }

    /** #1558: the same save brings the header's display name and email up to date. */
    @Test
    fun `a save to this user's settings reads the profile again`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()
            assertEquals(
                "Ana",
                vm
                    .awaitReady()
                    .detail.item.name,
            )
            serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana B","email":"anab@example.com","permissions":$REQUEST}""")

            settingsChanges.changed(8)

            val updated = vm.uiState.first { (it as? UserDetailUiState.Ready)?.detail?.item?.name == "Ana B" }
            assertEquals("anab@example.com", (updated as UserDetailUiState.Ready).detail.item.email)
        }

    @Test
    fun `a failed profile read after a save leaves the name the page had`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()
            serve("GET /api/v1/user/8", "{}", code = 500)
            serve("GET /api/v1/user/8/quota", """{"movie":{"days":7,"limit":20,"used":3,"remaining":17},"tv":{"days":7,"limit":0}}""")

            settingsChanges.changed(8)

            val updated =
                vm.uiState.first {
                    (it as? UserDetailUiState.Ready)
                        ?.detail
                        ?.quota
                        ?.movie
                        ?.remaining == 17
                }
            assertEquals("Ana", (updated as UserDetailUiState.Ready).detail.item.name)
        }

    @Test
    fun `a save to another user's settings leaves this page alone`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()
            val reads = received.count { it.url.encodedPath.startsWith("/api/v1/user/8") }

            settingsChanges.changed(9)

            assertEquals(reads, received.count { it.url.encodedPath.startsWith("/api/v1/user/8") })
        }

    /** The server lists a user's requests to that user and to who may see everyone's, so nobody else is shown a failing list (#1015). */
    @Test
    fun `a manager of users who may not see requests is not offered the list, and the server is not asked`() =
        runTest {
            server(viewerId = 1, permissions = MANAGE_USERS)
            val vm = viewModel()

            assertFalse(vm.awaitReady().detail.canViewRequests)
            assertTrue(vm.requests.asSnapshot().isEmpty())
            assertTrue(received.none { it.url.encodedPath == "/api/v1/request" })
        }

    @Test
    fun `a viewer who cannot be read is let through, in the section and in the list`() =
        runTest {
            server(viewerId = 1, permissions = MANAGE_USERS)
            val signIn = responses.getValue("GET /api/v1/auth/me")
            var reads = 0
            // Connecting reads auth/me once; every read after that, the page's own, fails.
            responses["GET /api/v1/auth/me"] = {
                if (reads++ == 0) {
                    signIn()
                } else {
                    FakeResponse(code = 500, headers = headersOf("Content-Type", "application/json"), body = "{}")
                }
            }
            val vm = viewModel()

            assertTrue(vm.awaitReady().detail.canViewRequests)
            assertEquals(
                "Heat",
                vm.requests
                    .asSnapshot()
                    .single()
                    .title,
            )
            assertTrue(received.any { it.url.encodedPath == "/api/v1/request" })
        }

    @Test
    fun `the user themself, and a viewer of everyone's requests, are offered the list`() =
        runTest {
            server(viewerId = 8, permissions = REQUEST)
            assertTrue(viewModel().awaitReady().detail.canViewRequests)

            server(viewerId = 1, permissions = REQUEST or REQUEST_VIEW)
            val vm = viewModel()
            assertTrue(vm.awaitReady().detail.canViewRequests)
            assertEquals(
                "Heat",
                vm.requests
                    .asSnapshot()
                    .single()
                    .title,
            )
        }

    @Test
    fun `a user with no name to show falls back to its id rather than crashing the page`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            serve("GET /api/v1/user/8", """{"id":8,"permissions":$REQUEST}""")

            val detail = viewModel().awaitReady().detail

            assertEquals("#8", detail.item.name)
        }

    @Test
    fun `the viewer's own page opens their watchlist, with its size`() =
        runTest {
            server(viewerId = 8, permissions = REQUEST)

            val own = viewModel().awaitReady().detail

            assertTrue(own.mayOpenWatchlist)
            assertEquals(1, own.watchlistCount)
        }

    @Test
    fun `another user's page does not offer the viewer's watchlist`() =
        runTest {
            server(viewerId = 2, permissions = ADMIN)

            assertFalse(viewModel().awaitReady().detail.mayOpenWatchlist)
        }

    @Test
    fun `the watchlist row needs the viewer's own page and a server that has a watchlist to read`() {
        fun profile(
            variant: SeerrVariant,
            major: Int,
            minor: Int,
        ) = SeerrServerProfile(variant = variant, version = ServerVersion.of(major, minor))

        assertTrue(mayOpenWatchlist(viewerId = 8, userId = 8, profile = profile(SeerrVariant.Seerr, 3, 1)))
        assertFalse("another user's page", mayOpenWatchlist(viewerId = 2, userId = 8, profile = profile(SeerrVariant.Seerr, 3, 1)))
        assertFalse("no signed-in viewer", mayOpenWatchlist(viewerId = null, userId = 8, profile = profile(SeerrVariant.Seerr, 3, 1)))
        assertFalse("an Overseerr before the watchlist", mayOpenWatchlist(8, 8, profile(SeerrVariant.Overseerr, 1, 29)))
        assertTrue(mayOpenWatchlist(8, 8, profile(SeerrVariant.Overseerr, 1, 30)))
    }

    @Test
    fun `a watchlist the server will not list still has its row, without a count`() =
        runTest {
            server(viewerId = 8, permissions = REQUEST)
            responses.remove("GET /api/v1/user/8/watchlist")

            val own = viewModel().awaitReady().detail

            assertTrue(own.mayOpenWatchlist)
            assertNull(own.watchlistCount)
        }

    @Test
    fun `the count is the whole list's size where the server gives it, and unknown where a second page hides it`() =
        runTest {
            server(viewerId = 8, permissions = REQUEST)
            serve(
                "GET /api/v1/user/8/watchlist",
                """{"page":1,"totalPages":3,"totalResults":57,"results":[{"tmdbId":200,"mediaType":"tv"}]}""",
            )
            assertEquals(57, viewModel().awaitReady().detail.watchlistCount)

            serve("GET /api/v1/user/8/watchlist", """{"page":1,"totalPages":3,"results":[{"tmdbId":200,"mediaType":"tv"}]}""")
            assertNull(viewModel().awaitReady().detail.watchlistCount)
        }

    @Test
    fun `a page without watch data or a watchlist still shows, and the delete guard follows the server's rules`() =
        runTest {
            server(viewerId = 8, permissions = MANAGE_USERS)
            responses.remove("GET /api/v1/user/8/watch_data")
            responses.remove("GET /api/v1/user/8/watchlist")
            val own = viewModel().awaitReady().detail
            assertNull(own.watch)
            assertTrue(own.watchlist.isEmpty())
            assertTrue(own.isSelf)
            assertFalse(own.canDelete)

            serve("GET /api/v1/auth/me", """{"id":2,"displayName":"Manager","permissions":$MANAGE_USERS}""")
            assertTrue(viewModel().awaitReady().detail.canDelete)

            serve("GET /api/v1/user/8", """{"id":8,"displayName":"Ana","permissions":$ADMIN}""")
            assertFalse(viewModel().awaitReady().detail.canDelete)

            serve("GET /api/v1/auth/me", """{"id":1,"displayName":"Owner","permissions":$ADMIN}""")
            assertTrue(viewModel().awaitReady().detail.canDelete)
        }

    @Test
    fun `a delete that finishes with no collector is delivered to the next one`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            val vm = viewModel()
            vm.awaitReady()

            vm.deleteUser()
            seerr.awaitIdle()
            advanceUntilIdle()

            assertEquals(UserDetailEvent.UserDeleted, vm.events.first())
        }

    @Test
    fun `deleting removes the user from the server and the cache, then pops`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            cache.refresh("created", listOf(cachedUser(8), cachedUser(9)), nextSkip = null)
            val vm = viewModel()
            vm.awaitReady()

            val userDeleted = awaitEvent(vm.events)
            vm.deleteUser()

            assertEquals(UserDetailEvent.UserDeleted, userDeleted.await())
            assertTrue(received.any { it.method == "DELETE" && it.url.encodedPath == "/api/v1/user/8" })
            assertEquals(listOf(9), cache.rows.map { it.id })
        }

    @Test
    fun `a cached row seeds the profile at once, and the fetch then fills the page in behind it`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            cache.refresh("created", listOf(cachedUser(8).copy(name = "Cached Ana", requestCount = 3)), nextSkip = null)
            val release = CountDownLatch(1)
            responses["GET /api/v1/user/8"] = {
                release.await()
                FakeResponse(code = 200, headers = headersOf("Content-Type", "application/json"), body = """{"id":8,"displayName":"Ana"}""")
            }
            val vm = viewModel()

            val seeded = vm.uiState.first { it is UserDetailUiState.Seeded } as UserDetailUiState.Seeded
            assertEquals("Cached Ana", seeded.item.name)
            assertEquals(3, seeded.item.requestCount)
            assertNull(seeded.error)

            release.countDown()
            assertEquals(
                "Ana",
                vm
                    .awaitReady()
                    .detail.item.name,
            )
        }

    @Test
    fun `a failed refresh keeps the seeded profile and reports the error`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            cache.refresh("created", listOf(cachedUser(8).copy(name = "Cached Ana")), nextSkip = null)
            serve("GET /api/v1/user/8", "", code = 503)
            val vm = viewModel()

            val failed = vm.uiState.first { it is UserDetailUiState.Seeded && it.error != null } as UserDetailUiState.Seeded

            assertEquals("Cached Ana", failed.item.name)
            assertEquals(SeerrError.Server, failed.error)
        }

    @Test
    fun `with no cached row the page still starts as loading, and a failed fetch is the error screen`() =
        runTest {
            server(viewerId = 1, permissions = ADMIN)
            serve("GET /api/v1/user/8", "", code = 503)
            val vm = viewModel()

            assertTrue(vm.uiState.first { it !is UserDetailUiState.Loading } is UserDetailUiState.Error)
        }

    private fun cachedUser(id: Int) =
        UserEntity(
            listKey = "created",
            id = id,
            name = "User $id",
            email = null,
            handle = null,
            avatarUrl = null,
            origin = "Local",
            permissions = REQUEST,
            requestCount = 0,
            createdAtMillis = null,
            orderIndex = id,
        )
}
