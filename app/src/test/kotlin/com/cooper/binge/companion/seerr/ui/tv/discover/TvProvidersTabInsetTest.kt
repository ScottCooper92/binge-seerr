package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TOP_FADE_DP = 32

/** The Where to watch section starts below the detail page's top fade, so no logo's top is faded and the focus ring's top edge is not cut. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvProvidersTabInsetTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private fun show(view: TvTitleView) {
        composeTestRule.setContent { BingeTvTheme { Box { TvProvidersTab(view) } } }
        composeTestRule.waitForIdle()
    }

    @Test
    fun theFirstChipStartsBelowTheFadeWithRoomForItsRing() {
        show(previewTitleView(withProviders = true))

        val top = composeTestRule.onNodeWithText("Stream").getBoundsInRoot().top
        assertTrue("the chip starts at $top", top >= TOP_FADE_DP.dp)
    }

    @Test
    fun aLoneTiersHeaderStartsBelowTheFadeToo() {
        show(previewTitleView(withProviders = true, onlyBuy = true))

        val top = composeTestRule.onNodeWithText("Buy").getBoundsInRoot().top
        assertTrue("the header starts at $top", top >= TOP_FADE_DP.dp)
    }

    @Test
    fun aLoneTierIsNamedByItsHeaderWithNoChips() {
        show(previewTitleView(withProviders = true, onlyBuy = true))

        composeTestRule.onNodeWithText("Buy").assertExists()
        composeTestRule.onNodeWithText("Stream").assertDoesNotExist()
    }
}
