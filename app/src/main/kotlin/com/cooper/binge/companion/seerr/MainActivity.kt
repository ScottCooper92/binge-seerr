package com.cooper.binge.companion.seerr

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.rememberNavBackStack
import com.binge.companion.kit.isTelevision
import com.binge.companion.sdk.attempt
import com.binge.designsystem.shell.KeepPlaceOnGateChange
import com.binge.designsystem.tv.theme.LocalTvStyle
import com.binge.designsystem.tv.theme.TvStyle
import com.cooper.binge.companion.seerr.appearance.SystemFontSetting
import com.cooper.binge.companion.seerr.auth.ConnectionRestore
import com.cooper.binge.companion.seerr.auth.ForegroundUserRefresh
import com.cooper.binge.companion.seerr.discover.sliders.DiscoverSliderRepository
import com.cooper.binge.companion.seerr.feedback.BugReportLinks
import com.cooper.binge.companion.seerr.feedback.SeerrShakeToReportPrompt
import com.cooper.binge.companion.seerr.feedback.ShakeToReportSetting
import com.cooper.binge.companion.seerr.flags.LocalDiscoveryEnabled
import com.cooper.binge.companion.seerr.telemetry.LocalAnalytics
import com.cooper.binge.companion.seerr.telemetry.screenNames
import com.cooper.binge.companion.seerr.theme.SeerrTheme
import com.cooper.binge.companion.seerr.ui.DeepLinkNavigator
import com.cooper.binge.companion.seerr.ui.HomeRoute
import com.cooper.binge.companion.seerr.ui.SeerrNavHost
import com.cooper.binge.companion.seerr.ui.consent.ConsentGate
import com.cooper.binge.companion.seerr.ui.linkedRequestId
import com.cooper.binge.companion.seerr.ui.shell.SeerrTab
import com.cooper.binge.companion.seerr.ui.shell.openLink
import com.cooper.binge.companion.seerr.ui.shell.rememberSeerrTabs
import com.cooper.binge.companion.seerr.ui.tv.TvSeerrShell
import com.cooper.homelab.core.flags.BooleanPreference
import com.cooper.homelab.core.flags.FeatureFlags
import com.cooper.homelab.core.flags.PreferenceGate
import com.cooper.homelab.core.telemetry.Analytics
import com.cooper.homelab.core.uiandroid.flags.LocalFlags
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val KEY_CONSUMED_LINK = "consumed_link"

/**
 * The app's own UI, one Navigation 3 host wearing Binge's theme so the two read as one product.
 * Home is the start destination, setup or the hub by whether a server is saved; the sections push
 * above it. A notification's link replaces the stack with its own, on a cold start and a warm one.
 * A television gets its own shell under the TV theme, bound to the same ViewModels.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var deepLinks: DeepLinkNavigator

    /** Only read for the splash's hold condition; the screens observe it through HomeViewModel. */
    @Inject
    lateinit var connectionRestore: ConnectionRestore

    @Inject
    @field:ShakeToReportSetting
    lateinit var feedbackPrefs: BooleanPreference

    @Inject
    @field:SystemFontSetting
    lateinit var systemFontPrefs: BooleanPreference

    @Inject
    lateinit var bugReportLinks: BugReportLinks

    @Inject
    lateinit var analytics: Analytics

    @Inject
    lateinit var userRefresh: ForegroundUserRefresh

    @Inject
    lateinit var featureFlags: FeatureFlags

    @Inject
    lateinit var discoveryGate: PreferenceGate

    @Inject
    lateinit var discoverSliders: DiscoverSliderRepository

    private var consumedLink: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Installed before super.onCreate, per the API's contract. Held until the Block Store restore,
        // which decides setup-versus-hub, has been tried; ConnectionRestore settles in a `finally`,
        // so this clears on every path, a failed probe included. See [splashHeld] for the Discovery wait.
        val television = resources.configuration.isTelevision()
        installSplashScreen().setKeepOnScreenCondition {
            splashHeld(connectionRestore.settled.value, television, discoveryGate.resolved.value)
        }
        super.onCreate(savedInstanceState)
        // Keyed on the link, not on the saved state: after process death the launch intent is still
        // the notification's, and a rotation must not open it a second time.
        consumedLink = savedInstanceState?.getString(KEY_CONSUMED_LINK)
        val link = intent?.dataString
        if (link != null && link != consumedLink) {
            deepLinks.open(link)
            consumedLink = link
        }
        drawEdgeToEdge()
        setContent {
            val flags by featureFlags.flags.collectAsStateWithLifecycle()
            // A television gets the D-pad shell, as Binge's MainActivity selects its own at runtime. It has no
            // back stack, so of the links it follows only a request's, opening its page over Home.
            if (LocalConfiguration.current.isTelevision()) {
                val linkedRequests = remember { deepLinks.backStacks.mapNotNull { it.linkedRequestId() } }
                // The television is white-focus throughout: every focus fill and ring follows the style rather than the brand colour.
                CompositionLocalProvider(
                    LocalAnalytics provides analytics,
                    LocalFlags provides flags,
                    LocalTvStyle provides TvStyle.Monochrome,
                ) {
                    TvSeerrShell(linkedRequests = linkedRequests)
                }
                return@setContent
            }
            val backStack = rememberNavBackStack(HomeRoute)
            val resolved by discoveryGate.resolved.collectAsStateWithLifecycle()
            val discovery = resolved ?: discoveryGate.fallback
            val tabs = rememberSeerrTabs(discovery = discovery)
            // The setting is known before the first frame, so the tabs start right; this keeps the user's place when it changes while running.
            KeepPlaceOnGateChange(resolved, tabs, offTab = SeerrTab.Settings)
            LaunchedEffect(backStack) {
                screenNames(backStack, selectedTab = { tabs.selected }).collect { analytics.screen(it) }
            }
            // A link replaces the app's stack and puts Settings under it, whichever tab was showing.
            LaunchedEffect(backStack) {
                deepLinks.backStacks.collect { routes -> tabs.openLink(backStack, routes) }
            }
            // Phone only: a television has no accelerometer, and reports a bug from Settings instead.
            val shakeToReport by feedbackPrefs.value.collectAsStateWithLifecycle(initialValue = false)
            // Read here so a flip in Settings repaints the running app at once, with no restart.
            val systemFont by systemFontPrefs.value.collectAsStateWithLifecycle(initialValue = false)
            CompositionLocalProvider(
                LocalAnalytics provides analytics,
                LocalFlags provides flags,
                LocalDiscoveryEnabled provides discovery,
            ) {
                SeerrTheme(systemFont = systemFont) {
                    SeerrShakeToReportPrompt(enabled = shakeToReport, bugReportUrl = bugReportLinks::url)
                    // The window's own background (the platform default, since Theme.Seerr sets none)
                    // doesn't match this, so a two-pane gutter would otherwise show through as a
                    // different colour than the panes it sits between.
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        ConsentGate { SeerrNavHost(backStack = backStack, onExit = ::finish, tabs = tabs) }
                    }
                }
            }
        }
    }

    /** Coming back to the app re-reads a stale `auth/me`, so a permission changed meanwhile shows (#1722). */
    override fun onStart() {
        super.onStart()
        userRefresh.onForeground()
        lifecycleScope.launch { featureFlags.refresh() }
        // The slider list is read again on a return, to pick up a change made in the web client. Only the discovery hubs use it.
        if (discoveryGate.current()) lifecycleScope.launch { attempt { discoverSliders.refresh() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinks.open(intent.dataString)
        consumedLink = intent.dataString
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        consumedLink?.let { outState.putString(KEY_CONSUMED_LINK, it) }
    }
}
