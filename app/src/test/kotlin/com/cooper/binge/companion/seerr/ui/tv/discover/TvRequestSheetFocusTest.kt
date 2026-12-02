package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.requests.MediaInstance
import com.cooper.binge.companion.seerr.ui.requests.MediaRecord
import com.cooper.binge.companion.seerr.ui.requests.ModerationEvent
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestSummary
import com.cooper.binge.companion.seerr.ui.tv.TvActionRun
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestDetailActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPages
import com.cooper.binge.companion.seerr.ui.tv.tvBackOnKeyUp
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardAndroidComposeRule
import com.cooper.binge.companion.seerr.util.isFocusableLeaf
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
import com.binge.designsystem.R as DesR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val STATE_LABEL = "Pending"

/**
 * The title's request sheet under a real D-pad: the status sheet lists a row per request, each opening its own page in the same stack. Back
 * from a page returns to its row, Back from a confirm returns to the action that opened it, closing the sheet returns focus to the
 * primary, and a request that goes takes its page with it, leaving focus on the list.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvRequestSheetFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val events = MutableSharedFlow<ModerationEvent>(extraBufferCapacity = 1)
    private var closed = 0
    private var surfaceBacks = 0
    private var blocks = 0
    private var removes = 0
    private var changed = 0
    private var requests by mutableStateOf(listOf(summary(2, "ben"), summary(1, "ana")))

    private fun summary(
        id: Int,
        by: String,
    ) = RequestSummary(id, SeerrRequestStatusCode.Pending, by, null, false, emptyList())

    private fun setPage() {
        val actions = RequestActions(canApprove = true, canDecline = true, canBlock = true, canRemove = true)
        val media =
            MediaRecord(
                mediaId = 9,
                isTv = false,
                instances = listOf(MediaInstance(false, SeerrMediaStatusCode.Available, null, null, null)),
                canSetStatus = true,
                canClearData = false,
                canDeleteFiles = false,
            )
        composeTestRule.setContent {
            BingeTvTheme {
                // The surface the title page is drawn in: Back is sent on the key's release, and the surface's own handler sits under the sheet's.
                BackHandler { surfaceBacks++ }
                val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                // Forwarded here whatever the SDK is, as on a device where the platform does not dispatch the back itself.
                Box(Modifier.tvBackOnKeyUp(forward = true) { dispatcher?.onBackPressed() }) {
                    var open by remember { mutableStateOf(false) }
                    val focus = remember { FocusRequester() }
                    val run = remember { TvActionRun() }
                    TvTitlePage(
                        view = previewTitleView(request = null, status = TvStatusAction(STATE_LABEL), facts = emptyList()),
                        actions = TvTitlePageActions(onRequest = {}, onOpenTitle = {}, onStatus = { open = true }),
                        actionsFocus = focus,
                    )
                    if (open) {
                        TvStatusOverlay(
                            facts =
                                TvStatusFacts(
                                    title = "Heat",
                                    state = TitleState.Requested,
                                    canRequest = true,
                                    requestCount = requests.size,
                                    fourKOpen = false,
                                    remainingOpen = false,
                                    mayUnblock = false,
                                    requests = requests,
                                ),
                            restoreTo = focus,
                            onRow = {},
                            onClosed = {
                                closed++
                                open = false
                            },
                            onChanged = { changed++ },
                            requestPage = { page, nav ->
                                TvRequestPages(
                                    page = page,
                                    nav = nav,
                                    state =
                                        RequestDetailUiState.Ready(
                                            requestDetail(item = requestItem(id = page.requestId), actions = actions, media = media),
                                        ),
                                    events = events,
                                    given =
                                        TvRequestDetailActions(
                                            onBack = nav.pop,
                                            onRetry = {},
                                            onOpenInBinge = null,
                                            onApprove = {},
                                            onRetryRequest = {},
                                            onDecline = {},
                                            onRemove = { removes++ },
                                            onBlock = { blocks++ },
                                            onSetMediaStatus = { _, _, _ -> },
                                        ),
                                    run = run,
                                    onChanged = { changed++ },
                                )
                            },
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        press(Key.DirectionCenter)
    }

    @Test
    fun theSheetOpensOnTheNewestRequestsRow() {
        setPage()

        row("ben").assertIsFocused()
        row("ana").assertExists()
    }

    @Test
    fun aRequestsRowOpensItsPageAndBackReturnsToTheRow() {
        setPage()
        row("ana").requestFocus()

        press(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()

        pressBack()
        row("ana").assertIsFocused()
        assertEquals(0, closed)
    }

    @Test
    fun backKeyFromARequestsPageReturnsToItsRowAndClosesNothing() {
        setPage()
        row("ana").requestFocus()
        press(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()

        press(Key.Back)

        row("ana").assertIsFocused()
        assertEquals(0, closed)
        assertEquals(0, surfaceBacks)
    }

    @Test
    fun backKeyFromMarkAsReturnsToTheRequestsPageOnItsRow() {
        setPage()
        press(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as)).requestFocus()
        press(Key.DirectionCenter)

        press(Key.Back)

        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as)).assertIsFocused()
        assertEquals(0, closed)
        assertEquals(0, surfaceBacks)
    }

    @Test
    fun backFromAConfirmReturnsToTheActionThatOpenedIt() {
        setPage()
        press(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_remove)).requestFocus()
        press(Key.DirectionCenter)

        composeTestRule.onNodeWithText(string(DesR.string.action_cancel)).performClick()
        composeTestRule.waitForIdle()

        assertEquals(0, removes)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_remove)).assertIsFocused()
    }

    @Test
    fun aConfirmedBlockRunsAndTheSheetStaysOnTheRequestsPage() {
        setPage()
        press(Key.DirectionCenter)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_block)).requestFocus()
        press(Key.DirectionCenter)

        composeTestRule
            .onAllNodes(hasText(string(R.string.tv_detail_block)) and isFocusableLeaf())
            .filterToOne(hasAnyAncestor(isDialog()))
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, blocks)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_remove)).assertExists()
    }

    @Test
    fun closingTheSheetReturnsFocusToThePrimary() {
        setPage()

        pressBack()

        assertEquals(1, closed)
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }

    @Test
    fun aRequestThatGoesTakesItsPageWithItAndFocusLandsOnTheList() {
        setPage()
        press(Key.DirectionCenter)

        requests = requests.filterNot { it.id == 2 }
        events.tryEmit(ModerationEvent.Removed)
        composeTestRule.waitForIdle()

        assertEquals(1, changed)
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertDoesNotExist()
        row("ben").assertDoesNotExist()
        row("ana").assertIsFocused()
    }

    private fun row(who: String): SemanticsNodeInteraction = composeTestRule.onNode(hasText(who) and isFocusableLeaf())

    private fun press(key: Key) {
        composeTestRule.onRoot().performKeyInput { pressKey(key) }
        composeTestRule.waitForIdle()
    }

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }
}
