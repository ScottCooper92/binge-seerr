package com.cooper.binge.companion.seerr.ui.tv.hub

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrVariant
import com.cooper.binge.companion.seerr.ui.hub.BingeStatus
import com.cooper.binge.companion.seerr.ui.hub.ConnectionHealth
import com.cooper.binge.companion.seerr.ui.hub.HubOverview
import com.cooper.binge.companion.seerr.ui.hub.HubServer
import com.cooper.binge.companion.seerr.ui.hub.HubUiState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.binge.designsystem.R as DesR
import com.cooper.homelab.core.uiglue.R as GlueR

/**
 * The problem page stays through a re-probe, rather than blinking to loading and dropping the remote (#796). The view
 * model holds the problem and marks it rechecking (#873), so that is the state a re-probe reaches the board as, and the
 * board shows it working.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvHubProblemHoldTest {
    @get:Rule
    val rule = createSeerrKeyboardComposeRule()

    private var state by mutableStateOf(ready(ConnectionHealth.Unreachable))

    @Test
    fun `a re-probe keeps the problem it was showing, and the next answer replaces it`() {
        rule.setContent { BingeTvTheme { TvHubBoard(state = state, actions = TvHubActions({}, {}, {})) } }
        rule.onNode(hasText(string(R.string.hub_unreachable_headline))).assertExists()

        state = ready(ConnectionHealth.Unreachable).copy(rechecking = true)
        rule.waitForIdle()
        rule.onNode(hasText(string(R.string.hub_unreachable_headline))).assertExists()
        rule.onNode(hasText(string(R.string.hub_rechecking))).assertExists()

        state = ready(ConnectionHealth.CouldNotLoad)
        rule.waitForIdle()
        rule.onNode(hasText(string(R.string.hub_couldnt_load_headline))).assertExists()
    }

    /** A refused local network is fixed by the permission, not a retry, so the board leads with it (#1054). */
    @Test
    fun `a refused local network leads with the permission rather than a retry`() {
        rule.setContent {
            BingeTvTheme { TvHubBoard(state = HubUiState.Error(ConnectionHealth.LocalNetworkDenied), actions = TvHubActions({}, {}, {})) }
        }

        rule.onNode(hasText(string(GlueR.string.connect_local_network_allow_short))).assertExists()
        rule.onNode(hasText(string(DesR.string.error_kind_retry))).assertDoesNotExist()
        rule.onNode(hasText(string(R.string.hub_disconnect))).assertExists()
    }

    /** The remote lands on Try again, so a stray OK retries and nothing else does anything. */
    @Test
    fun `the remote lands on Try again for a server that did not answer`() {
        rule.setContent { BingeTvTheme { TvHubBoard(state = state, actions = TvHubActions({}, {}, {})) } }
        rule.waitForIdle()

        rule.onNode(hasText(string(DesR.string.error_kind_retry)) and isFocusable()).assertIsFocused()
    }

    @Test
    fun `the remote lands on the permission when the local network is refused`() {
        rule.setContent {
            BingeTvTheme { TvHubBoard(state = HubUiState.Error(ConnectionHealth.LocalNetworkDenied), actions = TvHubActions({}, {}, {})) }
        }
        rule.waitForIdle()

        rule.onNode(hasText(string(GlueR.string.connect_local_network_allow_short)) and isFocusable()).assertIsFocused()
    }

    /** The plate's target is a different node once the problem changes in place, so focus is placed on it again. */
    @Test
    fun `focus follows the problem when it changes in place`() {
        rule.setContent { BingeTvTheme { TvHubBoard(state = state, actions = TvHubActions({}, {}, {})) } }
        rule.waitForIdle()
        rule.onNode(hasText(string(DesR.string.error_kind_retry)) and isFocusable()).assertIsFocused()

        state = ready(ConnectionHealth.CertificateRefused)
        rule.waitForIdle()

        rule.onNode(hasText(string(R.string.settings_edit_connection)) and isFocusable()).assertIsFocused()
    }

    /** Try again is removed and the permission takes its place, so focus must not stay on a sibling in the same plate. */
    @Test
    fun `focus moves to the permission when the problem becomes a refused local network`() {
        rule.setContent { BingeTvTheme { TvHubBoard(state = state, actions = TvHubActions({}, {}, {})) } }
        rule.waitForIdle()
        rule.onNode(hasText(string(DesR.string.error_kind_retry)) and isFocusable()).assertIsFocused()

        state = ready(ConnectionHealth.LocalNetworkDenied)
        rule.waitForIdle()

        rule.onNode(hasText(string(GlueR.string.connect_local_network_allow_short)) and isFocusable()).assertIsFocused()
    }

    private fun ready(health: ConnectionHealth) =
        HubUiState.Ready(
            server = HubServer("https://seerr.test", "Seerr", SeerrVariant.Seerr, null, false, 0),
            health = health,
            overview = HubOverview(loaded = true),
            downloading = emptyList(),
            bingeStatus = BingeStatus.Connected,
        )
}
