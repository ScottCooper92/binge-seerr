package com.cooper.binge.companion.seerr.ui.nav

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrAuth
import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import com.cooper.binge.companion.seerr.ui.HomeRoute
import com.cooper.binge.companion.seerr.ui.SettingsRoute
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val PHONE = "w400dp-h800dp"

/**
 * Disconnect from Settings, the way the user takes it, through the real nav host (#2856). A session sign-in ends on the server first, and
 * a server that is slow to answer must not leave the app on a Settings page for a server it is leaving: Settings pops at the tap,
 * and setup shows once the connection is cleared.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = PHONE)
class SettingsDisconnectJourneyTest {
    @get:Rule
    internal val host = RealNavHostRule(this)

    @Test
    fun `Disconnect with a logout that hangs still pops Settings, and setup shows once the connection is cleared`() {
        host.connect()
        val session = SeerrAuth.Session("connect.sid=s3ss10n", userId = 1)
        val address = "${host.seerr.server.url("/")}"
        host.save(SeerrCredentials(address, session))
        host.settleRestore()
        val logout = host.seerr.serveHeld("POST /api/v1/auth/logout")
        host.launch(HomeRoute, SettingsRoute)
        host.awaitShowing(host.string(R.string.hub_disconnect))
        assertNotNull("signed in before the tap", host.savedCredentials())

        host.compose
            .onNodeWithText(host.string(R.string.hub_disconnect))
            .performScrollTo()
            .performClick()
        host.awaitShowing(host.string(R.string.hub_disconnect_confirm_title))
        host.compose
            .onAllNodesWithText(host.string(R.string.hub_disconnect))
            .onLast()
            .performClick()

        host.await("Settings off the stack") { SettingsRoute !in host.stack() }
        host.await("the logout at the server") { host.seerr.count("POST", "/api/v1/auth/logout") == 1 }
        assertNotNull("the connection stays until the logout is answered or times out", host.savedCredentials())

        logout.release()

        host.awaitShowing(host.string(R.string.setup_try_demo))
        host.await("the saved connection cleared") { host.savedCredentials() == null }
        assertNull(host.savedCredentials())
    }
}
