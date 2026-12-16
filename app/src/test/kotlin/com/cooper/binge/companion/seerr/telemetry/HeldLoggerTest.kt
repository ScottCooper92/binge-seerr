package com.cooper.binge.companion.seerr.telemetry

import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.homelab.core.diagnostics.Redactor
import com.cooper.homelab.core.diagnostics.RingLog
import com.cooper.homelab.core.foundation.Clock
import com.cooper.homelab.core.foundation.warn
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Instant

private const val SECRET = "a-private-session-cookie-value"
private const val ADDRESS = "https://seerr.home.example:5055"

@OptIn(ExperimentalCoroutinesApi::class)
class HeldLoggerTest {
    private val redactor = Redactor()
    private val ring =
        RingLog(Clock { Instant.fromEpochMilliseconds(0) }, redactor, serverOrder = { emptyList() }, ownPackages = listOf("x."))
    private val held = HeldLogger(ring)

    @Test
    fun `nothing is stored until the redactor is told and the log is released`() {
        held.warn("Tag", "first")
        held.warn("Tag", "second")

        assertTrue(ring.entries.value.isEmpty())

        held.release()
        held.warn("Tag", "third")

        assertEquals(listOf("first", "second", "third"), ring.entries.value.map { it.event })
    }

    @Test
    fun `no more than the capacity is held, oldest first out`() {
        val small = HeldLogger(ring, capacity = 2)
        repeat(4) { small.warn("Tag", "e$it") }

        small.release()

        assertEquals(listOf("e2", "e3"), ring.entries.value.map { it.event })
    }

    @Test
    fun `an entry held before the redactor knows the secret is redacted when it is stored`() =
        runTest {
            held.warn("Tag", "the call said $SECRET")
            val credentials = flow { emit(SeerrCredentials(ADDRESS, SeerrAuth.Session(SECRET, 1))) }

            redactor.followCredentials(credentials, backgroundScope + UnconfinedTestDispatcher(testScheduler), onSettled = held::release)

            assertEquals(1, ring.entries.value.size)
            assertFalse(ring.render(), SECRET in ring.render())
        }

    @Test
    fun `the log is released after the first connection is taken, and again if reading it ends`() =
        runTest {
            val seen = mutableListOf<Boolean>()
            val credentials = MutableSharedFlow<SeerrCredentials?>()
            val scope = backgroundScope + UnconfinedTestDispatcher(testScheduler)

            redactor.followCredentials(credentials, scope, onSettled = { seen += true })
            assertTrue(seen.isEmpty())

            credentials.emit(null)
            assertEquals(1, seen.size)
        }

    @Test
    fun `a connection that fails to read still lets the log through`() =
        runTest {
            var released = false

            redactor.followCredentials(
                flow { throw IllegalStateException("unreadable") },
                CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler) + CoroutineExceptionHandler { _, _ -> }),
                onSettled = { released = true },
            )

            assertTrue(released)
        }
}
