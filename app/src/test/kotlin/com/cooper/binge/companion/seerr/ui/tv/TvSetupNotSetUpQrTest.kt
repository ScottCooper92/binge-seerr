package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The QR code to the server's own setup page appears for a server that is not set up, and on no other step. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvSetupNotSetUpQrTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private fun qr() = composeTestRule.onAllNodesWithContentDescription(string(R.string.setup_not_set_up_qr_description))

    @Test
    fun aServerThatIsNotSetUpOffersTheCode() {
        composeTestRule.setContent {
            BingeTvTheme { TvSetupScreen(ui = setupNotSetUp(SampleSetupServer.copy(setUp = false)), actions = NoSetupActions) }
        }
        composeTestRule.waitForIdle()
        qr().assertCountEquals(1)
        composeTestRule.onNodeWithText(string(R.string.setup_check_again)).assertIsDisplayed()
    }

    @Test
    fun aSignInStepDoesNotOfferIt() {
        composeTestRule.setContent {
            BingeTvTheme { TvSetupScreen(ui = setupSignIn(), actions = NoSetupActions) }
        }
        composeTestRule.waitForIdle()
        qr().assertCountEquals(0)
    }

    /** At the largest font scale Check again and Change server still sit wholly inside the window, beside the code. */
    @Test
    fun theActionsStayInsideTheWindowAtTheLargestFont() {
        composeTestRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = LARGEST_FONT_SCALE)) {
                BingeTvTheme { TvSetupScreen(ui = setupNotSetUp(SampleSetupServer.copy(setUp = false)), actions = NoSetupActions) }
            }
        }
        composeTestRule.waitForIdle()
        val window = composeTestRule.onRoot().getBoundsInRoot()
        listOf(R.string.setup_check_again, R.string.setup_change_server).forEach { label ->
            val bounds = composeTestRule.onNodeWithText(string(label)).getBoundsInRoot()
            assertTrue("${string(label)} starts inside the window", bounds.top >= window.top && bounds.left >= window.left)
            assertTrue("${string(label)} ends inside the window", bounds.bottom <= window.bottom && bounds.right <= window.right)
        }
    }

    private companion object {
        const val LARGEST_FONT_SCALE = 2f
    }
}
