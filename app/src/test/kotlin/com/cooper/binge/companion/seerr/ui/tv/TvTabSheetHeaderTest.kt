package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.issues.IssueDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvRequestServerState
import com.cooper.binge.companion.seerr.ui.tv.issues.NoIssueSheetActions
import com.cooper.binge.companion.seerr.ui.tv.issues.TvIssueSheet
import com.cooper.binge.companion.seerr.ui.tv.issues.issueCardPage
import com.cooper.binge.companion.seerr.ui.tv.issues.sampleIssueSheetState
import com.cooper.binge.companion.seerr.ui.tv.requests.TvDecisionActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestDecisionSheet
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.requestDetail
import com.cooper.binge.companion.seerr.util.requestItem
import com.cooper.binge.companion.seerr.util.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR

private const val SERVER = "Home Jellyseerr"
private const val CARD_PAGE = "report"

/**
 * The sheets the Requests and Issues tabs open start as the title page's sheets do: the server, the title and the year the card
 * already had, with no call for more. A page inside a sheet keeps its plain title.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTabSheetHeaderTest {
    @get:Rule
    val rule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val server = TvRequestServerState.Ready(SERVER, null)

    private fun issueSheet(
        page: String = "thread",
        initialStatus: SaveStatus = SaveStatus.Idle,
        state: IssueDetailUiState = sampleIssueSheetState(),
    ) {
        rule.setContent {
            BingeTvTheme {
                TvIssueSheet(
                    state = state,
                    actions = NoIssueSheetActions,
                    server = server,
                    initialPage = page,
                    initialStatus = initialStatus,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun anIssuesSheetStartsWithTheServerTheTitleAndTheYear() {
        issueSheet()

        rule.onNode(hasText(SERVER)).assertExists()
        rule.onNode(hasText("Severance")).assertExists()
        rule.onNode(hasText("2022")).assertExists()
    }

    @Test
    fun aPageInsideTheIssuesSheetKeepsItsPlainTitle() {
        issueSheet(page = issueCardPage(CARD_PAGE))

        rule.onNode(hasText(SERVER)).assertDoesNotExist()
    }

    @Test
    fun aDecisionSheetStartsWithTheServerTheTitleAndTheYear() {
        rule.setContent {
            BingeTvTheme {
                TvRequestDecisionSheet(
                    state =
                        RequestDetailUiState.Ready(
                            requestDetail(
                                item = requestItem(status = SeerrRequestStatusCode.Pending, title = "Heat", year = "1995"),
                                actions = RequestActions(canApprove = true, canDecline = true),
                            ),
                        ),
                    actions = TvDecisionActions(onDismiss = {}, onRetry = {}, onApprove = {}, onDecline = {}, onOpenTitle = {}),
                    server = server,
                )
            }
        }
        rule.waitForIdle()

        rule.onNode(hasText(SERVER)).assertExists()
        rule.onNode(hasText("Heat")).assertExists()
        rule.onNode(hasText("1995")).assertExists()
        rule.onNode(hasText(string(R.string.tv_detail_approve))).assertIsFocused()
    }

    /** The fullest sheet under a taller header: the failed save and Try again stay on screen, however large the text. */
    private fun assertErrorAndRetryOnScreen() {
        issueSheet(initialStatus = SaveStatus.Failed)
        val screen = rule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf(string(UiR.string.action_try_again), string(DesR.string.save_status_failed)).forEach {
            val bounds = rule.onNode(hasText(it)).fetchSemanticsNode().boundsInRoot
            assertTrue("$it at $bounds is outside $screen", bounds.top >= screen.top && bounds.bottom <= screen.bottom)
        }
    }

    @Test
    fun aFailedSaveAndItsRetryAreOnScreenAtNormalText() = assertErrorAndRetryOnScreen()

    @Test
    @Config(qualifiers = "w960dp-h540dp-television-xhdpi", fontScale = 1.3f)
    fun aFailedSaveAndItsRetryAreOnScreenAtLargeText() = assertErrorAndRetryOnScreen()

    @Test
    @Config(qualifiers = "w960dp-h540dp-television-xhdpi", fontScale = 2f)
    fun aFailedSaveAndItsRetryAreOnScreenAtTheLargestText() = assertErrorAndRetryOnScreen()
}
