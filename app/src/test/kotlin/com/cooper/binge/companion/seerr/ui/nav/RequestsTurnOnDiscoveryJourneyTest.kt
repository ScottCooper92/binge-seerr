package com.cooper.binge.companion.seerr.ui.nav

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.cooper.binge.companion.seerr.ui.HomeRoute
import com.cooper.binge.companion.seerr.ui.RequestsRoute
import com.cooper.binge.companion.seerr.ui.ShellRoute
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val PHONE = "w400dp-h800dp"
private const val REQUEST_ONLY = 32
private const val EMPTY_PAGE = """{"pageInfo":{"pages":0,"results":0},"results":[]}"""

/**
 * A viewer who can only request, with none made and Discovery off, opens Requests through the real nav host: the empty list offers Turn on
 * Discovery, and the tap brings the tabs back, as This app's Discovery row does.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = PHONE)
class RequestsTurnOnDiscoveryJourneyTest {
    @get:Rule
    internal val host = RealNavHostRule(this)

    @After
    fun flagOff() {
        NavHostActivity.discoveryEnabled = false
    }

    @Test
    fun `the empty own list offers Turn on Discovery, and the tap brings the tabs back`() {
        NavHostActivity.discoveryEnabled = false
        host.connect(permissions = REQUEST_ONLY)
        host.seerr.serve("GET /api/v1/request", EMPTY_PAGE)
        host.seerr.serve("GET /api/v1/request/count", """{"total":0,"movie":0,"tv":0,"pending":0,"processing":0}""")
        host.launch(HomeRoute)
        host.push(RequestsRoute)
        host.awaitShowing(host.string(UiR.string.requests_empty_own))

        host.compose.onNodeWithText(host.string(AdminR.string.requests_turn_on_discovery)).performClick()

        host.await("the shell, with its tabs") { host.stack().firstOrNull() == ShellRoute }
        assertTrue("Requests is still open above the shell: ${host.stack()}", host.stack().contains(RequestsRoute))

        host.back()

        host.await("the shell alone") { host.stack() == listOf(ShellRoute) }
        host.compose.onNodeWithTag("tab_settings").assertIsDisplayed()
    }
}
