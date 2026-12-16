package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.discover.TitleKind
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
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val STATE_LABEL = "Requested"
private const val NOTICE = "Couldn't refresh this page"

/**
 * A title's page under a real D-pad: it draws the title's name, arrival lands on Request and OK asks for it, a title already requested rests
 * on its state and OK opens the sheet that explains it, a failed call is said in place with a Try again beside the state, a title with nothing
 * at all rests on its tabs, and a title in More like this opens that title.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitlePageFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val requests = mutableListOf<TvRequestAction>()
    private val opened = mutableListOf<TvTitleRef>()
    private var statuses = 0
    private var requestStatuses = 0
    private var retries = 0
    private var view by mutableStateOf(previewTitleView())
    private var notice by mutableStateOf<TvPageNotice?>(null)

    private fun setPage() {
        composeTestRule.setContent {
            BingeTvTheme {
                TvTitlePage(
                    view = view,
                    actions =
                        TvTitlePageActions(
                            onRequest = { requests += it },
                            onOpenTitle = { opened += it },
                            onStatus = { statuses++ },
                            onOpenRequestStatus = { requestStatuses++ },
                        ),
                    actionsFocus = remember { FocusRequester() },
                    notice = notice,
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun thePageDrawsTheTitlesName() {
        setPage()

        assertTrue(composeTestRule.onAllNodes(hasText(PREVIEW_TITLE_NAME)).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun aTitleWithOnlyANameStillDrawsIt() {
        view = previewBareTitleView()
        setPage()

        assertTrue(composeTestRule.onAllNodes(hasText(PREVIEW_TITLE_NAME)).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun arrivalLandsOnRequestAndOkAsksForIt() {
        setPage()

        composeTestRule.onNode(hasText("Request")).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(view.request?.label), requests.map { it.label })
        assertEquals(listOf(false), requests.map { it.fourK })
    }

    @Test
    fun aTitleWithNothingToRequestRestsOnItsFirstTab() {
        view = previewTitleView(request = null)
        setPage()

        composeTestRule.onNode(hasText(string(DiscoverR.string.title_page_details))).assertIsFocused()
        assertTrue(requests.isEmpty())
    }

    @Test
    fun aTitleInMoreLikeThisOpensThatTitle() {
        view = previewTitleView(request = null)
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(TvTitleRef(TitleKind.Movie, PREVIEW_SIMILAR_ID)), opened)
    }

    @Test
    fun aTitleThatIsAlreadyRequestedRestsOnItsStateAndOkOpensIt() {
        view = previewTitleView(request = null, status = TvStatusAction(STATE_LABEL))
        setPage()

        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, statuses)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun aFailedCallIsSaidInPlaceAndItsTryAgainIsOneStepFromTheState() {
        view = previewTitleView(request = null, status = TvStatusAction(STATE_LABEL))
        notice = TvPageNotice(NOTICE) { retries++ }
        setPage()

        composeTestRule.onNode(hasText(NOTICE, substring = true)).assertExists()
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
        val tryAgain = string(UiR.string.action_try_again)
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.onNode(hasText(tryAgain).or(hasContentDescription(tryAgain))).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
        assertEquals(0, statuses)
    }

    @Test
    fun aTryAgainThatClearsItsNoticeHandsFocusBackToTheState() {
        view = previewTitleView(request = null, status = TvStatusAction(STATE_LABEL))
        notice =
            TvPageNotice(NOTICE) {
                retries++
                notice = null
            }
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
        composeTestRule.onNode(hasText(NOTICE, substring = true)).assertDoesNotExist()
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }

    @Test
    fun aRequestWithAnotherVersionOpenKeepsArrivalOnTheRequestAndItsStatusIsOneStepAlong() {
        view = previewTitleView(request = TvRequestAction("Request in 4K", fourK = true), requestStatus = TvStatusAction("Failed"))
        setPage()

        composeTestRule.onNode(hasText("Request in 4K")).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionRight)
        composeTestRule.onNode(hasText("Failed")).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, requestStatuses)
        assertTrue(requests.isEmpty())
        assertEquals(0, statuses)
    }

    @Test
    fun aTitleWithNothingLeftToAskForKeepsOneActionAndNoSecondStatus() {
        view = previewTitleView(request = null, status = TvStatusAction(STATE_LABEL), requestStatus = TvStatusAction("Failed"))
        setPage()

        composeTestRule.onNode(hasText("Failed")).assertDoesNotExist()
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }
}
