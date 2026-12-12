package com.cooper.binge.companion.seerr.ui.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cooper.binge.companion.seerr.auth.NoBingeConnectionStore
import com.cooper.binge.companion.seerr.feedback.BugReportLinks
import com.cooper.binge.companion.seerr.feedback.shakeToReportPreference
import com.cooper.binge.companion.seerr.flags.UserPreferenceGate
import com.cooper.binge.companion.seerr.flags.discoveryPreference
import com.cooper.binge.companion.seerr.ui.hub.NoBingeInstallCheck
import com.cooper.homelab.core.flags.BooleanPreference
import com.cooper.homelab.core.flags.FixedFeatureFlags
import com.cooper.homelab.core.flags.Flags
import com.cooper.homelab.core.telemetry.TelemetryPrefs
import com.cooper.homelab.core.testing.RecordingAnalytics
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The Discovery row's value on This app's settings: always offered, and the preference. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppSettingsSourceDiscoveryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val analytics = RecordingAnalytics()

    private fun kotlinx.coroutines.test.TestScope.source(): Pair<AppSettingsSource, BooleanPreference> {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val flags = FixedFeatureFlags(Flags())
        val discovery =
            discoveryPreference(PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("d.preferences_pb") })
        val feedback =
            shakeToReportPreference(PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("f.preferences_pb") })
        val telemetry =
            TelemetryPrefs(
                PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("t.preferences_pb") },
                crashReportingDefault = true,
            )
        val source =
            AppSettingsSource(
                feedback,
                telemetry,
                BugReportLinks(),
                NoBingeInstallCheck,
                NoBingeConnectionStore,
                flags,
                analytics,
                backgroundScope,
                dispatcher,
                UserPreferenceGate(discovery.value, discovery::set, backgroundScope),
            )
        return source to discovery
    }

    @Test
    fun `the row reads the preference, which starts on`() =
        runTest {
            val (source, prefs) = source()
            assertEquals(true, source.settings.first().discovery)

            prefs.set(false)
            assertEquals(false, source.settings.first { it.discovery == false }.discovery)
        }

    @Test
    fun `turning it off writes the preference and reports the change`() =
        runTest {
            val (source, prefs) = source()

            source.setDiscovery(false)

            assertEquals(false, prefs.value.first { !it })
            assertEquals(listOf("discovery_changed" to mapOf("enabled" to false)), analytics.events)
        }
}
