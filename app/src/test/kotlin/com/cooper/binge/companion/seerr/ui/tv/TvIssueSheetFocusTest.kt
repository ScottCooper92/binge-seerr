package com.cooper.binge.companion.seerr.ui.tv

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.SaveStatus
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.issues.IssueDetailEvent
import com.cooper.binge.companion.seerr.ui.issues.IssueDetailUiState
import com.cooper.binge.companion.seerr.ui.issues.IssueItem
import com.cooper.binge.companion.seerr.ui.issues.IssueStatus
import com.cooper.binge.companion.seerr.ui.requests.IssueType
import com.cooper.binge.companion.seerr.ui.requests.RequestMediaType
import com.cooper.binge.companion.seerr.ui.requests.WatchChoice
import com.cooper.binge.companion.seerr.ui.requests.WatchVerb
import com.cooper.binge.companion.seerr.ui.tv.issues.TvIssueSheet
import com.cooper.binge.companion.seerr.ui.tv.issues.TvIssueSheetActions
import com.cooper.binge.companion.seerr.ui.tv.issues.sampleIssueSheetState
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.isFocusableLeaf
import com.cooper.binge.companion.seerr.util.string
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val REPORT = "The English subtitles drift"
private const val GRACE = "Thanks, I can see it too"
private const val MINE = "Swapped the subtitles"
private const val GRACE_ID = 101
private const val MINE_ID = 102

/**
 * The issue sheet under a real D-pad. Focus arrives on the report, Down walks the rows in the order the sheet lists them, and Left
 * closes the sheet from any of them. A page a card or row opens hands focus back to it on Back.
 * A deleted comment hands focus to the card after it, else the one before, else the reply row. Deletes ask first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvIssueSheetFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf<IssueDetailUiState>(sampleIssueSheetState())
    private var dismissals = 0
    private var toggles = 0
    private var issueDeletes = 0
    private var opened = 0
    private val openChoice = WatchChoice("Jellyfin", WatchVerb.Open, Intent("test.OPEN"))
    private var openedInBinge = 0
    private var retries = 0
    private val events = MutableSharedFlow<IssueDetailEvent>(extraBufferCapacity = 1)
    private val commentDeletes = mutableListOf<Int>()

    @Test
    fun focusArrivesOnTheReport() {
        setSheet()

        card(REPORT).assertIsFocused()
    }

    /** The sheet opens on its loading line, as it does from the board; once the issue arrives, focus moves to the report. */
    @Test
    fun focusMovesToTheReportOnceTheIssueLoads() {
        val loaded = state
        state = IssueDetailUiState.Loading
        setSheet()

        state = loaded
        composeTestRule.waitForIdle()
        composeTestRule.settleShellHandOff()

        card(REPORT).assertIsFocused()
    }

    /**
     * A row seeded from the board whose load then fails has no thread to show, so it shows the failure with Retry, focused,
     * rather than a loading line that never ends (#1583). Retry asks for the issue again.
     */
    @Test
    fun aSeededIssueThatFailsToLoadOffersRetry() {
        val item = issueItem()
        state = IssueDetailUiState.Seeded(item)
        setSheet()
        row(AdminR.string.tv_loading).assertIsFocused()

        state = IssueDetailUiState.Seeded(item, error = SeerrError.Unreachable)
        composeTestRule.waitForIdle()
        composeTestRule.settleShellHandOff()

        row(UiR.string.action_try_again).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals(1, retries)
    }

    @Test
    fun downWalksTheRowsInTheOrderTheSheetListsThem() {
        setSheet(bingeAnswers = true)
        card(REPORT).assertIsFocused()

        val order =
            listOf(
                R.string.tv_issue_reply_on_phone,
                AdminR.string.issue_action_resolve,
                openInJellyfin(),
                AdminR.string.request_open_binge,
                AdminR.string.issue_delete,
            )
        order.forEach { label ->
            composeTestRule.pressOnRoot(Key.DirectionDown)
            if (label is Int) row(label).assertIsFocused() else button(label as String).assertIsFocused()
        }
    }

    @Test
    fun leftOnAnActionRowClosesTheSheet() {
        setSheet(bingeAnswers = true)
        button(AdminR.string.issue_delete).requestFocus()
        composeTestRule.waitForIdle()

        composeTestRule.pressOnRoot(Key.DirectionLeft)

        assertEquals(1, dismissals)
    }

    @Test
    fun resolveKeepsFocusAsItsLabelChanges() {
        setSheet()
        button(AdminR.string.issue_action_resolve).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        val ready = state as IssueDetailUiState.Ready
        state = ready.copy(detail = ready.detail.copy(item = ready.detail.item.copy(status = IssueStatus.Resolved)))
        composeTestRule.waitForIdle()

        button(AdminR.string.issue_action_reopen).assertIsFocused()
    }

    /** The fullest sheet, with both hand-offs: a failed write and its Try again are on screen, and focus stays where it was. */
    @Test
    fun aFailedActionOnTheFullestSheetShowsItsErrorAndRetryOnScreen() {
        setSheet(bingeAnswers = true, initialStatus = SaveStatus.Failed)

        val screen = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf(
            hasText(string(UiR.string.action_try_again)) and isFocusableLeaf(),
            hasText(string(DesR.string.save_status_failed)),
        ).forEach {
            val bounds = composeTestRule.onNode(it).fetchSemanticsNode().boundsInRoot
            assertTrue("$bounds outside $screen", bounds.top >= screen.top && bounds.bottom <= screen.bottom)
        }
        card(REPORT).assertIsFocused()
    }

    @Test
    fun cancellingTheDeleteReturnsToTheDeleteRow() {
        setSheet()
        button(AdminR.string.issue_delete).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule
            .onAllNodes(hasText(string(DesR.string.action_cancel)) and isFocusableLeaf())
            .filterToOne(hasAnyAncestor(isDialog()))
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.waitForIdle()

        assertEquals(0, issueDeletes)
        button(AdminR.string.issue_delete).assertIsFocused()
    }

    @Test
    fun leftOnACardClosesTheSheet() {
        setSheet()
        card(REPORT).assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionLeft)

        assertEquals(1, dismissals)
    }

    @Test
    fun theReportOpensItsPageAndBackReturnsToIt() {
        setSheet()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        row(R.string.tv_issue_edit_on_phone).assertExists()
        composeTestRule.pressBack()
        composeTestRule.settleShellHandOff()

        card(REPORT).assertIsFocused()
    }

    @Test
    fun replyOnYourPhoneShowsTheCodeAndBackReturnsToTheRow() {
        setSheet()
        row(R.string.tv_issue_reply_on_phone).requestFocus()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNode(hasText(string(R.string.tv_issue_phone_body, "Seerr"))).assertExists()
        composeTestRule.pressBack()
        composeTestRule.settleShellHandOff()

        row(R.string.tv_issue_reply_on_phone).assertIsFocused()
    }

    /** Two pages deep and back: each Back lands on the row or card that opened the page it leaves. */
    @Test
    fun editingACommentOnThePhoneComesBackToTheRowThenTheCard() {
        setSheet()
        card(MINE).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        row(R.string.tv_issue_edit_on_phone).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule.pressBack()
        composeTestRule.settleShellHandOff()
        row(R.string.tv_issue_edit_on_phone).assertIsFocused()
        composeTestRule.pressBack()
        composeTestRule.settleShellHandOff()

        card(MINE).assertIsFocused()
    }

    @Test
    fun aDeletedCommentHandsFocusToTheCardAfterIt() {
        assertDeletingLandsOn(GRACE_ID, card = GRACE, landsOn = { card(MINE) })
    }

    @Test
    fun theLastCommentDeletedHandsFocusToTheCardBeforeIt() {
        assertDeletingLandsOn(MINE_ID, card = MINE, landsOn = { card(GRACE) })
    }

    @Test
    fun theOnlyCommentDeletedHandsFocusToTheReplyRow() {
        val ready = sampleIssueSheetState()
        state = ready.copy(detail = ready.detail.copy(comments = ready.detail.comments.filter { it.id == MINE_ID }))

        assertDeletingLandsOn(MINE_ID, card = MINE, landsOn = { row(R.string.tv_issue_reply_on_phone) })
    }

    @Test
    fun deletingTheIssueAsksFirst() {
        setSheet()
        button(AdminR.string.issue_delete).requestFocus()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        assertEquals(0, issueDeletes)
        confirm(AdminR.string.issue_delete)

        assertEquals(1, issueDeletes)
    }

    @Test
    fun resolveRunsAtOnce() {
        setSheet()
        button(AdminR.string.issue_action_resolve).requestFocus()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, toggles)
    }

    @Test
    fun openInTheMediaServerOpensIt() {
        setSheet()
        button(openInJellyfin()).requestFocus()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, opened)
    }

    @Test
    fun openInBingeOpensIt() {
        setSheet(bingeAnswers = true)
        button(AdminR.string.request_open_binge).requestFocus()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, openedInBinge)
    }

    /** Binge is offered only where it would answer: there is no browser on a television to fall back to. */
    @Test
    fun whereBingeWouldNotAnswerThereIsNoBingeRow() {
        setSheet()

        composeTestRule.onAllNodes(hasText(string(AdminR.string.request_open_binge))).assertCountEquals(0)
    }

    @Test
    fun withNoAppToOpenThereIsNoOpenRow() {
        setSheet(appInstalled = false)

        composeTestRule.onAllNodes(hasText(openInJellyfin())).assertCountEquals(0)
    }

    private fun assertDeletingLandsOn(
        commentId: Int,
        card: String,
        landsOn: () -> SemanticsNodeInteraction,
    ) {
        setSheet()
        card(card).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        row(AdminR.string.issue_delete_comment).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        confirm(AdminR.string.issue_delete_comment)
        assertEquals(listOf(commentId), commentDeletes)

        val ready = state as IssueDetailUiState.Ready
        state = ready.copy(detail = ready.detail.copy(comments = ready.detail.comments.filterNot { it.id == commentId }))
        composeTestRule.waitForIdle()
        composeTestRule.settleShellHandOff()

        landsOn().assertIsFocused()
    }

    private fun failAResolve() {
        setSheet()
        button(AdminR.string.issue_action_resolve).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(IssueDetailEvent.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()
    }

    private fun pressTryAgain() {
        button(UiR.string.action_try_again).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.waitForIdle()
    }

    /** Try again hands focus to the action's own row in the press, so it is never on another row while the retry is held open. */
    @Test
    fun tryAgainPutsFocusOnTheActionsRowAtOnceAndWhileTheRetrySaves() {
        failAResolve()
        pressTryAgain()

        assertEquals(2, toggles)
        button(AdminR.string.issue_action_resolve).assertIsFocused()
    }

    @Test
    fun aRetryThatWorksLeavesFocusOnTheRowWhoseLabelChanges() {
        failAResolve()
        pressTryAgain()

        val ready = state as IssueDetailUiState.Ready
        state = ready.copy(detail = ready.detail.copy(item = ready.detail.item.copy(status = IssueStatus.Resolved)))
        events.tryEmit(IssueDetailEvent.IssueResolved)
        composeTestRule.waitForIdle()

        button(AdminR.string.issue_action_reopen).assertIsFocused()
    }

    @Test
    fun aRetryThatFailsAgainLeavesFocusOnTheActionsRow() {
        failAResolve()
        pressTryAgain()
        events.tryEmit(IssueDetailEvent.Failed(SeerrError.Unreachable))
        composeTestRule.waitForIdle()

        button(AdminR.string.issue_action_resolve).assertIsFocused()
    }

    @Test
    fun resolvingDirectlyKeepsFocusOnItsRow() {
        setSheet()
        button(AdminR.string.issue_action_resolve).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(IssueDetailEvent.IssueResolved)
        composeTestRule.waitForIdle()

        button(AdminR.string.issue_action_resolve).assertIsFocused()
    }

    private fun setSheet(
        appInstalled: Boolean = true,
        bingeAnswers: Boolean = false,
        initialStatus: SaveStatus = SaveStatus.Idle,
    ) {
        composeTestRule.setContent {
            BingeTvTheme {
                TvIssueSheet(
                    state = state,
                    initialStatus = initialStatus,
                    events = events,
                    actions =
                        TvIssueSheetActions(
                            onDismiss = { dismissals++ },
                            onRetry = { retries++ },
                            onToggleStatus = { toggles++ },
                            onDeleteIssue = { issueDeletes++ },
                            onDeleteComment = { commentDeletes += it },
                            onOpenInMediaServer = if (appInstalled) tvWatchHandOff(listOf(openChoice)) { opened++ } else null,
                            onOpenInBinge = if (bingeAnswers) ({ openedInBinge++ }) else null,
                        ),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.settleShellHandOff()
    }

    private fun issueItem() =
        IssueItem(
            id = 100,
            tmdbId = 100,
            mediaType = RequestMediaType.Tv,
            title = "Severance",
            posterUrl = null,
            year = "2022",
            type = IssueType.Subtitles,
            status = IssueStatus.Open,
            reportedBy = "ana",
            reportedById = 3,
            commentCount = 0,
            createdAtMillis = null,
            updatedAtMillis = null,
            problem = REPORT,
            problemSeason = 1,
            problemEpisode = 4,
        )

    private fun openInJellyfin() = string(UiR.string.open_in_named, "Jellyfin")

    private fun card(text: String) =
        composeTestRule.onNode(
            isFocusableLeaf() and hasText(text, substring = true) and !hasAnyAncestor(isDialog()),
        )

    private fun row(label: Int) =
        composeTestRule.onNode(
            isFocusableLeaf() and (hasText(string(label)) or hasAnyDescendant(hasText(string(label)))),
        )

    private fun button(label: Int) = button(string(label))

    private fun button(label: String) =
        composeTestRule.onNode(isFocusableLeaf() and (hasContentDescription(label) or hasText(label) or hasAnyDescendant(hasText(label))))

    /** Presses the confirm answer on the open dialog, not the row or button of the same name that opened it. */
    private fun confirm(label: Int) {
        composeTestRule
            .onAllNodes(hasText(string(label)) and isFocusableLeaf())
            .filterToOne(hasAnyAncestor(isDialog()))
            .requestFocus()
            .performKeyInput { pressKey(Key.DirectionCenter) }
        composeTestRule.waitForIdle()
    }
}
