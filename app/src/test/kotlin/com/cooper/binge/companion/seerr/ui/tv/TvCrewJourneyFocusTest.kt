package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.binge.designsystem.tv.template.TvAvatarGridPage
import com.binge.designsystem.tv.template.TvAvatarGridState
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCrewRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.crewGrid
import com.cooper.binge.companion.seerr.ui.tv.discover.previewCrewCredits
import com.cooper.binge.companion.seerr.ui.tv.discover.previewTitleView
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TITLE_ID = 1
private const val CREW_TAB_PEOPLE = 4
private const val SECOND_SECTION_FIRST_PERSON = 2

/**
 * A title's whole crew on the real overlay host, with the title page and the grid as the app draws them and only the view models and
 * the person's page stood in for, under a real D-pad: the end of the Crew tab opens the crew over the title, a person opens above that,
 * and Back walks down one level at a time, returning each time to the card that opened the page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvCrewJourneyFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref, owned) },
                    crewEntry = { _, _ -> CrewStandIn(owned) },
                    personEntry = { _, _ -> },
                    gridEntry = {},
                ) {}
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun TitleStandIn(
        ref: TvTitleRef,
        owned: TvOverlayStack,
    ) {
        TvTitlePage(
            view = previewTitleView(request = null, withCrew = true),
            actions =
                TvTitlePageActions(
                    onRequest = {},
                    onOpenTitle = owned::open,
                    onSeeAllCrew = { owned.openCrew(ref.kind, ref.tmdbId) },
                ),
            actionsFocus = remember(ref) { FocusRequester() },
        )
    }

    @Composable
    private fun CrewStandIn(owned: TvOverlayStack) {
        val grid = remember { crewGrid(previewCrewCredits(), listOf("Directing", "Writing", "Sound")) }
        TvAvatarGridPage(
            heading = "Crew",
            state = TvAvatarGridState.Ready(grid.items),
            onItemClick = { key -> grid.personId(key)?.let(owned::openPerson) },
        )
    }

    private fun top(): NavKey = composeTestRule.runOnUiThread { stack.backStack.last() }

    private fun back() {
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
    }

    /** Down to the tabs, along to Crew (Details, Cast, Crew), into its strip and past its people to the See all card. */
    private fun openTheCrewFromTheTitle() {
        composeTestRule.runOnUiThread { stack.openTitle(TitleKind.Movie, TITLE_ID) }
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        repeat(CREW_TAB_PEOPLE) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    @Test
    fun seeAllAtTheEndOfTheCrewTabOpensTheWholeCrewOverTheTitle() {
        setHost()

        openTheCrewFromTheTitle()

        assertEquals(TvCrewRef(TitleKind.Movie, TITLE_ID), top())
    }

    @Test
    fun backWalksFromAPersonToTheSameCellThenToSeeAllThenToTheTitle() {
        setHost()
        openTheCrewFromTheTitle()
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals(TvPersonRef(SECOND_SECTION_FIRST_PERSON), top())

        back()
        assertEquals("Back closes the person onto the crew", TvCrewRef(TitleKind.Movie, TITLE_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the cell the person was opened from", TvPersonRef(SECOND_SECTION_FIRST_PERSON), top())

        back()
        back()
        assertEquals("Back closes the crew onto the title", TvTitleRef(TitleKind.Movie, TITLE_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on See all, where the crew was opened from", TvCrewRef(TitleKind.Movie, TITLE_ID), top())
    }
}
