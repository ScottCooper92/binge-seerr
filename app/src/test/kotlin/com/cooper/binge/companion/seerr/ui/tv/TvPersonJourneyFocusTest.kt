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
import com.binge.designsystem.ErrorKind
import com.binge.designsystem.tv.component.TvFailure
import com.binge.designsystem.tv.focus.TvOverlayCloser
import com.binge.designsystem.tv.template.TvHubItem
import com.binge.designsystem.tv.template.TvHubRow
import com.binge.designsystem.tv.template.TvHubRowFailure
import com.binge.designsystem.tv.template.TvPersonPage
import com.binge.designsystem.tv.template.TvPersonPageState
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_PERSON_FIRST_MOVIE_ID
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_PERSON_NAME
import com.cooper.binge.companion.seerr.ui.tv.discover.TvPersonRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.previewPersonReady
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
    private val personState = mutableStateOf<TvPersonPageState>(previewPersonReady())

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref, owned) },
                    personEntry = { _, closer -> PersonStandIn(closer, owned) },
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
    private fun PersonStandIn(
        closer: TvOverlayCloser,
        owned: TvOverlayStack,
    ) {
        TvPersonPage(
            state = personState.value,
            closer = closer,
            onCreditClick = { _, _, item -> owned.openTitle(TitleKind.Movie, item.key.substringAfter('-').toInt()) },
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

        composeTestRule.pressOnRoot(Key.DirectionDown)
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
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the person onto the first title", TvTitleRef(TitleKind.Movie, FIRST_TITLE_ID), top())

        // The title page closes a strip it was left in before it closes itself, so Back is pressed until it has.
        repeat(2) {
            if (top() != TvShellRoute) {
                composeTestRule.pressOnRoot(Key.Back)
                composeTestRule.settleShellHandOff()
            }
        }
        assertEquals(TvShellRoute, top())
    }

    @Test
    fun aPersonWithNoBiographyRestsOnTheirFirstRowAndOkOpensIt() {
        personState.value = previewPersonReady(withPortrait = false, withBiography = false)
        setHost()
        composeTestRule.runOnUiThread { stack.openPerson(CAST_FIRST_PERSON_ID) }
        composeTestRule.waitForIdle()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(
            "OK opens the first credit, which is where first focus rests",
            TvTitleRef(TitleKind.Movie, PREVIEW_PERSON_FIRST_MOVIE_ID),
            top(),
        )
    }

    @Test
    fun aPageThatFailedRestsOnItsRetryAndOkAsksAgain() {
        var retries = 0
        personState.value = TvPersonPageState.Failed(TvFailure(ErrorKind.Network), onRetry = { retries++ })
        setHost()
        composeTestRule.runOnUiThread { stack.openPerson(CAST_FIRST_PERSON_ID) }
        composeTestRule.waitForIdle()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun creditsThatFailedKeepThePersonAndTheirRowOffersTheRetry() {
        var retries = 0
        val failure = TvHubRowFailure("Not loaded", "Retry", { retries++ })
        val failed = TvHubRow<TvHubItem>("credits", "Appears in", emptyList(), failure = failure)
        personState.value = previewPersonReady(credits = listOf(failed))
        setHost()
        composeTestRule.runOnUiThread { stack.openPerson(CAST_FIRST_PERSON_ID) }
        composeTestRule.waitForIdle()
        assertDrawn(PREVIEW_PERSON_NAME)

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
