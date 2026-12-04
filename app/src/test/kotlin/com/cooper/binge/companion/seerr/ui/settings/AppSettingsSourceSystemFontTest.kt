package com.cooper.binge.companion.seerr.ui.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cooper.binge.companion.seerr.appearance.systemFontPreference
import com.cooper.binge.companion.seerr.auth.NoBingeConnectionStore
import com.cooper.binge.companion.seerr.feedback.BugReportLinks
import com.cooper.binge.companion.seerr.feedback.shakeToReportPreference
import com.cooper.binge.companion.seerr.ui.hub.NoBingeInstallCheck
import com.cooper.homelab.core.flags.BooleanPreference
import com.cooper.homelab.core.flags.FixedFeatureFlags
import com.cooper.homelab.core.flags.Flags
import com.cooper.homelab.core.telemetry.TelemetryPrefs
import com.cooper.homelab.core.testing.RecordingAnalytics
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The "Use system font" row's value on This app's settings: a device preference that starts off and is saved as it is flipped. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppSettingsSourceSystemFontTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val analytics = RecordingAnalytics()

    private fun TestScope.source(): Pair<AppSettingsSource, BooleanPreference> {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val font = systemFontPreference(PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("s.preferences_pb") })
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
                FixedFeatureFlags(Flags.of()),
                analytics,
                backgroundScope,
                dispatcher,
                systemFontPreference = font,
            )
        return source to font
    }

    @Test
    fun `it defaults to off`() =
        runTest {
            val (source, prefs) = source()

            assertEquals(false, prefs.value.first())
            assertEquals(false, source.settings.first().systemFont)
        }

    @Test
    fun `turning it on round-trips through the preference and reports the change`() =
        runTest {
            val (source, prefs) = source()

            source.setSystemFont(true)

            assertEquals(true, prefs.value.first { it })
            assertEquals(true, source.settings.first { it.systemFont }.systemFont)
            assertEquals(listOf("system_font_changed" to mapOf("enabled" to true)), analytics.events)
        }

    @Test
    fun `without the preference the row reads off`() =
        runTest {
            val (_, _) = source()
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val bare =
                AppSettingsSource(
                    shakeToReportPreference(
                        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("b.preferences_pb") },
                    ),
                    TelemetryPrefs(
                        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("c.preferences_pb") },
                        crashReportingDefault = true,
                    ),
                    BugReportLinks(),
                    NoBingeInstallCheck,
                    NoBingeConnectionStore,
                    FixedFeatureFlags(Flags.of()),
                    analytics,
                    backgroundScope,
                    dispatcher,
                )

            assertEquals(false, bare.settings.first().systemFont)
        }
}
