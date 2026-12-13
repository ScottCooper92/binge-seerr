package com.cooper.binge.companion.seerr.flags

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cooper.homelab.core.flags.BooleanPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

/** The Discovery setting's gate: it is offered always, the user's own preference alone decides, and a write goes back to the preference. */
@OptIn(ExperimentalCoroutinesApi::class)
class DiscoveryGateTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.wiring(): Pair<UserPreferenceGate, BooleanPreference> {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("d.preferences_pb") }
        val prefs = discoveryPreference(store)
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return UserPreferenceGate(prefs.value, prefs::set, scope) to prefs
    }

    @Test
    fun `the row is always offered, and the preference defaults to on`() =
        runTest {
            val (gate, prefs) = wiring()
            assertTrue(prefs.value.first())
            assertTrue(gate.offered.first())
            assertTrue(gate.fallback)
            assertEquals(true, gate.resolved.first { it != null })
        }

    @Test
    fun `setting the preference writes it back to this app's store and the gate follows it`() =
        runTest {
            val (gate, prefs) = wiring()

            gate.setPreference(false)

            assertFalse(prefs.value.first { !it })
            assertEquals(false, gate.resolved.first { it == false })
            assertFalse(gate.current())

            gate.setPreference(true)

            assertEquals(true, gate.resolved.first { it == true })
        }

    @Test
    fun `a preference that cannot be read settles on the fallback, so the splash waiting on it clears`() =
        runTest {
            val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
            val gate = UserPreferenceGate(flow { throw IOException("unreadable") }, store = {}, scope = scope)

            assertEquals(true, gate.resolved.first { it != null })
        }
}
