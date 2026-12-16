package com.cooper.binge.companion.seerr.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
import com.cooper.binge.companion.seerr.ui.requests.DetailDownload
import com.cooper.binge.companion.seerr.ui.requests.MediaInstance
import com.cooper.binge.companion.seerr.ui.requests.MediaRecord
import com.cooper.binge.companion.seerr.ui.requests.ModerationEvent
import com.cooper.binge.companion.seerr.ui.requests.RequestActions
import com.cooper.binge.companion.seerr.ui.requests.RequestDestination
import com.cooper.binge.companion.seerr.ui.requests.RequestDetailUiState
import com.cooper.binge.companion.seerr.ui.requests.RequestSummary
import com.cooper.binge.companion.seerr.ui.requests.SeasonState
import com.cooper.binge.companion.seerr.ui.tv.discover.TvStatusAction
import com.cooper.binge.companion.seerr.ui.tv.discover.TvStatusFacts
import com.cooper.binge.companion.seerr.ui.tv.discover.TvStatusOverlay
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePage
import com.cooper.binge.companion.seerr.ui.tv.discover.TvTitlePageActions
import com.cooper.binge.companion.seerr.ui.tv.discover.previewTitleView
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestDetailActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPageName
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPageNav
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestPages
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

private const val STATE_LABEL = "Pending"

/** The cards of a handled show with a download: its facts, its seasons and what is downloading. */
private const val CARDS = 3

/**
 * A request's page in the title sheet, with its facts on a details card: the page opens on its first action and not on the card, Up from
 * there reaches the card and Down comes back, a page with no action rests on the card, and Back from a page an action opened returns to it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvRequestFactsCardFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val events = MutableSharedFlow<ModerationEvent>(extraBufferCapacity = 1)
    private var closed = 0
    private var detail by mutableStateOf(pending(RequestActions(canApprove = true, canDecline = true, canRemove = true)))

    private fun pending(
        actions: RequestActions,
        marksAs: Boolean = true,
    ) = requestDetail(
        item = requestItem(id = 1, status = SeerrRequestStatusCode.Pending),
        actions = actions,
        destination = RequestDestination("Radarr", "Ultra-HD", "/movies/4k", listOf("kids")),
    ).copy(
        media = if (marksAs) mediaRecord() else null,
        seasons = listOf(SeasonState(1, "Season 1", 8, SeerrMediaStatusCode.Available)),
        downloads = listOf(DetailDownload("Heat 4K", 0.5f, 1_000_000L, 12)),
    )

    private fun mediaRecord() =
        MediaRecord(
            mediaId = 9,
            isTv = false,
            instances = listOf(MediaInstance(false, SeerrMediaStatusCode.Available, null, null, null)),
            canSetStatus = true,
            canClearData = false,
            canDeleteFiles = false,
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
                        facts =
                            TvStatusFacts(
                                title = "Heat",
                                state = TitleState.Requested,
                                canRequest = true,
                                requestCount = 1,
                                fourKOpen = false,
                                remainingOpen = false,
                                mayUnblock = false,
                                requests = listOf(RequestSummary(1, SeerrRequestStatusCode.Pending, "ana", null, false, emptyList())),
                            ),
                        restoreTo = focus,
                        onRow = {},
                        onClosed = {
                            closed++
                            open = false
                        },
                        startRequestId = 1,
                        requestPage = { page, nav -> Page(page, nav) },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
    }

    @Composable
    private fun ColumnScope.Page(
        page: TvRequestPageName,
        nav: TvRequestPageNav,
    ) {
        val run = remember { TvActionRun() }
        TvRequestPages(
            page = page,
            nav = nav,
            state = RequestDetailUiState.Ready(detail),
            events = events,
            given =
                TvRequestDetailActions(
                    onRetry = {},
                    onOpenInBinge = null,
                    onApprove = {},
                    onRetryRequest = {},
                    onDecline = {},
                    onRemove = {},
                    onBlock = {},
                    onSetMediaStatus = { _, _, _ -> },
                ),
            run = run,
            onChanged = {},
        )
    }

    private fun factsCard() =
        composeTestRule.onNode(hasText(string(AdminR.string.request_requested_by), substring = true) and isFocusable())

    @Test
    fun everyFactIsOnTheCardsAndOnlyThere() {
        setPage()

        factsCard().assertExists()
        composeTestRule.onNode(hasText("Radarr", substring = true)).assertExists()
        composeTestRule.onNode(hasText("Ultra-HD", substring = true)).assertExists()
        composeTestRule.onNode(hasText("/movies/4k", substring = true)).assertExists()
        composeTestRule.onNode(hasText("kids", substring = true)).assertExists()
        composeTestRule.onNode(hasText(string(AdminR.string.request_seasons)) and isFocusable()).assertExists()
        composeTestRule.onNode(hasText(string(UiR.string.request_downloads)) and isFocusable()).assertExists()
    }

    @Test
    fun theSheetOpensOnTheFirstActionNotOnTheCard() {
        setPage()

        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()
    }

    @Test
    fun upFromTheFirstActionWalksTheCardsAndDownReturnsToIt() {
        setPage()

        repeat(CARDS) { composeTestRule.pressOnRoot(Key.DirectionUp) }
        factsCard().assertIsFocused()

        repeat(CARDS) { composeTestRule.pressOnRoot(Key.DirectionDown) }
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()
    }

    /** Try again hands focus to the action's own row in the press, and it stays there while the retry saves and when it fails again. */
    @Test
    fun tryAgainPutsFocusOnTheActionsRowWhileTheRetrySavesAndAfterItFailsAgain() {
        setPage()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        events.tryEmit(ModerationEvent.BlockFailed)
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasText(string(UiR.string.action_try_again)) and isFocusable()).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()

        events.tryEmit(ModerationEvent.BlockFailed)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(string(R.string.tv_detail_approve)).assertIsFocused()
    }

    @Test
    fun aPageWithNoActionRestsOnTheCard() {
        detail = pending(RequestActions(), marksAs = false)
        setPage()

        factsCard().assertIsFocused()
    }

    @Test
    fun anApproveThatLeavesNoActionMovesFocusToTheCard() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        detail = pending(RequestActions(), marksAs = false)
        composeTestRule.waitForIdle()

        factsCard().assertIsFocused()
    }

    @Test
    fun backFromAPageAnActionOpenedReturnsToThatAction() {
        setPage()
        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as)).requestFocus()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(string(AdminR.string.media_mark_as)).assertIsFocused()
        assertEquals(0, closed)
    }
}
