package com.cooper.binge.companion.seerr.seerr

import com.cooper.binge.companion.seerr.util.FakeResponse
import com.cooper.binge.companion.seerr.util.FakeSeerrServer
import com.cooper.homelab.core.diagnostics.LogEntry
import com.cooper.homelab.core.diagnostics.Redactor
import com.cooper.homelab.core.diagnostics.RingLog
import com.cooper.homelab.core.foundation.Clock
import kotlinx.coroutines.runBlocking
import okhttp3.CookieJar
import okhttp3.Interceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import kotlin.time.Instant

private const val BASE_URL = "http://seerr.lan:5055/"
private const val SEARCH_TEXT = "a-private-search-text"
private const val MOVIE_ID = 87654321
private const val LOGIN_NAME = "private.person@example.com"
private const val LOGIN_PASSWORD = "a-private-password-9"
private const val QUICK_SECRET = "a-private-quick-secret"
private const val API_KEY = "a-private-api-key-value"
private const val SERVER_WORDS = "The server's own words for a refusal"
private const val REPEATS_UNTIL_SECOND_COUNT = 100

/**
 * What a failed call writes to the Diagnostics log, and what it never does. The log is the real one, so what is asserted is what the
 * page shows and shares.
 */
class SeerrRequestLogTest {
    private val ring =
        RingLog(Clock { Instant.fromEpochMilliseconds(0) }, Redactor(), serverOrder = { emptyList() }, ownPackages = listOf("com.cooper."))
    private val server = FakeSeerrServer()

    private fun factory(transport: (CookieJar) -> Interceptor = { server.interceptor(it) }) =
        SeerrApiFactory(logRequests = false, logger = ring, testTransport = transport)

    private val entries: List<LogEntry> get() = ring.entries.value
    private val rendered: String get() = ring.render()

    private fun fail(block: suspend () -> Unit) {
        try {
            runBlocking { block() }
        } catch (_: Exception) {
            // The call failed, which is what the test arranged.
        }
    }

    private fun LogEntry.field(name: String): String? = fields.firstOrNull { it.name == name }?.value

    private fun cachedApi(f: SeerrApiFactory = factory()) = f.cached(BASE_URL, SeerrAuth.ApiKey(API_KEY))

    @Test
    fun `a 500 adds one entry with the method, path, status and case`() {
        server.dispatcher = { FakeResponse(code = 500, body = """{"message":"$SERVER_WORDS"}""") }

        fail { cachedApi().status() }

        val entry = entries.single()
        assertEquals("a request failed", entry.event)
        assertEquals("GET", entry.field("method"))
        assertEquals("/api/v1/status", entry.field("path"))
        assertEquals("500", entry.field("status"))
        assertEquals("ServerError", entry.field("failure"))
        assertTrue(entry.field("took") != null)
        assertFalse(rendered, SERVER_WORDS in rendered)
    }

    @Test
    fun `a 401 with no session behind it reads as a rejected session`() {
        server.dispatcher = { FakeResponse(code = 401) }

        fail { cachedApi().status() }

        assertEquals("401", entries.single().field("status"))
        assertEquals("SessionRejected", entries.single().field("failure"))
    }

    @Test
    fun `a 403 the session is behind reads as not permitted`() {
        server.dispatcher =
            { if (it.url.encodedPath.endsWith("/auth/me")) FakeResponse(code = 200, body = "{}") else FakeResponse(code = 403) }

        fail { cachedApi().status() }

        assertEquals("403", entries.single().field("status"))
        assertEquals("NotPermitted", entries.single().field("failure"))
    }

    @Test
    fun `a timeout and an unreachable server each read as unreachable, with no status`() {
        fail { cachedApi(factory { Interceptor { throw SocketTimeoutException("timed out reaching a private host") } }).status() }
        fail { cachedApi(factory { Interceptor { throw ConnectException("refused by a private host") } }).movieDetails(1) }

        assertEquals(2, entries.size)
        entries.forEach {
            assertEquals("Unreachable", it.field("failure"))
            assertEquals(null, it.field("status"))
        }
        assertFalse(rendered, "private host" in rendered)
    }

    @Test
    fun `a success adds nothing`() {
        server.dispatcher = { FakeResponse(code = 200, body = """{"version":"3.0.0"}""") }

        fail { cachedApi().status() }

        assertEquals(1, server.requestCount)
        assertTrue(rendered, entries.isEmpty())
    }

    @Test
    fun `a call the app cancelled adds nothing`() {
        fail {
            cachedApi(
                factory {
                    Interceptor { chain ->
                        chain.call().cancel()
                        throw IOException("Canceled")
                    }
                },
            ).status()
        }

        assertTrue(rendered, entries.isEmpty())
    }

    @Test
    fun `a failed search keeps neither the search text nor the address`() {
        server.dispatcher = { FakeResponse(code = 500) }

        fail { cachedApi().searchTitles(SEARCH_TEXT) }

        assertEquals("/api/v1/search", entries.single().field("path"))
        assertFalse(rendered, SEARCH_TEXT in rendered)
        assertFalse(rendered, "seerr.lan" in rendered)
        assertFalse(rendered, "5055" in rendered)
        assertFalse(rendered, API_KEY in rendered)
    }

    @Test
    fun `a failed call with an id in its path keeps the id out`() {
        server.dispatcher = { FakeResponse(code = 404) }

        fail { cachedApi().movieDetails(MOVIE_ID) }

        assertEquals("/api/v1/movie/{id}", entries.single().field("path"))
        assertFalse(rendered, "$MOVIE_ID" in rendered)
    }

    @Test
    fun `a failed password sign-in keeps no name and no password`() {
        server.dispatcher = { FakeResponse(code = 401, body = """{"message":"$SERVER_WORDS $LOGIN_NAME"}""") }

        fail { factory().login(BASE_URL) { it.logInWithLocal(SeerrLocalLoginBody(LOGIN_NAME, LOGIN_PASSWORD)) } }
        fail { factory().login(BASE_URL) { it.logInWithJellyfin(SeerrJellyfinLoginBody(LOGIN_NAME, LOGIN_PASSWORD)) } }

        assertEquals(2, entries.size)
        listOf(LOGIN_NAME, LOGIN_PASSWORD, SERVER_WORDS, "private.person").forEach { assertFalse(rendered, it in rendered) }
    }

    @Test
    fun `a failed Quick Connect keeps no secret`() {
        server.dispatcher = { FakeResponse(code = 500) }

        fail { factory().anonymous(BASE_URL) { it.checkQuickConnect(QUICK_SECRET) } }

        assertEquals(1, entries.size)
        assertFalse(rendered, QUICK_SECRET in rendered)
    }

    @Test
    fun `a server that is down and polled does not fill the log`() {
        server.dispatcher = { FakeResponse(code = 503) }
        val api = cachedApi()

        repeat(REPEATS_UNTIL_SECOND_COUNT) { fail { api.status() } }

        // The first failure in full, then a count at ten and a hundred.
        assertEquals(listOf("a request failed", "a request kept failing", "a request kept failing"), entries.map { it.event })
        assertEquals("100", entries.last().field("times"))
    }

    @Test
    fun `a call that works again ends the run, so the next failure is written in full`() {
        var code = 500
        server.dispatcher = { FakeResponse(code = code, body = "{}") }
        val api = cachedApi()

        fail { api.status() }
        fail { api.status() }
        code = 200
        fail { api.status() }
        code = 500
        fail { api.status() }

        assertEquals(listOf("a request failed", "a request failed"), entries.map { it.event })
    }

    @Test
    fun `the demo's address is not logged`() {
        fail { factory().cached("https://demo.seerr.invalid/", SeerrAuth.ApiKey(API_KEY)).searchTitles("nothing") }

        assertTrue(rendered, entries.isEmpty())
    }
}
