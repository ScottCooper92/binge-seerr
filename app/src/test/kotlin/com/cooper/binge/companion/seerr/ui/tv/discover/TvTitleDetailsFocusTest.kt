package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isFocused
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The page's Details tab under a real D-pad, as the app's view fills it: the genres and keywords are the tab's focus stops, a chip opens what
 * it names, the facts below are plain text the remote reads past without stopping on them, and ↑ from the first row passes on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleDetailsFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()

    private fun setPage() {
        val view =
            previewTitleView(
                request = null,
                genres = previewChips("Drama", "Thriller", onClick = { opened += "genre $it" }),
                keywords = previewChips("Road trip", "Heist", onClick = { opened += "keyword $it" }),
                withRatings = true,
            )
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}),
                    actionsFocus = remember { FocusRequester() },
                    initialExpanded = true,
                    initialTabKey = "details",
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun focusedOn(text: String) = composeTestRule.onNode(isFocused() and hasText(text)).assertExists()

    @Test
    fun theChipsAreTheFocusStopsAndTheGenreRowComesFirst() {
        setPage()

        focusedOn("Drama")
        composeTestRule.pressOnRoot(Key.DirectionRight)
        focusedOn("Thriller")
        composeTestRule.pressOnRoot(Key.DirectionLeft)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        focusedOn("Road trip")
        composeTestRule.pressOnRoot(Key.DirectionUp)
        focusedOn("Drama")
    }

    @Test
    fun aGenreChipAndAKeywordChipOpenWhatTheyName() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf("genre Drama", "keyword Heist"), opened)
    }

    @Test
    fun theFactsAreReadableTextAndNeitherLinkNorFocusStop() {
        setPage()

        composeTestRule.onAllNodes(hasText("One Studio, Another") and isFocusable()).assertCountEquals(0)
        composeTestRule.onAllNodes(hasText("Released") and isFocusable()).assertCountEquals(0)
    }
}
