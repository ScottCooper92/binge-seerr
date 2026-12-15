package com.cooper.binge.companion.seerr.seerr

import com.cooper.homelab.core.foundation.ServerFailure
import io.grpc.Status
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A key OkHttp cannot send as a header value ends the process when the call is async, and its message quotes the key. The call fails
 * as a rejected credential instead, before a socket opens, and nothing it leaves behind holds the key. The keys are made up.
 */
class SeerrUnusableCredentialTest {
    private val server = MockWebServer().apply { start() }
    private val baseUrl = server.url("/").toString()
    private val logged = CopyOnWriteArrayList<String>()
    private val factory = SeerrApiFactory(logRequests = true, testLogger = HttpLoggingInterceptor.Logger(logged::add))
    private val keys = listOf("made-up-kéy-1", "made-up-k\u0007y-2", "made-up-k\ny-3", "made-up-k\u007fy-4")

    @After
    fun tearDown() {
        factory.evict()
        server.close()
    }

    @Test
    fun `a saved key that cannot be a header fails the call with no key in the exception`() =
        runBlocking {
            keys.forEach { key ->
                val failure = runCatching { factory.cached(baseUrl, SeerrAuth.ApiKey(key)).status() }.exceptionOrNull()

                assertTrue("$failure", failure is UnusableCredentialException)
                assertNothingHolds(key, failure!!)
                assertEquals(Status.Code.UNAUTHENTICATED, failure.toStatusException().status.code)
                assertEquals(SeerrError.Unauthorized, failure.toSeerrError())
            }
            assertEquals("no request reached the server", 0, server.requestCount)
        }

    @Test
    fun `a probe with such a key fails the same way and reads as a rejected credential`() =
        runBlocking {
            keys.forEach { key ->
                val failure = runCatching { factory.probe(baseUrl, SeerrAuth.ApiKey(key)) { it.status() } }.exceptionOrNull()

                assertTrue("$failure", failure is UnusableCredentialException)
                assertNothingHolds(key, failure!!)
                assertEquals(ServerFailure.SessionRejected, failure.toServerFailure())
            }
            assertEquals(0, server.requestCount)
        }

    @Test
    fun `a session cookie that cannot be a header is not sent, and the call does not throw`() =
        runBlocking {
            server.enqueue(mockwebserver3.MockResponse(code = 401))

            runCatching { factory.cached(baseUrl, SeerrAuth.Session("made-up-céll", userId = 1)).status() }

            assertEquals(null, server.takeRequest().headers["Cookie"])
        }

    @Test
    fun `a key made of printable ASCII is still sent`() =
        runBlocking {
            server.enqueue(mockwebserver3.MockResponse(code = 200, body = "{}"))

            factory.cached(baseUrl, SeerrAuth.ApiKey("made-up key+/=~")).status()

            assertEquals("made-up key+/=~", server.takeRequest().headers["X-Api-Key"])
        }

    private fun assertNothingHolds(
        key: String,
        failure: Throwable,
    ) {
        generateSequence(failure) { it.cause }.forEach { assertFalse(it.message.orEmpty().contains(key)) }
        assertFalse(failure.toStatusException().toString().contains(key))
        assertFalse(logged.joinToString("\n").contains(key))
    }
}
