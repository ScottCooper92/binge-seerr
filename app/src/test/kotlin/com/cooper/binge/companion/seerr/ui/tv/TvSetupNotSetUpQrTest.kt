package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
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
}
