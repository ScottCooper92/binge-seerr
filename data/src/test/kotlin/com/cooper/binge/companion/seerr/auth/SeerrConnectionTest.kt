package com.cooper.binge.companion.seerr.auth

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.binge.companion.sdk.attempt
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrLoginRequest
import com.cooper.binge.companion.seerr.seerr.SeerrMediaServer
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.seerr.toServerFailure
import com.cooper.binge.companion.seerr.util.ReversingCipher
import com.cooper.binge.companion.seerr.util.enqueueProfile
import com.cooper.binge.companion.seerr.util.routeProfiles
import com.cooper.homelab.core.foundation.ServerFailure
import com.cooper.homelab.core.foundation.ServerVersion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers.Companion.headersOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Connecting, logging in and the cached user, against a real HTTP server on the JVM. */
class SeerrConnectionTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer().routeProfiles().apply { start() }
    private val baseUrl = server.url("/").toString()

    private fun TestScope.connection(
        scope: CoroutineScope,
        clock: () -> Long = System::currentTimeMillis,
    ): SeerrConnection =
        SeerrConnection(
            store =
                LegacyCredentialStore(
                    dataStore = PreferenceDataStoreFactory.create(scope = scope) { folder.newFile("creds.preferences_pb") },
                    cipher = ReversingCipher,
                    io = UnconfinedTestDispatcher(testScheduler),
                ),
            apis = SeerrApiFactory(logRequests = false),
            clock = clock,
        )

    /**
     * Runs [block] on a real dispatcher. A disconnect bounds its logout with a timeout, and on the test scheduler runTest skips that
     * timeout ahead while the call is still out on OkHttp's thread, so the logout is cancelled before the server sees it.
     */
    private suspend fun <T> ioTime(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private val carriedByCarrier = mutableListOf<CarriedCredentials>()

    @After
    fun tearDown() = server.close()

    @Test
    fun `connect validates the key, detects the fork and saves`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"2.7.0"}"""), json("""{"initialized":true,"localLogin":false}"""))
            val sut = connection(backgroundScope)

            val result = sut.connect(baseUrl, SeerrAuth.ApiKey("k3y"))

            val saved = result.getOrThrow()
            assertEquals(SeerrVariant.Jellyseerr, saved.variant)
            assertEquals(saved, sut.credentials.first())
            assertEquals("k3y", server.takeRequest().headers["X-Api-Key"])
            // The profile read on connect is the connection's: no further request serves it.
            val profile = sut.profile()
            assertEquals(3, server.requestCount)
            assertEquals(ServerVersion.of(2, 7, 0), profile.version)
            assertFalse(profile.settings.localLogin)
        }

    @Test
    fun `a server that answers neither profile call is profiled as its recorded lineage, at its latest`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueue(MockResponse(code = 503))
            server.enqueue(MockResponse(code = 503))
            val sut = connection(backgroundScope)

            val saved = sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
            server.enqueue(MockResponse(code = 503))
            server.enqueue(MockResponse(code = 503))
            val profile = sut.profile()

            assertEquals(SeerrVariant.Unknown, saved.variant)
            assertNull(profile.versionLabel)
            assertFalse(profile.complete)
            assertTrue(profile.hasBlocklist)
            assertTrue(profile.hasQuickConnect)
        }

    @Test
    fun `a guessed profile is read again until a real one is cached`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueue(MockResponse(code = 503))
            server.enqueue(MockResponse(code = 503))
            val sut = connection(backgroundScope)
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()

            server.enqueueProfile(json("""{"version":"3.4.0"}"""), json("""{"initialized":true,"mediaServerType":2}"""))
            val recovered = sut.profile()
            val served = server.requestCount
            sut.profile()

            assertTrue(recovered.complete)
            assertEquals(ServerVersion.of(3, 4, 0), recovered.version)
            assertEquals(SeerrMediaServer.Jellyfin, recovered.mediaServer)
            assertEquals("a real profile is cached, so nothing is read again", served, server.requestCount)
        }

    @Test
    fun `refreshing the profile re-reads the server`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"2.7.0"}"""), json("""{"initialized":true}"""))
            val sut = connection(backgroundScope)
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
            server.enqueueProfile(json("""{"version":"3.0.0"}"""), json("""{"initialized":true}"""))

            val refreshed = sut.refreshProfile()

            assertEquals(ServerVersion.of(3, 0, 0), refreshed.version)
            assertEquals(5, server.requestCount)
        }

    @Test
    fun `a rejected key saves nothing`() =
        runTest {
            server.enqueue(MockResponse(code = 401))
            val sut = connection(backgroundScope)

            val result = sut.connect(baseUrl, SeerrAuth.ApiKey("bad"))

            assertTrue(result.exceptionOrNull() is HttpException)
            assertNull(sut.credentials.first())
        }

    @Test
    fun `a key that cannot be a header value is rejected before any request, and saves nothing`() =
        runTest {
            val sut = connection(backgroundScope)
            listOf("made-up-k\u00e9y", "made-up-k\u0007y", "made-up-k\ny").forEach { key ->
                val result = sut.connect(baseUrl, SeerrAuth.ApiKey(key))

                val failure = result.exceptionOrNull()!!
                assertEquals(ServerFailure.SessionRejected, failure.toServerFailure())
                assertFalse(generateSequence(failure) { it.cause }.any { key in it.message.orEmpty() })
                assertNull(sut.credentials.first())
            }
            assertEquals(0, server.requestCount)
        }

    @Test
    fun `an unparseable address fails before any request`() =
        runTest {
            val sut = connection(backgroundScope)

            val result = sut.connect("http://", SeerrAuth.ApiKey("k3y"))

            assertTrue(result.exceptionOrNull() is InvalidServerUrlException)
            assertEquals(0, server.requestCount)
        }

    @Test
    fun `login keeps the session cookie the server set`() =
        runTest {
            server.enqueue(json("""{"id":42}""", headersOf("Set-Cookie", "connect.sid=s3ss10n; Path=/; HttpOnly")))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val sut = connection(backgroundScope)

            val saved = sut.logIn(baseUrl, SeerrLoginRequest.Jellyfin("scott", "pw")).getOrThrow()

            assertEquals(SeerrAuth.Session("s3ss10n", userId = 42), saved.auth)
            assertEquals(SeerrVariant.Seerr, saved.variant)
            val login = server.takeRequest()
            assertEquals("/api/v1/auth/jellyfin", login.url.encodedPath)
            assertTrue(
                login.body
                    ?.utf8()
                    .orEmpty()
                    .contains("\"username\":\"scott\""),
            )
        }

    @Test
    fun `a login that sets no cookie is a failure, not a session`() =
        runTest {
            server.enqueue(json("""{"id":42}"""))
            val sut = connection(backgroundScope)

            val result = sut.logIn(baseUrl, SeerrLoginRequest.Local("s@example.com", "pw"))

            assertTrue(result.exceptionOrNull() is NoSessionCookieException)
            assertNull(sut.credentials.first())
        }

    @Test
    fun `the authenticated user is fetched once per connection and sent the session cookie`() =
        runTest {
            server.enqueue(json("""{"id":42}""", headersOf("Set-Cookie", "connect.sid=s3ss10n; Path=/")))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            server.enqueue(json("""{"id":42,"permissions":32}"""))
            val sut = connection(backgroundScope)
            sut.logIn(baseUrl, SeerrLoginRequest.Local("s@example.com", "pw")).getOrThrow()
            repeat(3) { server.takeRequest() }

            val first = sut.authenticatedUser()
            val second = sut.authenticatedUser()

            assertEquals(32, first.permissions)
            assertEquals(first, second)
            assertEquals(4, server.requestCount)
            assertEquals("connect.sid=s3ss10n", server.takeRequest().headers["Cookie"])
        }

    /** #1722: the cached user is trusted for a minute, then re-read; a failed re-read keeps the older copy. */
    @Test
    fun `a recent read re-reads auth me only once the cached copy is over a minute old`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":32}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            var now = 1_789_275_660_000L
            val sut = connection(backgroundScope, clock = { now })
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
            server.enqueue(json("""{"id":1,"permissions":32}"""))
            assertEquals(32, sut.recentAuthenticatedUser().permissions)
            val reads = server.requestCount

            now += 59_000L
            assertEquals(32, sut.recentAuthenticatedUser().permissions)
            assertEquals(reads, server.requestCount)

            now += 2_000L
            server.enqueue(json("""{"id":1,"permissions":48}"""))
            assertEquals(48, sut.recentAuthenticatedUser().permissions)
            assertEquals(48, sut.authenticatedUser().permissions)
            assertEquals(reads + 1, server.requestCount)

            now += 61_000L
            server.enqueue(MockResponse.Builder().code(500).build())
            assertTrue(attempt { sut.recentAuthenticatedUser() }.isFailure)
            assertEquals(48, sut.authenticatedUser().permissions)
        }

    @Test
    fun `coming back to the app re-reads a stale auth me, and reads nothing with no server saved`() =
        runTest {
            val idle = connection(backgroundScope)
            ForegroundUserRefresh(idle, backgroundScope).onForeground()
            testScheduler.advanceUntilIdle()
            assertEquals(0, server.requestCount)

            server.enqueue(json("""{"id":1,"permissions":32}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            idle.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
            val connected = server.requestCount
            server.enqueue(json("""{"id":1,"permissions":48}"""))
            ForegroundUserRefresh(idle, this).onForeground()
            testScheduler.advanceUntilIdle()

            // The refresh holds the user lock while it reads, so this waits for it and is served its answer.
            assertEquals(48, idle.authenticatedUser().permissions)
            assertEquals(connected + 1, server.requestCount)
        }

    @Test
    fun `nothing connected is NotConnectedException`() =
        runTest {
            val sut = connection(backgroundScope)

            assertTrue(runCatching { sut.api() }.exceptionOrNull() is NotConnectedException)
        }

    @Test
    fun `health follows the saved server's calls, and connecting or disconnecting resets it`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val monitor = SeerrHealth.standalone()
            val sut =
                SeerrConnection(
                    store =
                        LegacyCredentialStore(
                            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("h.preferences_pb") },
                            ReversingCipher,
                            UnconfinedTestDispatcher(testScheduler),
                        ),
                    apis = SeerrApiFactory(logRequests = false, health = monitor),
                    healthMonitor = monitor,
                )
            assertEquals(SeerrConnectionHealth.NotConnected, sut.health.first())

            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
            assertEquals(SeerrConnectionHealth.Healthy, sut.health.first())

            server.enqueue(MockResponse(code = 401))
            runCatching { sut.api().authenticatedUser() }
            assertEquals(SeerrConnectionHealth.Unauthorized, sut.health.first())

            ioTime { sut.disconnect() }
            assertEquals(SeerrConnectionHealth.NotConnected, sut.health.first())
        }

    @Test
    fun `a rejected session is believed once auth me agrees, and a new sign-in clears it`() =
        runTest {
            val sut = healthyConnection("rejected")
            assertFalse(sut.sessionRejected.first())

            server.enqueue(MockResponse(code = 401))
            // The interceptor's own probe: auth/me refuses too, so the 401 is the session (#997).
            server.enqueue(MockResponse(code = 401))
            runCatching { sut.api().requests(take = 1) }
            server.enqueue(MockResponse(code = 401))
            assertTrue(sut.sessionRejected.first())

            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            sut.connect(baseUrl, SeerrAuth.ApiKey("n3w")).getOrThrow()
            assertFalse(sut.sessionRejected.first())
        }

    /**
     * A proxy's stray 401 is not the server turning the session away (#810). The interceptor asks auth/me, which still
     * answers, so the 401 never reads as the session and the connection stays healthy (#997).
     */
    @Test
    fun `a rejection auth me contradicts is not believed`() =
        runTest {
            val sut = healthyConnection("stray")

            server.enqueue(MockResponse(code = 401))
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            runCatching { sut.api().requests(take = 1) }

            assertFalse(sut.sessionRejected.first())
            assertEquals(SeerrConnectionHealth.Healthy, sut.health.first())
        }

    /** A connection over a health monitor its calls report to, connected and healthy. */
    private suspend fun TestScope.healthyConnection(name: String): SeerrConnection {
        server.enqueue(json("""{"id":1,"permissions":2}"""))
        server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
        val monitor = SeerrHealth.standalone()
        val sut =
            SeerrConnection(
                store =
                    LegacyCredentialStore(
                        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("$name.preferences_pb") },
                        ReversingCipher,
                        UnconfinedTestDispatcher(testScheduler),
                    ),
                apis = SeerrApiFactory(logRequests = false, health = monitor),
                healthMonitor = monitor,
            )
        sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
        return sut
    }

    @Test
    fun `a cold start over saved credentials is unchecked, not disconnected`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val store =
                LegacyCredentialStore(
                    PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("cold.preferences_pb") },
                    ReversingCipher,
                    UnconfinedTestDispatcher(testScheduler),
                )
            SeerrConnection(store = store, apis = SeerrApiFactory(logRequests = false))
                .connect(baseUrl, SeerrAuth.ApiKey("k3y"))
                .getOrThrow()

            // The restart: the store outlives the process, the monitor does not, so this instance
            // has saved credentials and a monitor that has heard nothing. That is the case
            // NotConnected used to claim, while its own doc says nothing is stored.
            val restarted = SeerrConnection(store = store, apis = SeerrApiFactory(logRequests = false))

            assertEquals(SeerrConnectionHealth.Unchecked, restarted.health.first())
        }

    @Test
    fun `inspecting an address reads its profile and artwork with no credentials`() =
        runTest {
            server.enqueueProfile(json("""{"version":"3.4.0"}"""), json("""{"mediaServerType":2,"jellyfinServerName":"Home"}"""))
            server.enqueue(json("""["/one.jpg","/two.jpg"]"""))
            val sut = connection(backgroundScope)

            val preview = sut.inspect(server.url("/").host + ":" + server.port).getOrThrow()

            assertEquals(baseUrl, preview.baseUrl)
            assertEquals(ServerVersion.of(3, 4, 0), preview.profile.version)
            assertTrue(preview.profile.hasQuickConnect)
            assertEquals(
                listOf("https://image.tmdb.org/t/p/w1280/one.jpg", "https://image.tmdb.org/t/p/w1280/two.jpg"),
                preview.backdropUrls,
            )
            repeat(3) { assertNull(server.takeRequest().headers["X-Api-Key"]) }
            assertNull(sut.credentials.first())
        }

    @Test
    fun `an address that answers neither profile call is not a Seerr server, and one that is down is unreachable`() =
        runTest {
            server.enqueue(MockResponse(code = 404))
            server.enqueue(MockResponse(code = 404))
            val sut = connection(backgroundScope)

            assertTrue(sut.inspect(baseUrl).exceptionOrNull() is NotSeerrServerException)
            assertEquals(2, server.requestCount)

            server.close()

            assertTrue(sut.inspect(baseUrl).exceptionOrNull() is IOException)
        }

    @Test
    fun `inspect retries a portless address at the default Seerr port when the default port is unreachable`() =
        runTest {
            val fallback = MockWebServer().routeProfiles().apply { start(5055) }
            try {
                fallback.enqueueProfile(json("""{"version":"3.4.0"}"""), json("""{"mediaServerType":2}"""))
                fallback.enqueue(json("""[]"""))
                val sut = connection(backgroundScope)

                // "127.0.0.1" carries no port, so the normalised primary candidate is
                // "http://127.0.0.1/" — port 80, which nothing listens on here.
                val preview = sut.inspect("127.0.0.1").getOrThrow()

                assertEquals("http://127.0.0.1:5055/", preview.baseUrl)
                assertEquals(ServerVersion.of(3, 4, 0), preview.profile.version)
            } finally {
                fallback.close()
            }
        }

    @Test
    fun `inspecting exactly asks the one address and never retries on the default port`() =
        runTest {
            val fallback = MockWebServer().routeProfiles().apply { start(5055) }
            try {
                val sut = connection(backgroundScope)

                // The portless address is refused (nothing listens on port 80 here), and the default port is not tried: the caller
                // that walks the candidates asks for it itself.
                assertTrue(sut.inspectExact("127.0.0.1").exceptionOrNull() is IOException)
                assertEquals(0, fallback.requestCount)

                fallback.enqueueProfile(json("""{"version":"3.4.0"}"""), json("""{"mediaServerType":2}"""))
                fallback.enqueue(json("""[]"""))
                assertEquals("http://127.0.0.1:5055/", sut.inspectExact("127.0.0.1:5055").getOrThrow().baseUrl)
                assertTrue(sut.inspectExact("not a url").exceptionOrNull() is InvalidServerUrlException)
            } finally {
                fallback.close()
            }
        }

    @Test
    fun `quick connect polls the code until it is approved, then signs in as that user`() =
        runTest {
            server.enqueue(json("""{"code":"123456","secret":"abcdef12"}"""))
            server.enqueue(json("""{"authenticated":false}"""))
            server.enqueue(json("""{"authenticated":true}"""))
            server.enqueue(json("""{"id":7}""", headersOf("Set-Cookie", "connect.sid=qc; Path=/")))
            server.enqueueProfile(json("""{"version":"3.4.0"}"""), json("""{"mediaServerType":2}"""))
            val sut =
                SeerrConnection(
                    store =
                        LegacyCredentialStore(
                            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("qc.preferences_pb") },
                            ReversingCipher,
                            UnconfinedTestDispatcher(testScheduler),
                        ),
                    apis = SeerrApiFactory(logRequests = false),
                    quickConnectPollInterval = 10.milliseconds,
                )

            val session = sut.startQuickConnect(baseUrl).getOrThrow()
            val saved = sut.finishQuickConnect(baseUrl, session).getOrThrow()

            assertEquals("123456", session.code)
            assertEquals(SeerrAuth.Session("qc", userId = 7), saved.auth)
            assertEquals("/api/v1/auth/jellyfin/quickconnect/initiate", server.takeRequest().url.encodedPath)
            val check = server.takeRequest()
            assertEquals("/api/v1/auth/jellyfin/quickconnect/check", check.url.encodedPath)
            assertEquals("abcdef12", check.url.queryParameter("secret"))
            server.takeRequest()
            val authenticate = server.takeRequest()
            assertEquals("/api/v1/auth/jellyfin/quickconnect/authenticate", authenticate.url.encodedPath)
            assertTrue(
                authenticate.body
                    ?.utf8()
                    .orEmpty()
                    .contains("\"secret\":\"abcdef12\""),
            )
        }

    @Test
    fun `a quick connect code the server has forgotten is expired`() =
        runTest {
            server.enqueue(MockResponse(code = 404))
            val sut = connection(backgroundScope)

            val result = sut.finishQuickConnect(baseUrl, SeerrQuickConnect(code = "123456", secret = "abcdef12"))

            assertTrue(result.exceptionOrNull() is QuickConnectExpiredException)
            assertNull(sut.credentials.first())
        }

    @Test
    fun `a plex token signs in and keeps the session`() =
        runTest {
            server.enqueue(json("""{"id":9}""", headersOf("Set-Cookie", "connect.sid=plx; Path=/")))
            server.enqueueProfile(json("""{"version":"1.33.2"}"""), json("""{"localLogin":true}"""))
            val sut = connection(backgroundScope)

            val saved = sut.logInWithPlex(baseUrl, "tok3n").getOrThrow()

            assertEquals(SeerrAuth.Session("plx", userId = 9), saved.auth)
            assertEquals(SeerrVariant.Overseerr, saved.variant)
            val login = server.takeRequest()
            assertEquals("/api/v1/auth/plex", login.url.encodedPath)
            assertTrue(
                login.body
                    ?.utf8()
                    .orEmpty()
                    .contains("\"authToken\":\"tok3n\""),
            )
        }

    @Test
    fun `a password reset posts the address without credentials`() =
        runTest {
            server.enqueue(json("""{"status":"ok"}"""))
            val sut = connection(backgroundScope)

            sut.requestPasswordReset(baseUrl, "s@example.com").getOrThrow()

            val reset = server.takeRequest()
            assertEquals("/api/v1/auth/reset-password", reset.url.encodedPath)
            assertTrue(
                reset.body
                    ?.utf8()
                    .orEmpty()
                    .contains("\"email\":\"s@example.com\""),
            )
            assertNull(reset.headers["X-Api-Key"])
        }

    @Test
    fun `disconnecting a session sign-in ends it on the server first, and a key connection posts nothing`() =
        runTest {
            server.enqueue(json("""{"id":42}""", headersOf("Set-Cookie", "connect.sid=s3ss10n; Path=/")))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            server.enqueue(json("""{"status":"ok"}"""))
            val sut = connection(backgroundScope)
            sut.logIn(baseUrl, SeerrLoginRequest.Local("s@example.com", "pw")).getOrThrow()
            repeat(3) { server.takeRequest() }

            ioTime { sut.disconnect() }

            val logout = server.takeRequest()
            assertEquals("/api/v1/auth/logout", logout.url.encodedPath)
            assertEquals("connect.sid=s3ss10n", logout.headers["Cookie"])
            assertNull(sut.credentials.first())

            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()

            ioTime { sut.disconnect() }

            assertEquals(7, server.requestCount)
        }

    @Test
    fun `a handed session is kept only once the server answers to it, as the user it names, marked shared`() =
        runTest {
            server.enqueue(json("""{"id":7,"permissions":32}"""))
            server.enqueueProfile(json("""{"version":"2.7.3"}"""), json("""{"initialized":true}"""))
            val sut = connection(backgroundScope)

            val saved = sut.adoptSession(baseUrl, "h4nd3d").getOrThrow()

            assertEquals(SeerrAuth.Session(cookie = "h4nd3d", userId = 7, shared = true), saved.auth)
            assertEquals(saved, sut.credentials.first())
            val me = server.takeRequest()
            assertEquals("/api/v1/auth/me", me.url.encodedPath)
            assertEquals("connect.sid=h4nd3d", me.headers["Cookie"])
        }

    @Test
    fun `a handed session the server refuses is not saved`() =
        runTest {
            server.enqueue(MockResponse(code = 403))
            val sut = connection(backgroundScope)

            assertTrue(sut.adoptSession(baseUrl, "st4l3").isFailure)
            assertNull(sut.credentials.first())
        }

    @Test
    fun `a disconnect is reported as under way while the server is still asked to end the session`() =
        runTest {
            server.enqueue(json("""{"id":42}""", headersOf("Set-Cookie", "connect.sid=s3ss10n; Path=/")))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            server.enqueue(json("""{"status":"ok"}""").newBuilder().headersDelay(1, TimeUnit.SECONDS).build())
            val sut = connection(backgroundScope)
            sut.logIn(baseUrl, SeerrLoginRequest.Local("s@example.com", "pw")).getOrThrow()
            repeat(3) { server.takeRequest() }
            assertEquals(false, sut.disconnecting.value)

            val disconnecting = launch(Dispatchers.IO) { sut.disconnect() }
            // The logout has reached the server and is unanswered: a slow server. The saved connection is still there,
            // so the flag is what tells the review prompt not to ask over a user who is leaving (#1956).
            assertEquals("/api/v1/auth/logout", server.takeRequest(5, TimeUnit.SECONDS)?.url?.encodedPath)
            assertEquals(true, sut.disconnecting.value)
            assertTrue(sut.credentials.first() != null)
            // The caller going away (Settings popped) does not stop it: the disconnect still finishes the local clear.
            disconnecting.cancelAndJoin()

            assertEquals(false, sut.disconnecting.value)
            assertNull(sut.credentials.first())
        }

    @Test
    fun `a connect cancelled after the store write still finishes what the write started`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val events = mutableListOf<String>()
            val inCarrier = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val carrier =
                object : ConnectionCarrier {
                    override suspend fun put(carried: CarriedCredentials) {
                        events += "carrier"
                        inCarrier.complete(Unit)
                        release.await()
                        carriedByCarrier += carried
                    }

                    override suspend fun read(): CarriedCredentials? = null

                    override suspend fun clear() = Unit
                }
            val monitor = SeerrHealth.standalone()
            val store =
                LegacyCredentialStore(
                    PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("c.preferences_pb") },
                    ReversingCipher,
                    UnconfinedTestDispatcher(testScheduler),
                )
            val sut =
                SeerrConnection(
                    store = store,
                    apis = SeerrApiFactory(logRequests = false, health = monitor),
                    healthMonitor = monitor,
                    carrier = carrier,
                    onServerChanged = { events += "serverChanged" },
                )

            val connecting = launch(Dispatchers.IO) { sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")) }
            withContext(Dispatchers.Default) { withTimeout(5.seconds) { inCarrier.await() } }
            // The credentials are saved and the connection is mid-way through finishing: the caller goes away here.
            connecting.cancel()
            release.complete(Unit)
            connecting.join()

            assertEquals(listOf("serverChanged", "carrier"), events)
            assertEquals(1, carriedByCarrier.size)
            assertEquals(carriedByCarrier.single().credentials, sut.credentials.first())
            assertEquals(SeerrConnectionHealth.Healthy, sut.health.first())
            val requests = server.requestCount
            sut.profile()
            assertEquals("the profile read on connect is cached", requests, server.requestCount)
        }

    @Test
    fun `disconnecting is false before an API key disconnect and after it finishes`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val sut = connection(backgroundScope)
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
            assertEquals(false, sut.disconnecting.value)

            ioTime { sut.disconnect() }

            assertEquals(false, sut.disconnecting.value)
        }

    @Test
    fun `a shared session is forgotten on disconnect without being ended on the server`() =
        runTest {
            server.enqueue(json("""{"id":42}""", headersOf("Set-Cookie", "connect.sid=s3ss10n; Path=/")))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val sut = connection(backgroundScope)
            sut.logIn(baseUrl, SeerrLoginRequest.Local("s@example.com", "pw")).getOrThrow()
            val before = server.requestCount

            sut.markSessionShared()
            assertEquals(true, (sut.credentials.first()?.auth as SeerrAuth.Session).shared)
            ioTime { sut.disconnect() }

            assertNull(sut.credentials.first())
            assertEquals("No logout: the other device is still using this session", before, server.requestCount)
        }

    @Test
    fun `signing out ends the session but keeps the server's address, until a new connection saves`() =
        runTest {
            server.enqueue(json("""{"id":42}""", headersOf("Set-Cookie", "connect.sid=s3ss10n; Path=/")))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            server.enqueue(json("""{"status":"ok"}"""))
            val sut = connection(backgroundScope)
            val saved = sut.logIn(baseUrl, SeerrLoginRequest.Local("s@example.com", "pw")).getOrThrow()
            repeat(3) { server.takeRequest() }

            ioTime { sut.signOut() }

            assertEquals("/api/v1/auth/logout", server.takeRequest().url.encodedPath)
            assertNull(sut.credentials.first())
            assertEquals(saved.baseUrl, sut.signedOutServer.first())

            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()

            assertNull(sut.signedOutServer.first())
        }

    @Test
    fun `a disconnect keeps no address to sign in to again`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val sut = connection(backgroundScope)
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()
            ioTime { sut.signOut() }

            ioTime { sut.disconnect() }

            assertNull(sut.signedOutServer.first())
        }

    @Test
    fun `disconnect forgets the connection and the cached user`() =
        runTest {
            server.enqueue(json("""{"id":1,"permissions":2}"""))
            server.enqueueProfile(json("""{"version":"3.1.0"}"""), json("""{"initialized":true}"""))
            val sut = connection(backgroundScope)
            sut.connect(baseUrl, SeerrAuth.ApiKey("k3y")).getOrThrow()

            ioTime { sut.disconnect() }

            assertNull(sut.credentials.first())
            assertTrue(runCatching { sut.authenticatedUser() }.exceptionOrNull() is NotConnectedException)
        }

    private fun json(
        body: String,
        headers: okhttp3.Headers = headersOf(),
    ): MockResponse = MockResponse(code = 200, headers = headers.newBuilder().add("Content-Type", "application/json").build(), body = body)
}
