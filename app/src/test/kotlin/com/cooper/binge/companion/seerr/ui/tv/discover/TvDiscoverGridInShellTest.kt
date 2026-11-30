package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.grid.DiscoverSort
import com.cooper.binge.companion.seerr.discover.sliders.HubTab
import com.cooper.binge.companion.seerr.ui.tv.BoardInShell
import com.cooper.binge.companion.seerr.ui.tv.StandInPage
import com.cooper.binge.companion.seerr.ui.tv.TOP_LAYER_TAG
import com.cooper.binge.companion.seerr.ui.tv.TvDestination
import com.cooper.binge.companion.seerr.ui.tv.TvPageWithOverlay
import com.cooper.binge.companion.seerr.ui.tv.press
import com.cooper.binge.companion.seerr.ui.tv.pressBack
import com.cooper.binge.companion.seerr.ui.tv.settleShellHandOff
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A tile's grid over a hub in the real shell, with a title's page over the bar as the shell draws it: a title opened from the grid
 * closes back onto the grid and the cell it was opened from, and Back from the grid returns to the tile that opened it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvDiscoverGridInShellTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val titles = mutableListOf<Int>()
    private var gridOpen by mutableStateOf(false)
    private var titleOpen by mutableStateOf(false)

    private fun setShell() {
        composeTestRule.setContent {
            BingeTvTheme {
                BoardInShell(
                    destination = TvDestination.Hub,
                    overlay = null,
                    topLayer = if (titleOpen) ({ StandInPage({ titleOpen = false }, TOP_LAYER_TAG) }) else null,
                    onCloseTopLayer = { titleOpen = false },
                ) {
                    TvPageWithOverlay(
                        overlay =
                            if (gridOpen) {
                                {
                                    BackHandler { gridOpen = false }
                                    TvDiscoverGridPage(
                                        kind = TitleKind.Movie,
                                        state = gridReady(),
                                        defaultSort = DiscoverSort.PopularityDesc,
                                        actions =
                                            TvDiscoverGridActions(
                                                onApply = { _, _ -> },
                                                onClearAll = {},
                                                onRetry = {},
                                                onLoadMore = {},
                                                onOpenTitle = {
                                                    titles += it.tmdbId
                                                    titleOpen = true
                                                },
                                            ),
                                    )
                                }
                            } else {
                                null
                            },
                    ) {
                        TvDiscoverHub(
                            tab = HubTab.Movies,
                            state = readyState(hero = emptyList()),
                            onRetry = {},
                            onOpenTitle = {},
                            onOpenTile = { _, _ -> gridOpen = true },
                            overlayOpen = gridOpen,
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun aTitleOpenedFromTheGridClosesBackOntoTheSameCellAndBackReturnsToTheSameTile() {
        setShell()
        composeTestRule.press(Key.DirectionDown)
        composeTestRule.press(Key.DirectionCenter)
        assertEquals("OK on the tile opens its grid", true, gridOpen)
        composeTestRule.press(Key.DirectionRight)
        composeTestRule.press(Key.DirectionDown)
        composeTestRule.press(Key.DirectionCenter)
        val opened = titles.single()
        composeTestRule.onNodeWithTag(TOP_LAYER_TAG).assertIsDisplayed()

        composeTestRule.pressBack()
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the title and leaves the grid", true to false, gridOpen to titleOpen)
        composeTestRule.press(Key.DirectionCenter)
        assertEquals("OK lands on the cell the title was opened from", listOf(opened, opened), titles)

        composeTestRule.pressBack()
        composeTestRule.pressBack()
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the grid", false, gridOpen)
        composeTestRule.press(Key.DirectionCenter)
        assertEquals("OK lands on the tile again, which opens the same grid", true, gridOpen)
    }
}
