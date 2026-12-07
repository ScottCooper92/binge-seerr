package com.cooper.binge.companion.seerr.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.homelab.core.server.connection.SecretCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Which store holds the saved connection, and that the choice is made once. */
class SwitchingCredentialStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val old = SeerrCredentials("https://old.example.com/", SeerrAuth.ApiKey("a"), SeerrVariant.Seerr)
    private val new = SeerrCredentials("https://new.example.com/", SeerrAuth.ApiKey("b"), SeerrVariant.Seerr)

    private class Memory(
        initial: SeerrCredentials?,
    ) : CredentialStore {
        val saved = MutableStateFlow(initial)
        var signedOut = MutableStateFlow<String?>(null)
        override val credentials: Flow<SeerrCredentials?> = saved
        override val signedOutServer: Flow<String?> = signedOut

        override suspend fun save(credentials: SeerrCredentials): Boolean {
            saved.value = credentials
            return true
        }

        override suspend fun clear() {
            saved.value = null
        }

        override suspend fun signOut() {
            signedOut.value = saved.value?.baseUrl
            saved.value = null
        }
    }

    private val legacy = Memory(old)
    private val registry = Memory(new)
    private var requested = false
    private var migrated = false

    private fun store() = SwitchingCredentialStore(legacy, registry, { requested }, { migrated })

    @Test
    fun `the released file is read while the flag is off and nothing has moved`() =
        runTest {
            assertEquals(old, store().credentials.first())
        }

    @Test
    fun `the registry is read when the flag is on`() =
        runTest {
            requested = true

            assertEquals(new, store().credentials.first())
        }

    @Test
    fun `a user the registry already holds stays on it when the flag reads off`() =
        runTest {
            migrated = true

            assertEquals(new, store().credentials.first())
        }

    @Test
    fun `the choice is made once, so a flag that flips later moves no one mid-session`() =
        runTest {
            val store = store()
            assertEquals(old, store.credentials.first())

            requested = true

            assertEquals(old, store.credentials.first())
            store.save(old.copy(baseUrl = "https://saved.example.com/"))
            assertEquals("https://saved.example.com/", legacy.saved.value?.baseUrl)
            assertEquals(new, registry.saved.value)
        }

    @Test
    fun `sign out reaches only the chosen store, and leaves the old file alone`() =
        runTest {
            requested = true
            val store = store()

            store.signOut()

            assertNull(registry.saved.value)
            assertEquals("https://new.example.com/", store.signedOutServer.first())
            assertEquals(old, legacy.saved.value)
        }

    @Test
    fun `disconnect on the registry also empties the old file, so a rollback does not sign the user back in`() =
        runTest {
            requested = true
            val store = store()

            store.clear()

            assertNull(registry.saved.value)
            assertNull(legacy.saved.value)
        }

    @Test
    fun `disconnect on a user the registry already holds empties the old file when the flag reads off`() =
        runTest {
            migrated = true
            val store = store()

            store.clear()

            assertNull(registry.saved.value)
            assertNull(legacy.saved.value)
        }

    @Test
    fun `disconnect on the old store clears only that store`() =
        runTest {
            val store = store()

            store.clear()

            assertNull(legacy.saved.value)
            assertEquals(new, registry.saved.value)
        }

    @Test
    fun `disconnect on the registry leaves no address or secret in the real old file`() =
        runTest {
            val file = PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("seerr_credentials.preferences_pb") }
            val cipher =
                object : SecretCipher {
                    override fun encrypt(plaintext: String) = plaintext.reversed()

                    override fun decrypt(ciphertext: String): String? = ciphertext.reversed()
                }
            val released = LegacyCredentialStore(file, cipher, Dispatchers.Unconfined)
            released.save(old)
            assertTrue(file.entries().isNotEmpty())
            requested = true

            SwitchingCredentialStore(released, registry, { requested }, { migrated }).clear()

            assertTrue(file.entries().isEmpty())
        }

    /** What the file holds right now, key by key. */
    private suspend fun DataStore<Preferences>.entries() = data.first().asMap()
}
