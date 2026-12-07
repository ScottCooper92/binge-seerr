package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.handoff.ReportTitleUiState
import com.cooper.binge.companion.seerr.ui.requests.IssueReport
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

private const val STATE_LABEL = "Available"

/**
 * The report page of the status sheet under a real D-pad: Report opens it on the message field, Send waits for text, a failed send shows
 * its cause and a Try again that can be pressed, a sent report shows Close, and Back returns to the Report row.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleReportPageFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf<ReportTitleUiState>(ReportTitleUiState.Ready("Hero Movie", is4k = false, mediaId = 5))
    private val sends = mutableListOf<String>()
    private var retries = 0
    private var closed = 0

    private val facts =
        TvStatusFacts(
            title = "Hero Movie",
            state = TitleState.Available,
            canRequest = true,
            requestCount = 1,
            fourKOpen = false,
            remainingOpen = false,
            mayUnblock = false,
            report = TvReportTarget("movie", 1),
        )

    private fun setPage() {
        composeTestRule.setContent {
            BingeTvTheme {
                var open by remember { mutableStateOf(false) }
                val focus = remember { FocusRequester() }
                TvTitlePage(
                    view = previewTitleView(request = null, status = TvStatusAction(STATE_LABEL), facts = emptyList()),
                    actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}, onStatus = { open = true }),
                    actionsFocus = focus,
                )
                if (open) {
                    TvStatusOverlay(
                        facts = facts,
                        restoreTo = focus,
                        onRow = {},
                        onClosed = {
                            closed++
                            open = false
                        },
                        reportPage = { _, rows, onClose ->
                            TvReportPageContent(
                                state = state,
                                rows = rows,
                                onSend = { _, message -> sends += message },
                                onRetry = { retries++ },
                                onClose = onClose,
                            )
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun openReport() {
        setPage()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNode(hasText(string(UiR.string.issue_report_title))).assertExists()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    // The remote lands on the field's frame; the input inside takes focus only once select is pressed.
    private fun messageFrame() =
        composeTestRule.onNode(
            hasContentDescription(string(UiR.string.issue_report_message)) and isFocusable() and !hasSetTextAction(),
        )

    private fun tryAgain() = composeTestRule.onNode(hasText(string(UiR.string.action_try_again)) and isFocusable())

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    @Test
    fun reportOpensOnTheMessageFieldAndSendWaitsForText() {
        openReport()

        messageFrame().assertIsFocused()
        composeTestRule.onNode(hasText(string(UiR.string.issue_report_send))).assertIsNotEnabled()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("No sound")
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText(string(UiR.string.issue_report_send))).assertIsEnabled()
    }

    @Test
    fun aFailedSendSaysSoWithNoSecondRetryAndSendIsTheRetry() {
        openReport()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("No sound")
        state = ReportTitleUiState.Ready("Hero Movie", is4k = false, mediaId = 5, report = IssueReport.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText(string(UiR.string.issue_report_send_failed))).assertExists()
        composeTestRule.onNode(hasText(string(SeerrError.Unreachable.messageRes()))).assertExists()
        tryAgain().assertDoesNotExist()
        composeTestRule.onNode(hasText(string(UiR.string.issue_report_send)) and isFocusable()).performClick()
        assertEquals(listOf("No sound"), sends)
    }

    @Test
    fun aSendInFlightSaysSendingAndStaysFocusable() {
        openReport()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("No sound")
        state = ReportTitleUiState.Ready("Hero Movie", is4k = false, mediaId = 5, report = IssueReport.Sending)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText(string(UiR.string.issue_report_send))).assertDoesNotExist()
        composeTestRule.onNode(hasText(string(UiR.string.issue_report_sending)) and isFocusable()).assertIsEnabled()
    }

    @Test
    fun aFailedCheckRestsOnTryAgainAndOkRunsTheCheckAgain() {
        state = ReportTitleUiState.Error(SeerrError.Unreachable)
        openReport()

        tryAgain().assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, retries)
    }

    @Test
    fun aSentReportShowsCloseAndCloseLeavesTheSheet() {
        openReport()
        state = ReportTitleUiState.Ready("Hero Movie", is4k = false, mediaId = 5, report = IssueReport.Sent)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText(string(UiR.string.issue_report_sent))).assertExists()
        composeTestRule.onNode(hasText(string(DiscoverR.string.report_title_close))).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, closed)
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }

    @Test
    fun backReturnsToTheReportRowAndLeavesTheSheetOpen() {
        openReport()

        pressBack()

        assertEquals(0, closed)
        composeTestRule.onNode(hasText(string(UiR.string.issue_report_title))).assertIsFocused()
    }
}
