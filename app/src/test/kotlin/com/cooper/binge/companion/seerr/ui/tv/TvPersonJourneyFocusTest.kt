package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasText
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_PERSON_FIRST_MOVIE_ID
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_PERSON_NAME
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonCredits
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonPage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonView
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.previewPersonCredits
import com.cooper.binge.companion.seerr.ui.tv.discover.previewPersonView
import com.cooper.binge.companion.seerr.ui.tv.discover.previewTitleView
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val CAST_FIRST_PERSON_ID = 0
private const val FIRST_TITLE_ID = 1
private const val MAX_BACKS = 4

/**
 * A person's page on the real overlay host, with the title page and the person page as the app draws them and only their view models stood
 * in for, under a real D-pad: a cast member opens their page, a credit on it opens a title over it, and Back walks down one level at a
 * time, returning each time to the card that opened the page, with the chain three deep (title, person, title) and across a recreate.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvPersonJourneyFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack
    private val personState = mutableStateOf<TvPersonView>(previewPersonView())

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref, owned) },
                    personEntry = { _, _ -> PersonStandIn(owned) },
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
            view = previewTitleView(request = null),
            actions = TvTitlePageActions(onRequest = {}, onOpenTitle = owned::open, onOpenPerson = owned::open),
            actionsFocus = remember(ref) { FocusRequester() },
        )
    }

    @Composable
    private fun PersonStandIn(owned: TvOverlayStack) {
        TvPersonPage(
            view = personState.value,
            onOpenCredit = { key -> owned.openTitle(TitleKind.Movie, key.substringAfter('-').toInt()) },
        )
    }

    /** A name is in the page's tree; it need not be on screen, since a page scrolls its band away to rest on its first row. */
    private fun assertDrawn(text: String) {
        assertTrue("'$text' is on the page", composeTestRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty())
    }

    private fun top(): NavKey = composeTestRule.runOnUiThread { stack.backStack.last() }

    private fun openTitle() {
        composeTestRule.runOnUiThread { stack.openTitle(TitleKind.Movie, FIRST_TITLE_ID) }
        composeTestRule.waitForIdle()
    }

    private fun openFirstCastMember() {
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    /** The page rests on its tab row: Right to Credits, Down to open the page onto the tab, Down into it, which stops on the chips when there are any, and Down to the list. */
    private fun intoCredits(chips: Boolean = true) {
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        if (chips) composeTestRule.pressOnRoot(Key.DirectionDown)
    }

    @Test
    fun aCastMemberOpensTheirPageOverTheTitle() {
        setHost()
        openTitle()

        openFirstCastMember()

        assertEquals(TvPersonRef(CAST_FIRST_PERSON_ID), top())
        assertDrawn(PREVIEW_PERSON_NAME)
    }

    @Test
    fun backFromThePersonReturnsToTheTitleAndTheSameCastMember() {
        setHost()
        openTitle()
        openFirstCastMember()

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()

        assertEquals(TvTitleRef(TitleKind.Movie, FIRST_TITLE_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the cast member the page was opened from", TvPersonRef(CAST_FIRST_PERSON_ID), top())
    }

    @Test
    fun aCreditOpensItsTitleOverThePersonAndBackWalksDownThreeLevels() {
        setHost()
        openTitle()
        openFirstCastMember()

        intoCredits()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val credit = top()
        assertEquals(TvTitleRef(TitleKind.Movie, PREVIEW_PERSON_FIRST_MOVIE_ID), credit)
        assertEquals("title, person, title over the shell", 4, composeTestRule.runOnUiThread { stack.backStack.size })

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the credit's title onto the person", TvPersonRef(CAST_FIRST_PERSON_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the credit it was opened from", credit, top())

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        // The page was left open onto its credits, so Back first closes what it was left in (the list, then the open page) before it closes the person.
        repeat(MAX_BACKS) {
            if (top() == TvPersonRef(CAST_FIRST_PERSON_ID)) {
                composeTestRule.pressOnRoot(Key.Back)
                composeTestRule.settleShellHandOff()
            }
        }
        assertEquals("Back closes the person onto the first title", TvTitleRef(TitleKind.Movie, FIRST_TITLE_ID), top())

        // The title page closes the content of a tab it was left in, then the tab, then itself, so Back is pressed until it has.
        repeat(3) {
            if (top() != TvShellRoute) {
                composeTestRule.pressOnRoot(Key.Back)
                composeTestRule.settleShellHandOff()
            }
        }
        assertEquals(TvShellRoute, top())
    }

    @Test
    fun aPersonWithOnlyFilmsHasNoChipsAndOkOnTheListOpensTheFirstCredit() {
        personState.value = previewPersonView(credits = TvPersonCredits.Ready(previewPersonCredits(shows = 0)))
        setHost()
        composeTestRule.runOnUiThread { stack.openPerson(CAST_FIRST_PERSON_ID) }
        composeTestRule.waitForIdle()

        intoCredits(chips = false)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(TvTitleRef(TitleKind.Movie, PREVIEW_PERSON_FIRST_MOVIE_ID), top())
    }

    @Test
    fun aPersonKnownOnlyByNameStillRestsOnTheirTabsAndHasNoCreditsTab() {
        personState.value = previewPersonView(withPortrait = false, bare = true, credits = TvPersonCredits.Ready(emptyList()))
        setHost()
        composeTestRule.runOnUiThread { stack.openPerson(CAST_FIRST_PERSON_ID) }
        composeTestRule.waitForIdle()

        assertDrawn(PREVIEW_PERSON_NAME)
        assertDrawn("Biography")
        assertTrue(
            "no Credits tab where there is nothing to list",
            composeTestRule.onAllNodes(hasText("Credits")).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun creditsThatFailedKeepThePersonAndTheirTabOffersTheRetry() {
        var retries = 0
        personState.value = previewPersonView(credits = TvPersonCredits.Failed(SeerrError.Unreachable, onRetry = { retries++ }))
        setHost()
        composeTestRule.runOnUiThread { stack.openPerson(CAST_FIRST_PERSON_ID) }
        composeTestRule.waitForIdle()
        assertDrawn(PREVIEW_PERSON_NAME)

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun theTitleAndThePersonOverItSurviveTheActivityBeingRecreated() {
        setHost()
        openTitle()
        openFirstCastMember()

        composeTestRule.scenario.recreate()
        setHost()

        assertEquals(TvPersonRef(CAST_FIRST_PERSON_ID), top())
        assertDrawn(PREVIEW_PERSON_NAME)
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertTrue("and the title is under it", top() is TvTitleRef)
    }
}
