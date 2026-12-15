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
import com.binge.designsystem.tv.template.TvCollectionPage
import com.binge.designsystem.tv.template.TvCollectionPageState
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_COLLECTION_FIRST_ID
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_COLLECTION_ID
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_COLLECTION_NAME
import com.cooper.binge.companion.seerr.ui.tv.discover.TvCollectionRef
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.previewCollectionReady
import com.cooper.binge.companion.seerr.ui.tv.discover.previewCollectionView
import com.cooper.binge.companion.seerr.ui.tv.discover.previewTitleView
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val FIRST_TITLE_ID = 1

/**
 * A collection's page on the real overlay host, with the title page and the collection page as the app draws them and only their view
 * models stood in for, under a real D-pad: the end of a film's collection strip opens the collection, a film on it opens that film above
 * it, and Back walks down one level at a time, returning each time to the card that opened the page, three deep and across a recreate.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvCollectionJourneyFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack
    private val collectionState = mutableStateOf<TvCollectionPageState>(previewCollectionReady())

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref, owned) },
                    collectionEntry = { _, closer -> CollectionStandIn(closer, owned) },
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
            view = previewTitleView(request = null, collection = previewCollectionView()),
            actions = TvTitlePageActions(onRequest = {}, onOpenTitle = owned::open, onOpenCollection = owned::open),
            actionsFocus = remember(ref) { FocusRequester() },
        )
    }

    @Composable
    private fun CollectionStandIn(
        closer: TvOverlayCloser,
        owned: TvOverlayStack,
    ) {
        TvCollectionPage(
            state = collectionState.value,
            closer = closer,
            onPartClick = { _, item -> owned.openTitle(TitleKind.Movie, item.key.substringAfter('-').toInt()) },
            extras = { null },
            onNeedExtras = {},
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

    /** Down to the tabs, along to Collection (Details, Cast, Collection), into its strip and past its three films to the See all card. */
    private fun openTheCollectionFromTheTitle() {
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        repeat(previewCollectionView().parts.size) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    @Test
    fun theEndOfTheStripOpensTheCollectionOverTheTitle() {
        setHost()
        openTitle()

        openTheCollectionFromTheTitle()

        assertEquals(TvCollectionRef(PREVIEW_COLLECTION_ID), top())
        assertDrawn(PREVIEW_COLLECTION_NAME)
    }

    @Test
    fun backFromTheCollectionReturnsToTheTitleAndTheSameCard() {
        setHost()
        openTitle()
        openTheCollectionFromTheTitle()

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()

        assertEquals(TvTitleRef(TitleKind.Movie, FIRST_TITLE_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the card the page was opened from", TvCollectionRef(PREVIEW_COLLECTION_ID), top())
    }

    @Test
    fun aFilmOpensOverTheCollectionAndBackWalksDownThreeLevels() {
        setHost()
        openTitle()
        openTheCollectionFromTheTitle()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        val film = top()
        assertEquals(TvTitleRef(TitleKind.Movie, PREVIEW_COLLECTION_FIRST_ID), film)
        assertEquals("title, collection, title over the shell", 4, composeTestRule.runOnUiThread { stack.backStack.size })

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the film onto the collection", TvCollectionRef(PREVIEW_COLLECTION_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the film it was opened from", film, top())

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertEquals("Back closes the collection onto the first title", TvTitleRef(TitleKind.Movie, FIRST_TITLE_ID), top())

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
    fun aCollectionWithNoOverviewRestsOnItsRow() {
        collectionState.value = previewCollectionReady(withBackdrop = false, withPoster = false, withOverview = false)
        setHost()
        composeTestRule.runOnUiThread { stack.openCollection(PREVIEW_COLLECTION_ID) }
        composeTestRule.waitForIdle()

        assertDrawn(PREVIEW_COLLECTION_NAME)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals("OK on the row's first film opens it", TvTitleRef(TitleKind.Movie, PREVIEW_COLLECTION_FIRST_ID), top())
    }

    @Test
    fun aPageThatFailedRestsOnItsRetryAndOkAsksAgain() {
        var retries = 0
        collectionState.value = TvCollectionPageState.Failed(TvFailure(ErrorKind.Network), onRetry = { retries++ })
        setHost()
        composeTestRule.runOnUiThread { stack.openCollection(PREVIEW_COLLECTION_ID) }
        composeTestRule.waitForIdle()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun theTitleAndTheCollectionOverItSurviveTheActivityBeingRecreated() {
        setHost()
        openTitle()
        openTheCollectionFromTheTitle()

        composeTestRule.scenario.recreate()
        setHost()

        assertEquals(TvCollectionRef(PREVIEW_COLLECTION_ID), top())
        assertDrawn(PREVIEW_COLLECTION_NAME)
        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
        assertTrue("and the title is under it", top() is TvTitleRef)
    }
}
