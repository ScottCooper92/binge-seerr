package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.hasText
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.hubs.DiscoverHubUiState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The hub stays on its skeleton until its hero is ready, then shows its hero (#3091). Rows that are in with the hero still on its
 * way do not draw: the hero would drop in above them and push each one down. A server with no hero shows its rows alone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvHubHeroArrivalTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var state: DiscoverHubUiState by mutableStateOf(readyState(hero = emptyList(), heroPlace = true))

    private val extras = FakeTitleExtras()

    private fun setHub() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            BingeTvTheme {
                TvDiscoverHub(
                    tab = HubTab.Movies,
                    state = state,
                    onRetry = {},
                    onOpenTitle = {},
                    extras = extras.state,
                    onNeedExtras = extras::onNeed,
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(FRAME_MILLIS)
    }

    private fun move(to: DiscoverHubUiState) {
        state = to
        Snapshot.sendApplyNotifications()
        composeTestRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
    }

    private fun shows(text: String) = composeTestRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun rowsWithTheHeroOnItsWayStayOnTheSkeleton() {
        setHub()

        assertFalse("no card draws ahead of the hero", shows(FIRST_CARD))
        assertFalse("and no hero yet", shows(HERO_NAME))
    }

    @Test
    fun theHeroIsThereOnTheFirstFrameTheHubLeavesLoading() {
        setHub()

        move(readyState())

        assertTrue("the hero is there on the first frame the hub leaves loading", shows(HERO_NAME))
    }

    @Test
    fun aServerWithNoHeroShowsItsRowsAlone() {
        setHub()

        move(readyState(hero = emptyList(), heroPlace = false))

        assertTrue(shows(FIRST_CARD))
        assertFalse(shows(HERO_NAME))
    }

    private companion object {
        const val HERO_NAME = "Hero Movie"
        const val FIRST_CARD = "Movie $POPULAR_FIRST"
        const val FRAME_MILLIS = 100L
        const val SETTLE_MILLIS = 1_000L
    }
}
