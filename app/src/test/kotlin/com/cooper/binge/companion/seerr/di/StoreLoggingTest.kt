package com.cooper.binge.companion.seerr.di

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.cooper.binge.companion.seerr.auth.SeerrLoginCodec
import com.cooper.binge.companion.seerr.telemetry.HeldLogger
import com.cooper.homelab.core.diagnostics.Redactor
import com.cooper.homelab.core.diagnostics.RingLog
import com.cooper.homelab.core.foundation.Clock
import com.cooper.homelab.core.foundation.ServerId
import com.cooper.homelab.core.server.connection.CredentialStore
import com.cooper.homelab.core.server.connection.SecretCipher
import com.cooper.homelab.core.server.connection.ServerRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import kotlin.time.Instant

/**
 * What the saved-server and credential stores say about a record they cannot read reaches the Diagnostics log, through the app's
 * shared logger, and none of it reaches the system log: the stores no longer take a Logcat logger of their own.
 */
@RunWith(RobolectricTestRunner::class)
class StoreLoggingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val ring =
        RingLog(Clock { Instant.fromEpochMilliseconds(0) }, Redactor(), serverOrder = { emptyList() }, ownPackages = listOf("com.cooper."))
    private val logger = HeldLogger(ring).also { it.release() }

    @Test
    fun `an unreadable saved server is on the page and not in the system log`() =
        runTest {
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("registry.preferences_pb") }
            store.edit { it[stringPreferencesKey("registry")] = """{"servers":[{"nothing":"usable"}]}""" }
            ShadowLog.clear()

            ServerRegistry(store, "registry", { "id" }, logger).current()

            assertTrue(ring.render(), ring.entries.value.any { it.event == "saved-server-unreadable" })
            assertEquals(emptyList<Any>(), ShadowLog.getLogs())
        }

    @Test
    fun `an unreadable credential is on the page and not in the system log`() =
        runTest {
            val unreadable =
                object : SecretCipher {
                    override fun encrypt(plaintext: String) = plaintext

                    override fun decrypt(ciphertext: String): String? = null
                }
            val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("logins.preferences_pb") }
            val logins = CredentialStore(store, SeerrLoginCodec, unreadable, logger)
            logins.importEncrypted(ServerId("saved"), mapOf("kind" to "ApiKey"), "not-decryptable")
            ShadowLog.clear()

            logins.get(ServerId("saved"))

            assertTrue(ring.render(), ring.entries.value.any { it.event == "credential-unreadable" })
            assertEquals(emptyList<Any>(), ShadowLog.getLogs())
        }
}
