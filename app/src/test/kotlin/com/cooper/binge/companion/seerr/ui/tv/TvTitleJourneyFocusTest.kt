package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.binge.designsystem.tv.template.TvKeyword
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.ui.tv.discover.PREVIEW_SIMILAR_ID
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitleRef
import com.cooper.binge.companion.seerr.ui.tv.discover.previewTitleView
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val FIRST_TITLE_ID = 1
private const val LINKED_TITLE_ID = 7
private const val LINK_TEXT = "dragon"
private const val DOWNS_TO_REACH_A_LINK = 5

/**
 * A title opened from More like this, on the real overlay host with the title page as the app draws it and only its view model stood in
 * for, under a real D-pad: the card opens its title over the page, Back returns to the page and to the same card, and Back past the first
 * title returns to where it all started.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleJourneyFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private lateinit var stack: TvOverlayStack
    private var withLink = false

    private fun setHost() {
        composeTestRule.setContent {
            BingeTvTheme {
                val owned = viewModel<TvOverlayStack>()
                stack = owned
                TvOverlayHost(
                    stack = owned,
                    titleEntry = { ref -> TitleStandIn(ref, owned) },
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
            view = previewTitleView(request = null, keywords = if (withLink) listOf(keywordChip(owned)) else emptyList()),
            actions = TvTitlePageActions(onRequest = {}, onOpenTitle = owned::open),
            actionsFocus = remember(ref) { FocusRequester() },
        )
    }

    /** A keyword chip that opens a title over the page, as the real ones open a grid. */
    private fun keywordChip(owned: TvOverlayStack) = TvKeyword(LINK_TEXT, onClick = { owned.openTitle(TitleKind.Movie, LINKED_TITLE_ID) })

    private fun linkHasFocus() =
        composeTestRule
            .onAllNodes(hasText(LINK_TEXT))
            .fetchSemanticsNodes()
            .any { it.config.getOrNull(SemanticsProperties.Focused) == true }

    private fun top(): NavKey = composeTestRule.runOnUiThread { stack.backStack.last() }

    private fun openTitle() {
        composeTestRule.runOnUiThread { stack.openTitle(TitleKind.Movie, FIRST_TITLE_ID) }
        composeTestRule.waitForIdle()
    }

    /** Down onto the tabs, along to More like this, Down into its strip, then along it by [cards] and OK. */
    private fun openSimilar(cards: Int) {
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        repeat(cards) { composeTestRule.pressOnRoot(Key.DirectionRight) }
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    @Test
    fun aCardInMoreLikeThisOpensItsTitleOverThePage() {
        setHost()
        openTitle()

        openSimilar(cards = 0)

        assertEquals(TvTitleRef(TitleKind.Movie, PREVIEW_SIMILAR_ID), top())
        assertEquals("the page, then the title over the shell", 3, composeTestRule.runOnUiThread { stack.backStack.size })
    }

    @Test
    fun backReturnsToThePageAndTheSameCard() {
        setHost()
        openTitle()
        openSimilar(cards = 1)
        val second = TvTitleRef(TitleKind.Movie, PREVIEW_SIMILAR_ID + 1)
        assertEquals(second, top())

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()

        assertEquals(TvTitleRef(TitleKind.Movie, FIRST_TITLE_ID), top())
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals("OK lands on the card the title was opened from", second, top())
    }

    @Test
    fun backPastTheFirstTitleReturnsToTheShell() {
        setHost()
        openTitle()
        openSimilar(cards = 0)

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()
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
    fun backFromAKeywordChipOnTheDetailsTabLandsOnThatChip() {
        withLink = true
        setHost()
        openTitle()
        val link = composeTestRule.onNode(hasText(LINK_TEXT))
        // Down from the first tab into the Details tab, and on until the link has focus: the page's own scrolling comes first.
        repeat(DOWNS_TO_REACH_A_LINK) {
            if (!linkHasFocus()) composeTestRule.pressOnRoot(Key.DirectionDown)
        }
        link.assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals(TvTitleRef(TitleKind.Movie, LINKED_TITLE_ID), top())

        composeTestRule.pressOnRoot(Key.Back)
        composeTestRule.settleShellHandOff()

        assertEquals(TvTitleRef(TitleKind.Movie, FIRST_TITLE_ID), top())
        link.assertIsFocused()
    }
}
