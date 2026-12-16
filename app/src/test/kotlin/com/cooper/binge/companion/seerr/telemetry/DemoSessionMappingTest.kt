package com.cooper.binge.companion.seerr.telemetry

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cooper.binge.companion.seerr.auth.LegacyCredentialStore
import com.cooper.binge.companion.seerr.demo.demoCredentials
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.util.PlainCipher
import com.cooper.homelab.core.telemetry.DemoSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val WAIT_MILLIS = 5_000L
private const val POLL_MILLIS = 5L

class DemoSessionMappingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val store by lazy {
        LegacyCredentialStore(
            dataStore = PreferenceDataStoreFactory.create { folder.newFile("creds.preferences_pb") },
            cipher = PlainCipher,
            io = Dispatchers.Unconfined,
        )
    }

    private fun TestScope.session() =
        store.demoSession(
            CoroutineScope(
                backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler),
            ),
        )

    /**
     * Waits, in real time, for [expected]. The first read can be "nothing saved", which counts as the read, and a save reaches the session
     * from the DataStore's own thread afterwards, so a read finishing says nothing about the value a test just saved.
     */
    private suspend fun DemoSession.awaitDemo(expected: Boolean) {
        withContext(Dispatchers.Default) {
            withTimeout(WAIT_MILLIS) { while (isDemo != expected) delay(POLL_MILLIS) }
        }
    }

    private fun credentials(baseUrl: String) = SeerrCredentials(baseUrl, SeerrAuth.ApiKey("k"), SeerrVariant.fromVersion("2.7.0"))

    @Test
    fun `nothing saved is not the demo, once it has been read`() =
        runTest {
            val session = session()
            session.awaitRead()
            assertFalse(session.isDemo)
        }

    @Test
    fun `the saved demo connection is the demo, and a real server replacing it is not`() =
        runTest {
            val session = session()
            store.save(demoCredentials())
            session.awaitRead()
            session.awaitDemo(expected = true)
            assertTrue(session.isDemo)

            store.save(credentials("https://seerr.example"))
            session.awaitDemo(expected = false)
            assertFalse(session.isDemo)
        }
}
