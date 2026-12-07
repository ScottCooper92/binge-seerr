package com.cooper.binge.companion.seerr.ui.hub

import com.cooper.binge.companion.seerr.auth.CredentialStore
import com.cooper.binge.companion.seerr.auth.SeerrConnection
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/** What the overview does when the connection changes under it. */
class HubOverviewLoaderTest {
    private val saved = SeerrCredentials("https://seerr.example.com/", SeerrAuth.ApiKey("k3y"), SeerrVariant.Seerr)

    /** A store that has the credentials for [present] reads and then none: the user disconnected while the hub was loading. */
    private class VanishingStore(
        private val credentialsNow: SeerrCredentials,
        private val present: Int,
    ) : CredentialStore by IdleStore {
        private val reads = AtomicInteger()

        override val credentials: Flow<SeerrCredentials?> = flow { emit(credentialsNow.takeIf { reads.getAndIncrement() < present }) }
    }

    private object IdleStore : CredentialStore {
        override val credentials: Flow<SeerrCredentials?> = flow { emit(null) }
        override val signedOutServer: Flow<String?> = flow { emit(null) }

        override suspend fun save(credentials: SeerrCredentials) = false

        override suspend fun clear() = Unit

        override suspend fun signOut() = Unit
    }

    @Test
    fun `credentials gone between the api and the profile is a failed load, not a crash`() =
        runTest {
            // api() reads the saved credentials once; profile() reads them again and finds nothing.
            val connection = SeerrConnection(store = VanishingStore(saved, present = 1), apis = SeerrApiFactory(logRequests = false))

            val overview = HubOverviewLoader(connection).load()

            assertEquals(HubUserLoad.Failed, overview.userLoad)
            assertEquals(true, overview.loaded)
        }

    @Test
    fun `no credentials at all is a failed load`() =
        runTest {
            val connection = SeerrConnection(store = VanishingStore(saved, present = 0), apis = SeerrApiFactory(logRequests = false))

            assertEquals(HubUserLoad.Failed, HubOverviewLoader(connection).load().userLoad)
        }
}
