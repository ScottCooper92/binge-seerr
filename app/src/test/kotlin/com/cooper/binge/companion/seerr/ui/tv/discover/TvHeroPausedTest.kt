package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.tv.LocalTvHeroPaused
import com.cooper.binge.companion.seerr.ui.tv.TvTab
import com.cooper.binge.companion.seerr.ui.tv.TvTabShell
import com.cooper.binge.companion.seerr.ui.tv.TvTopBarAccount
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The hub's hero holds still while something is drawn over it. The hub reads [LocalTvHeroPaused], and the shell provides it for a sheet,
 * the account menu, a top layer and a see-all page, none of which moves focus the way the design system's `overlayOpen` does.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvHeroPausedTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var paused by mutableStateOf(false)
    private var sheetOpen by mutableStateOf(false)
    private var overlayOpen by mutableStateOf(false)
    private var seen = false

    private fun twoHeroes() = readyState(hero = listOf(hero(), hero().copy(tmdbId = SECOND_HERO_ID, name = SECOND_HERO)))

    private val extras = FakeTitleExtras()

    private fun setHub() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            BingeTvTheme {
                CompositionLocalProvider(LocalTvHeroPaused provides paused) {
                    TvDiscoverHub(tab = HubTab.Movies, state = twoHeroes(), onRetry = {
                    }, onOpenTitle = {}, extras = extras.state, onNeedExtras = extras::onNeed)
                }
            }
        }
        composeTestRule.mainClock.advanceTimeBy(100)
    }

    // The clock is manual, so the write is applied and a frame drawn before time moves on.
    private fun holdHero(value: Boolean) {
        paused = value
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeByFrame()
    }

    private fun shows(name: String) = composeTestRule.onAllNodes(hasText(name)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun aPausedHeroHoldsAcrossMoreThanOneIntervalAndAdvancesOnceResumed() {
        setHub()
        holdHero(true)
        composeTestRule.mainClock.advanceTimeBy(HOLD_MILLIS)
        assertTrue("the first hero still shows", shows("Hero Movie"))
        assertFalse("the second has not come", shows(SECOND_HERO))

        holdHero(false)
        composeTestRule.mainClock.advanceTimeBy(RESUME_MILLIS)

        assertTrue("the second hero comes once nothing is over the hub", shows(SECOND_HERO))
    }

    private fun setShell() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTabShell(
                    tab = TvTab.Movies,
                    tabs = listOf(TvTab.Movies),
                    home = TvTab.Movies,
                    onSelectTab = {},
                    sheetOpen = sheetOpen,
                    onOpenSheet = {},
                    onCloseSheet = {},
                    account = TvTopBarAccount(name = "Ada Lovelace", avatarUrl = null),
                    contentRequester = remember { FocusRequester() },
                    overlayOpen = overlayOpen,
                ) {
                    Column {
                        seen = LocalTvHeroPaused.current
                        Box(Modifier.size(1.dp))
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun theShellPausesTheHeroForEachLayerItDrawsOverThePage() {
        setShell()
        assertFalse("nothing is over the page", seen)

        overlayOpen = true
        composeTestRule.waitForIdle()
        assertTrue("a see-all page is over the page", seen)

        overlayOpen = false
        sheetOpen = true
        composeTestRule.waitForIdle()
        assertTrue("the Settings sheet is over the page", seen)

        sheetOpen = false
        composeTestRule.waitForIdle()
        assertFalse("and it is not once they close", seen)
    }

    @Test
    fun theShellPausesTheHeroWhileTheAccountMenuIsOpen() {
        setShell()
        assertFalse("the menu is closed", seen)

        // Focus starts on a tab, as the design system's own test does, so the avatar's focus is a change the menu reports.
        composeTestRule.onNodeWithContentDescription(string(R.string.shell_tab_movies)).requestFocus()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Account").requestFocus()
        composeTestRule.waitForIdle()

        assertTrue("the account menu is open over the page", seen)
    }

    private companion object {
        const val SECOND_HERO_ID = 9001
        const val SECOND_HERO = "Second Movie"
        const val HOLD_MILLIS = 20_000L
        const val RESUME_MILLIS = 9_000L
    }
}
