package com.cooper.binge.companion.seerr.ui.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.ui.requests.ModerationScope
import com.cooper.binge.companion.seerr.ui.requests.RequestCounts
import com.cooper.binge.companion.seerr.ui.requests.RequestFilter
import com.cooper.binge.companion.seerr.ui.requests.RequestSort
import com.cooper.binge.companion.seerr.ui.requests.RequestsUiState
import com.cooper.binge.companion.seerr.ui.tv.requests.TvMyRequests
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestsActions
import com.cooper.binge.companion.seerr.ui.tv.requests.TvRequestsRowsBoard
import com.cooper.binge.companion.seerr.util.createSeerrKeyboardComposeRule
import com.cooper.binge.companion.seerr.util.string
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.cooper.binge.companion.seerr.core.ui.R as UiR
import com.cooper.binge.companion.seerr.feature.admin.R as AdminR

private const val HEAT = "Heat"
private const val BEAR = "The Bear"

/**
 * Home's first reveal: rows that arrive one by one would lay out above the card focus had already landed on, so the
 * board holds its loading page until every row has items or has finished loading, then keeps showing rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvRequestsRowsRevealTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardComposeRule()

    private var pendingItems by mutableStateOf(listOf(request(1, HEAT, SeerrRequestStatusCode.Pending)))
    private var pendingRefresh by mutableStateOf<TvLoadPhase>(TvLoadPhase.Idle)
    private var approvedItems by mutableStateOf(emptyList<com.cooper.binge.companion.seerr.ui.requests.RequestItem>())
    private var approvedRefresh by mutableStateOf<TvLoadPhase>(TvLoadPhase.Loading)

    @Test
    fun aRowStillLoadingWithNothingHoldsTheLoadingPageForTheOthers() {
        setBoard()

        card(HEAT).assertDoesNotExist()
    }

    @Test
    fun theRowsShowOnceTheLastRowArrives() {
        setBoard()

        approvedItems = listOf(request(2, BEAR, SeerrRequestStatusCode.Approved))
        approvedRefresh = TvLoadPhase.Idle
        settle()

        card(HEAT).assertExists()
        card(BEAR).assertExists()
    }

    @Test
    fun aRowThatFinishesEmptyOrFailedCountsAsSettled() {
        setBoard()

        approvedRefresh = TvLoadPhase.Failed
        settle()

        card(HEAT).assertExists()
    }

    @Test
    fun cachedRowsShowAtOnceWhileTheirRefreshRuns() {
        approvedItems = listOf(request(2, BEAR, SeerrRequestStatusCode.Approved))
        pendingRefresh = TvLoadPhase.Loading
        setBoard()

        card(HEAT).assertExists()
        card(BEAR).assertExists()
    }

    @Test
    fun aRowThatNeverAnswersIsGivenUpOnAfterTheTimeout() {
        setBoard()
        card(HEAT).assertDoesNotExist()

        composeTestRule.mainClock.advanceTimeBy(TV_ROWS_REVEAL_TIMEOUT_MS + 100)
        settle()

        card(HEAT).assertExists()
    }

    @Test
    fun onceShownALaterRefreshDoesNotBringTheLoadingPageBack() {
        setBoard()
        approvedRefresh = TvLoadPhase.Idle
        settle()
        card(HEAT).assertExists()

        approvedRefresh = TvLoadPhase.Loading
        settle()

        card(HEAT).assertExists()
    }

    @Test
    fun anAccountWithNoRequestsShowsTheEmptyPageNotTheLoadingPage() {
        setBoard(empty = true)
        // Every row, and the own-requests row, has settled empty: the state the view model's refresh record produces for it.
        composeTestRule.mainClock.advanceTimeBy(TV_ROWS_REVEAL_TIMEOUT_MS + 100)
        settle()

        composeTestRule.onNode(hasText(string(AdminR.string.requests_empty_all))).assertExists()
        composeTestRule.onNode(hasContentDescription(string(AdminR.string.tv_loading))).assertDoesNotExist()
    }

    @Test
    fun anEmptyBoardForAViewerWhoSeesOnlyTheirOwnRequestsSaysTheyHaveMadeNone() {
        setBoard(empty = true, permissions = SeerrPermissions(canRequestMovie = true))
        composeTestRule.mainClock.advanceTimeBy(TV_ROWS_REVEAL_TIMEOUT_MS + 100)
        settle()

        composeTestRule.onNode(hasText(string(UiR.string.requests_empty_own))).assertExists()
        composeTestRule.onNode(hasText(string(AdminR.string.requests_empty_all))).assertDoesNotExist()
    }

    @Test
    fun anEmptyBoardForAViewerWhoCanOnlyViewEveryonesRequestsKeepsTheServerWording() {
        setBoard(empty = true, permissions = SeerrPermissions(canViewRequests = true))
        composeTestRule.mainClock.advanceTimeBy(TV_ROWS_REVEAL_TIMEOUT_MS + 100)
        settle()

        composeTestRule.onNode(hasText(string(AdminR.string.requests_empty_all))).assertExists()
    }

    private fun setBoard(
        empty: Boolean = false,
        permissions: SeerrPermissions = SeerrPermissions(canManageRequests = true, canViewRequests = true),
    ) {
        // The timeout is the only thing the clock may not run ahead of: it is advanced by hand.
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            BingeTvTheme {
                TvRequestsRowsBoard(
                    state =
                        RequestsUiState.Ready(
                            filter = RequestFilter.All,
                            sort = RequestSort.Added,
                            counts = RequestCounts(total = 2, pending = 1, approved = 1, processing = 0, available = 0),
                            scope =
                                ModerationScope(
                                    permissions = permissions,
                                    currentUserId = 7,
                                    hasBlocklist = false,
                                ),
                            listVersion = 0,
                        ),
                    rowsFor = { filter ->
                        when {
                            empty -> TvPagedRows(count = 0, at = { null }, refresh = TvLoadPhase.Idle)
                            filter == RequestFilter.Pending ->
                                TvPagedRows(count = pendingItems.size, at = { pendingItems.getOrNull(it) }, refresh = pendingRefresh)
                            filter == RequestFilter.Approved ->
                                TvPagedRows(count = approvedItems.size, at = { approvedItems.getOrNull(it) }, refresh = approvedRefresh)
                            else -> TvPagedRows(count = 0, at = { null }, refresh = TvLoadPhase.Idle)
                        }
                    },
                    actions = TvRequestsActions(onOpenDetail = {}, onSeeAll = {}, onRetryLoad = {}, onRetryScope = {}),
                    mine =
                        TvMyRequests(
                            rows = TvPagedRows(count = 0, at = { null }, refresh = TvLoadPhase.Idle),
                            count = 0,
                            onSeeAll = {},
                        ).takeIf { empty },
                )
            }
        }
        settle()
    }

    // The clock is manual, so a state change needs a frame to recompose.
    private fun settle() {
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.waitForIdle()
    }

    private fun card(title: String) = composeTestRule.onNode(hasContentDescription(title) and isFocusable())
}
