package com.cooper.binge.companion.seerr.ui.settings

import com.cooper.binge.companion.seerr.auth.BingeConnectionStore
import com.cooper.binge.companion.seerr.feedback.BugReportLinks
import com.cooper.binge.companion.seerr.telemetry.AnalyticsEvents
import com.cooper.binge.companion.seerr.ui.hub.BingeInstallCheck
import com.cooper.binge.companion.seerr.ui.hub.bingeStatusOf
import com.cooper.homelab.core.flags.BooleanPreference
import com.cooper.homelab.core.flags.FeatureFlags
import com.cooper.homelab.core.flags.NoPreferenceGate
import com.cooper.homelab.core.flags.PreferenceGate
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.telemetry.AnalyticsConsent
import com.cooper.homelab.core.telemetry.TelemetryPrefs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * This app's own settings and where Binge stands: what the This app page reads and writes, and what the TV settings sheet
 * reads. Each screen's ViewModel builds one over its own [scope], so none of them carries the other's server fetches.
 */
internal class AppSettingsSource(
    private val feedbackPrefs: BooleanPreference,
    private val telemetryPrefs: TelemetryPrefs,
    bugReportLinks: BugReportLinks,
    private val bingeInstallCheck: BingeInstallCheck,
    bingeConnection: BingeConnectionStore,
    featureFlags: FeatureFlags,
    private val analytics: Analytics,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val discoveryGate: PreferenceGate = NoPreferenceGate,
    private val systemFontPreference: BooleanPreference? = null,
) {
    /** Re-read on every arrival, so Binge installed while this screen was away shows on return. */
    private val bingeInstalled = MutableStateFlow(bingeInstallCheck.isInstalled())

    val settings: Flow<AppSettings> =
        combine(
            feedbackPrefs.value,
            telemetryPrefs.analyticsConsent,
            telemetryPrefs.crashReportingEnabled,
            combine(bingeInstalled, bingeConnection.hasConnected, featureFlags.flags, ::bingeStatusOf),
            combine(
                combine(discoveryGate.offered, discoveryGate.preference) { offered, pref -> pref.takeIf { offered } },
                systemFontPreference?.value ?: flowOf(false),
                ::Pair,
            ),
        ) { shake, consent, crashes, binge, (discovery, systemFont) ->
            AppSettings(
                bugReportUrl = bugReportLinks.url(),
                shakeToReport = shake,
                shareUsageData = consent == AnalyticsConsent.GRANTED,
                sendCrashReports = crashes,
                binge = binge,
                discovery = discovery,
                systemFont = systemFont,
            )
        }

    fun recheckBinge() {
        bingeInstalled.value = bingeInstallCheck.isInstalled()
    }

    fun setDiscovery(enabled: Boolean) {
        analytics.event(AnalyticsEvents.DISCOVERY_CHANGED, mapOf(AnalyticsEvents.PARAM_ENABLED to enabled))
        scope.launch(dispatcher) { discoveryGate.setPreference(enabled) }
    }

    fun setSystemFont(enabled: Boolean) {
        analytics.event(AnalyticsEvents.SYSTEM_FONT_CHANGED, mapOf(AnalyticsEvents.PARAM_ENABLED to enabled))
        scope.launch(dispatcher) { systemFontPreference?.set(enabled) }
    }

    fun setShakeToReport(enabled: Boolean) {
        analytics.event(AnalyticsEvents.SHAKE_TO_REPORT_CHANGED, mapOf(AnalyticsEvents.PARAM_ENABLED to enabled))
        scope.launch(dispatcher) { feedbackPrefs.set(enabled) }
    }

    fun setShareUsageData(enabled: Boolean) {
        scope.launch(dispatcher) { telemetryPrefs.setAnalyticsGranted(enabled) }
    }

    fun setSendCrashReports(enabled: Boolean) {
        scope.launch(dispatcher) { telemetryPrefs.setCrashReportingEnabled(enabled) }
    }
}
