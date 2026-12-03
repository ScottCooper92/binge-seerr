package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.binge.designsystem.tv.focus.rememberTvOverlayCloser
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR

/**
 * A show's Seasons tab, open: the selected season's pill says where the server holds it beside its episode count, a read that failed stands in
 * the tab with a Try again that asks for the season again, and OK on an episode asks to request what is still open.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleSeasonsFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var retries = 0
    private var requested = 0
    private var fromEpisode = 0
    private var sheetOpen by mutableStateOf(false)
    private var closeSheet: () -> Unit = {}
    private val episodesFocus = FocusRequester()
    private val primaryFocus = FocusRequester()
    private var view by mutableStateOf(previewTitleView(seasons = previewSeasons(withStates = true)))

    private fun setPage() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions =
                        TvTitlePageActions(
                            onRequest = { requested++ },
                            onRequestFromEpisode = {
                                fromEpisode++
                                sheetOpen = true
                            },
                            onOpenTitle = {},
                            onRetryEpisodes = { retries++ },
                        ),
                    actionsFocus = primaryFocus,
                    episodesFocus = episodesFocus,
                    initialExpanded = true,
                    initialTabKey = "seasons",
                )
                if (sheetOpen) StandInSheet()
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun theSelectedSeasonSaysWhereTheServerHoldsIt() {
        setPage()

        assertTrue(composeTestRule.onAllNodes(hasText("episodes · Available", substring = true)).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun aSeasonReadThatFailedStandsInTheTabAndTryAgainAsksAgain() {
        view = previewTitleView(seasons = previewSeasons(failed = SeerrError.Unreachable))
        setPage()

        composeTestRule.onNode(hasText(string(UiR.string.action_try_again))).performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, retries)
    }

    @Test
    fun okOnAnEpisodeOfAShowWithSeasonsOpenAsksToRequestThem() {
        setPage()

        composeTestRule.onAllNodes(hasText("1") and hasClickAction()).onFirst().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, fromEpisode)
        assertEquals(0, requested)
    }

    @Test
    fun okOnAnEpisodeOfAShowWithNothingOpenAsksForNothing() {
        view = previewTitleView(request = null, seasons = previewSeasons(withStates = true))
        setPage()

        composeTestRule.onAllNodes(hasText("1") and hasClickAction()).onFirst().performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, requested)
    }

    /** The real flow: OK on a later episode opens a sheet over the page, and closing it through its closer returns to that episode. */
    @Test
    fun closingTheSheetAnEpisodeOpenedReturnsFocusToThatEpisode() {
        setPage()
        composeTestRule.onAllNodes(hasText("4") and hasClickAction()).onFirst().requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodes(hasText("4") and hasClickAction()).onFirst().performClick()
        composeTestRule.waitForIdle()
        assertTrue(sheetOpen)
        composeTestRule.runOnIdle { closeSheet() }
        composeTestRule.waitForIdle()

        assertTrue(!sheetOpen)
        composeTestRule.onAllNodes(hasText("4") and hasClickAction()).onFirst().assertIsFocused()
    }

    /** A stand-in for the request sheet: it takes focus when it opens and closes through the design system's closer, as the sheet does. */
    @Composable
    private fun StandInSheet() {
        val closer = rememberTvOverlayCloser(restoreTo = episodesFocus, onClose = { sheetOpen = false })
        val own = remember { FocusRequester() }
        closeSheet = closer::close
        Box(Modifier.size(SHEET_SIZE).focusRequester(own).focusable())
        LaunchedEffect(Unit) { own.requestFocus() }
    }
}

private val SHEET_SIZE = 40.dp
