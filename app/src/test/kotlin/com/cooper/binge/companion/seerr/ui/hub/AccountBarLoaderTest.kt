package com.cooper.binge.companion.seerr.ui.hub

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cooper.binge.companion.seerr.auth.LegacyCredentialStore
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.auth.SeerrHealth
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.ui.hubs.couldNotReachServer
import com.cooper.binge.companion.seerr.util.FakeResponse
import com.cooper.binge.companion.seerr.util.FakeSeerrServer
import com.cooper.binge.companion.seerr.util.MainDispatcherRule
import com.cooper.binge.companion.seerr.util.PlainCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The account in a title bar reads the user and the quota alone, and is absent rather than failing where the user cannot be read (#2366). */
class AccountBarLoaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val seerr = FakeSeerrServer()
    private val paths = mutableListOf<String>()
    private var meCode = 200
    private var meName = "Scott"

    /** A quota the server answers keeps a read on the calling thread: a call that fails resumes through a hop to another one. */
    private var quotaAnswers = true

    /** One per `auth/me`, in order, run while that request is being answered; a connect probes `auth/me` once before the bar reads it. */
    private val duringMe = ArrayDeque<() -> Unit>()
    private lateinit var connection: SeerrConnection

    @After
    fun tearDown() {
        seerr.awaitIdle()
    }

    private suspend fun TestScope.loader(): HubOverviewLoader {
        seerr.dispatcher = { request ->
            paths += request.url.encodedPath
            val json = headersOf("Content-Type", "application/json")
            when (request.url.encodedPath) {
                "/api/v1/status" -> FakeResponse(headers = json, body = """{"version":"3.4.0"}""")
                "/api/v1/auth/me" -> {
                    duringMe.removeFirstOrNull()?.invoke()
                    if (meCode == 200) {
                        FakeResponse(headers = json, body = """{"id":1,"displayName":"$meName","permissions":2}""")
                    } else {
                        FakeResponse(code = meCode)
                    }
                }
                "/api/v1/user/1/quota" -> if (quotaAnswers) FakeResponse(headers = json, body = "{}") else FakeResponse(code = 404)
                else -> FakeResponse(code = 404)
            }
        }
        val monitor = SeerrHealth.standalone()
        connection =
            SeerrConnection(
                store =
                    LegacyCredentialStore(
                        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("p.preferences_pb") },
                        PlainCipher,
                        UnconfinedTestDispatcher(testScheduler),
                    ),
                apis =
                    SeerrApiFactory(
                        logRequests = false,
                        health = monitor,
                        testTransport = seerr::interceptor,
                        testDispatcher = seerr::newInlineDispatcher,
                    ),
                healthMonitor = monitor,
            )
        connection.connect(seerr.url("/"), SeerrAuth.ApiKey("k3y")).getOrThrow()
        paths.clear()
        return HubOverviewLoader(connection)
    }

    @Test
    fun `it reads the user and a quota the server will not answer is left out`() =
        runTest {
            quotaAnswers = false
            val bar = loader().accountBar()

            assertNotNull(bar)
            assertEquals("Scott", bar?.account?.name)
            assertNull(bar?.quota)
        }

    @Test
    fun `it reads no counts or downloads`() =
        runTest {
            loader().accountBar()

            assertEquals(emptyList<String>(), paths.filter { "count" in it || it.endsWith("/request") })
        }

    @Test
    fun `a user that cannot be read leaves the bar without an account`() =
        runTest {
            val loader = loader()
            meCode = 503

            assertNull(loader.accountBar())
        }

    @Test
    fun `the bar shows the new account after the connection is edited`() =
        runTest(UnconfinedTestDispatcher()) {
            val loader = loader()
            val viewModel = AccountBarViewModel(loader, connection, UnconfinedTestDispatcher(testScheduler))
            viewModel.uiState.launchIn(backgroundScope)
            val before = viewModel.uiState.first { it is AccountBarState.Ready } as AccountBarState.Ready
            assertEquals("Scott", before.bar.account.name)

            meName = "Sam"
            connection.connect(seerr.url("/"), SeerrAuth.ApiKey("an0ther")).getOrThrow()

            val after = viewModel.uiState.first { it is AccountBarState.Ready && it.bar.account.name == "Sam" }
            assertNotNull(after)
        }

    private suspend fun TestScope.accountBar() = AccountBarViewModel(loader(), connection, UnconfinedTestDispatcher(testScheduler))

    @Test
    fun `a read that failed is read again while the shell shows, so the avatar arrives with no restart`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            meCode = 503
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Absent }
            viewModel.setShellVisible(true)

            meCode = 200
            advanceTimeBy(RETRY_WAIT_MS)

            assertEquals("Scott", (viewModel.uiState.first { it is AccountBarState.Ready } as AccountBarState.Ready).bar.account.name)
        }

    @Test
    fun `a read that failed is not read again while the shell is hidden`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            meCode = 503
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Absent }
            val reads = paths.count { it == "/api/v1/auth/me" }

            advanceTimeBy(RETRY_WAIT_MS * 4)

            assertEquals(reads, paths.count { it == "/api/v1/auth/me" })
        }

    @Test
    fun `reloading reads the account again at once`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            meCode = 503
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Absent }

            meCode = 200
            viewModel.reload()

            assertNotNull(viewModel.uiState.first { it is AccountBarState.Ready })
        }

    @Test
    fun `coming back to the front reads a failed account at once, not after the backoff's first wait`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            meCode = 503
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Absent }
            viewModel.setShellVisible(true)
            viewModel.setShellVisible(false)
            meCode = 200
            val reads = paths.count { it == "/api/v1/auth/me" }

            viewModel.setShellVisible(true)

            assertNotNull(viewModel.uiState.first { it is AccountBarState.Ready })
            assertTrue("with no virtual time passed", paths.count { it == "/api/v1/auth/me" } > reads)
        }

    @Test
    fun `coming back to the front with the account loaded reads nothing`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Ready }
            advanceUntilIdle()
            val requests = paths.size

            viewModel.setShellVisible(true)
            viewModel.setShellVisible(false)
            viewModel.setShellVisible(true)
            advanceUntilIdle()

            assertEquals(paths.toString(), requests, paths.size)
        }

    @Test
    fun `a tab that could not reach the server has the account read again, and the bar never changes what it draws`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            val seen = mutableListOf<AccountBarState>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { seen += it } }
            val loaded = viewModel.uiState.first { it is AccountBarState.Ready } as AccountBarState.Ready
            viewModel.setShellVisible(true)
            meCode = 503
            viewModel.tabCouldNotReach()
            advanceTimeBy(RETRY_WAIT_MS)
            assertTrue("still the account it drew, while the server does not answer", viewModel.uiState.value is AccountBarState.Ready)

            meCode = 200
            advanceTimeBy(RETRY_WAIT_MS * 2)

            val after = viewModel.uiState.first { it is AccountBarState.Ready && it.recoveries == 1 } as AccountBarState.Ready
            assertEquals(loaded.bar, after.bar)
            assertTrue("no Loading or Absent between", seen.drop(1).all { it is AccountBarState.Ready })
        }

    /** Answers [accountBar] from a script, so the view model's own bookkeeping is tested with no call and no thread in the way. */
    private class ScriptedLoader(
        connection: SeerrConnection,
        private val answer: (Int) -> AccountBar?,
    ) : HubOverviewLoader(connection) {
        val fresh = mutableListOf<Boolean>()

        override suspend fun accountBar(fresh: Boolean): AccountBar? {
            this.fresh += fresh
            return answer(this.fresh.size)
        }
    }

    /** The test body runs inside the unconfined event loop, so what a state change queues for the view model runs as the body yields. */
    private suspend fun flush() = repeat(FLUSH_YIELDS) { yield() }

    private fun bar(name: String) = AccountBar(HubAccount(id = 1, name = name, isAdmin = false, avatarUrl = null), quota = null)

    @Test
    fun `a tab that could not reach the server while the account was being read is not forgotten`() =
        runTest(UnconfinedTestDispatcher()) {
            loader()
            lateinit var viewModel: AccountBarViewModel
            val scripted =
                ScriptedLoader(connection) { read ->
                    // Edit connection starts the second read, which did not begin as failing; the tab reports the lost server in it.
                    if (read == 2) viewModel.tabCouldNotReach()
                    bar(if (read == 1) "Scott" else "Sam")
                }
            viewModel = AccountBarViewModel(scripted, connection, UnconfinedTestDispatcher(testScheduler))
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Ready }

            connection.connect(seerr.url("/"), SeerrAuth.ApiKey("an0ther")).getOrThrow()
            viewModel.uiState.first { it is AccountBarState.Ready && it.bar.account.name == "Sam" }
            // The shell is hidden, so no timer of the backoff runs: what is left of the mark is what the read kept of it.
            viewModel.reload()
            flush()

            assertEquals(listOf(false, false, true), scripted.fresh)
            assertEquals(1, (viewModel.uiState.value as AccountBarState.Ready).recoveries)
        }

    @Test
    fun `a read made because the account is failing asks the server and an ordinary one does not`() =
        runTest(UnconfinedTestDispatcher()) {
            loader()
            lateinit var viewModel: AccountBarViewModel
            val scripted = ScriptedLoader(connection) { read -> if (read == 2) null else bar("Scott") }
            viewModel = AccountBarViewModel(scripted, connection, UnconfinedTestDispatcher(testScheduler))
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Ready }
            viewModel.tabCouldNotReach()

            viewModel.reload()
            flush()
            val unanswered = viewModel.uiState.value as AccountBarState.Ready
            assertEquals("the server did not answer, so nothing recovered", 0, unanswered.recoveries)
            viewModel.reload()
            flush()

            assertEquals(listOf(false, true, true), scripted.fresh)
            assertEquals(1, (viewModel.uiState.value as AccountBarState.Ready).recoveries)
        }

    @Test
    fun `a server lost within a minute of the first read is not a recovery until the server answers`() =
        runTest {
            val loader = loader()
            assertNotNull(loader.accountBar())
            val reads = paths.count { it == "/api/v1/auth/me" }
            meCode = 503

            assertNotNull("an ordinary read keeps the one-minute cache", loader.accountBar())
            assertEquals(reads, paths.count { it == "/api/v1/auth/me" })
            assertNull("a read made because the account is failing asks the server", loader.accountBar(fresh = true))
            assertEquals(reads + 1, paths.count { it == "/api/v1/auth/me" })
        }

    @Test
    fun `reconnecting with the same credentials after a disconnect does not bring back the earlier account`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Ready }

            connection.disconnect()
            duringMe += listOf({}, { meCode = 503 })
            connection.connect(seerr.url("/"), SeerrAuth.ApiKey("k3y")).getOrThrow()
            viewModel.uiState.first { it !is AccountBarState.Loading }

            assertEquals(AccountBarState.Absent, viewModel.uiState.value)
        }

    @Test
    fun `a tab failure that is not a lost connection starts no probing`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Ready }
            viewModel.setShellVisible(true)
            advanceUntilIdle()
            val requests = paths.size

            // A 500 from one list while the server answers the account: the entry reports nothing, so nothing marks the account failing.
            assertEquals(false, DiscoverHubUiState.Error(SeerrError.Server).couldNotReachServer())
            assertEquals(true, DiscoverHubUiState.Error(SeerrError.Unreachable).couldNotReachServer())
            advanceTimeBy(RETRY_WAIT_MS * 10)

            assertEquals(paths.toString(), requests, paths.size)
        }

    @Test
    fun `a tab that keeps failing cannot have the account read again for ever`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Ready }
            viewModel.setShellVisible(true)

            repeat(10) { mark ->
                viewModel.tabCouldNotReach()
                advanceTimeBy(RETRY_WAIT_MS)
                if (mark < 3) viewModel.uiState.first { it is AccountBarState.Ready && it.recoveries == mark + 1 }
            }
            advanceUntilIdle()

            assertEquals(
                "each mark is read once, and the marks are capped",
                3,
                (viewModel.uiState.value as AccountBarState.Ready).recoveries,
            )
        }

    @Test
    fun `reloading a loaded account reads nothing, so it is never dropped for a Loading state`() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = accountBar()
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.uiState.first { it is AccountBarState.Ready }
            advanceUntilIdle()
            val requests = paths.size

            viewModel.reload()
            withContext(Dispatchers.Default) { delay(500) }
            advanceUntilIdle()

            assertEquals(paths.toString(), requests, paths.size)
            assertTrue(viewModel.uiState.value is AccountBarState.Ready)
        }
}

private const val FLUSH_YIELDS = 50

/** Past the auto-retry's first wait. */
private const val RETRY_WAIT_MS = 2_500L
