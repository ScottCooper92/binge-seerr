package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.ModerationEvent
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDetail
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.tv.requests.TvDecisionActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestDecisionSheet
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.requestDetail
import com.cooper.binge.companion.seerr.util.requestItem
import com.cooper.binge.companion.seerr.util.string
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

/**
 * A pending request's decision sheet under a real D-pad: it opens on Approve, Decline asks first on a page of the sheet whose Back
 * returns to Decline, and a decision's answer stands in place of a snackbar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvRequestDecisionSheetFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val events = MutableSharedFlow<ModerationEvent>(extraBufferCapacity = 1)
    private var approves = 0
    private var declines = 0
    private var dismissed = 0
    private lateinit var shown: MutableState<RequestDetail>

    private fun detailWith(actions: RequestActions) =
        requestDetail(item = requestItem(status = SeerrRequestStatusCode.Pending), actions = actions)

    private fun setSheet(actions: RequestActions = RequestActions(canApprove = true, canDecline = true)) {
        shown = mutableStateOf(detailWith(actions))
        composeTestRule.setContent {
            BingeTvTheme {
                TvRequestDecisionSheet(
                    state = RequestDetailUiState.Ready(shown.value),
                    events = events,
                    actions =
                        TvDecisionActions(
                            onDismiss = { dismissed++ },
                            onRetry = {},
                            onApprove = { approves++ },
                            onDecline = { declines++ },
                            onOpenTitle = {},
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun theSheetNamesWhoAskedAndOpensOnApprove() {
        setSheet()

        composeTestRule.onNode(hasText("ana")).assertExists()
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()
        composeTestRule.onNodeWithText(string(AdminR.string.request_open_title)).assertExists()
    }

    @Test
    fun upFromApproveReachesTheDetailsCardAndDownReturnsToApprove() {
        setSheet()

        composeTestRule.pressOnRoot(Key.DirectionUp)
        composeTestRule.onNode(hasText("ana") and isFocusable()).assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()
    }

    @Test
    fun aRequesterWhoCannotDecideSeesOnlyOpenTitle() {
        setSheet(RequestActions())

        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(R.string.tv_detail_decline)).assertDoesNotExist()
        composeTestRule.onNodeWithText(string(AdminR.string.request_open_title)).assertIsFocused()
    }

    @Test
    fun approveRunsAndItsAnswerStaysInThePage() {
        setSheet()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(ModerationEvent.Approved)
        composeTestRule.waitForIdle()

        assertEquals(1, approves)
        assertEquals("nothing closed: the answer is read in place", 0, dismissed)
    }

    /** Try again hands focus to Approve, the row of the action, in the press: not the card above it, while the retry is held open. */
    @Test
    fun tryAgainPutsFocusOnApproveWhileTheRetrySavesAndAfterItFailsAgain() {
        setSheet()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(ModerationEvent.BlockFailed)
        composeTestRule.waitForIdle()

        val tryAgain = composeTestRule.onNode(hasText(string(UiR.string.action_try_again)) and isFocusable())
        focus(tryAgain)
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.waitForIdle()
        assertEquals(2, approves)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()

        events.tryEmit(ModerationEvent.BlockFailed)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()
    }

    @Test
    fun declineAsksFirstAndBackReturnsToTheDeclineRow() {
        setSheet()
        focus(composeTestRule.onNodeWithText(string(R.string.tv_detail_decline)))

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(AdminR.string.request_decline_confirm_title)).assertExists()
        assertEquals("asking sent nothing", 0, declines)

        pressBack()
        composeTestRule.onNodeWithText(string(R.string.tv_detail_decline)).assertIsFocused()
        assertEquals(0, dismissed)
    }

    @Test
    fun confirmingTheDeclineSendsItAndReturnsToThePage() {
        setSheet()
        focus(composeTestRule.onNodeWithText(string(R.string.tv_detail_decline)))
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, declines)
        composeTestRule.onNodeWithText(string(AdminR.string.request_decline_confirm_title)).assertDoesNotExist()
    }

    @Test
    fun aDeclineThatLandsLeavesFocusOnTheRowThatRemains() {
        setSheet()
        focus(composeTestRule.onNodeWithText(string(R.string.tv_detail_decline)))
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionDown)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule.runOnUiThread { shown.value = detailWith(RequestActions()) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(AdminR.string.request_open_title)).assertIsFocused()
    }

    @Test
    fun backClosesTheSheet() {
        setSheet()

        pressBack()

        assertEquals(1, dismissed)
    }

    private fun focus(node: SemanticsNodeInteraction) {
        node.requestFocus()
        composeTestRule.waitForIdle()
    }

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }
}
