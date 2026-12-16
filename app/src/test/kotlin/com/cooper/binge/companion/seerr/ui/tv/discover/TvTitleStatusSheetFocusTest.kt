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
import androidx.compose.ui.test.isFocused
import com.binge.designsystem.tv.testing.pressOnRoot
import com.binge.designsystem.tv.theme.BingeTvTheme
import com.cooper.binge.companion.seerr.R
import com.cooper.binge.companion.seerr.ui.discover.title.TitleState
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
 * The status sheet over a title's page, under a real D-pad: OK on the state opens it with focus on its first row, a row hands the page
 * to what it asks for, and Back closes only the sheet and returns focus to the state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvTitleStatusSheetFocusTest {
    @get:Rule
    val composeTestRule = createSeerrKeyboardAndroidComposeRule<ComponentActivity>()

    private val rows = mutableListOf<TvStatusRow>()
    private var closed = 0
    private var facts by mutableStateOf(factsWith(fourKOpen = true))

    private fun factsWith(fourKOpen: Boolean) =
        TvStatusFacts(
            title = "Hero Movie",
            state = TitleState.Available,
            canRequest = true,
            requestCount = 1,
            fourKOpen = fourKOpen,
            remainingOpen = false,
            mayUnblock = false,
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
                        onRow = { rows += it },
                        onClosed = {
                            closed++
                            open = false
                        },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun okOnTheStateOpensTheSheetOnItsFirstRowAndBackReturnsToTheState() {
        setPage()
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule.onNode(hasText(string(DiscoverR.string.request_sheet_submit_4k))).assertIsFocused()
        pressBack()
        assertEquals(1, closed)
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }

    @Test
    fun aRowReportsItselfAndLeavesTheSheetToThePage() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(TvStatusRow.RequestFourK), rows)
    }

    @Test
    fun unblockClosesTheSheetThroughItsCloserAndFocusReturnsToThePrimary() {
        facts =
            TvStatusFacts(
                title = "Hero Movie",
                state = TitleState.Blocklisted,
                canRequest = false,
                requestCount = 0,
                fourKOpen = false,
                remainingOpen = false,
                mayUnblock = true,
            )
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(listOf(TvStatusRow.Unblock), rows)
        assertEquals("the sheet closed through its closer", 1, closed)
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }

    @Test
    fun aSheetWithNoRowsRestsOnCloseAndOkClosesIt() {
        facts = factsWith(fourKOpen = false)
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNode(hasText(string(R.string.tv_sheet_close))).assertIsFocused()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        assertEquals(1, closed)
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }

    private fun reportFacts() =
        TvStatusFacts(
            title = "Hero Movie",
            state = TitleState.Available,
            canRequest = true,
            requestCount = 1,
            fourKOpen = false,
            remainingOpen = false,
            mayUnblock = false,
            report = TvReportTarget("https://seerr.example/movie/1", "Seerr", is4k = false),
        )

    private fun closeRow() = composeTestRule.onNode(hasText(string(R.string.tv_sheet_close)))

    @Test
    fun aSheetWithAnActionHasNoCloseRowAndOpensOnItsFirstRow() {
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        closeRow().assertDoesNotExist()
        composeTestRule.onNode(hasText(string(DiscoverR.string.request_sheet_submit_4k))).assertIsFocused()
    }

    @Test
    fun aSheetWithNoRowsKeepsCloseAndFocusesIt() {
        facts = factsWith(fourKOpen = false)
        setPage()

        composeTestRule.pressOnRoot(Key.DirectionCenter)

        closeRow().assertIsFocused()
    }

    @Test
    fun rowsThatArriveWhileTheSheetIsOpenTakeFocusFromTheClosedRow() {
        facts = factsWith(fourKOpen = false)
        setPage()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        closeRow().assertIsFocused()

        facts = factsWith(fourKOpen = true)
        composeTestRule.waitForIdle()

        closeRow().assertDoesNotExist()
        composeTestRule.onNode(hasText(string(DiscoverR.string.request_sheet_submit_4k))).assertIsFocused()
    }

    @Test
    fun rowsThatLeaveWhileTheSheetIsOpenLeaveFocusOnClose() {
        setPage()
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        facts = factsWith(fourKOpen = false)
        composeTestRule.waitForIdle()

        closeRow().assertIsFocused()
    }

    @Test
    fun reportOpensTheCodeWithFocusOnItAndBackStepsOutOneLevelAtATime() {
        facts = reportFacts()
        setPage()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.onNode(hasText(string(UiR.string.issue_report_title))).assertIsFocused()

        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule
            .onNode(
                hasContentDescription(string(R.string.tv_detail_report_scan_hint), substring = true) and isFocused(),
            ).assertExists()
        assertEquals(0, closed)

        pressBack()
        assertEquals(0, closed)
        composeTestRule.onNode(hasText(string(UiR.string.issue_report_title))).assertIsFocused()

        pressBack()
        assertEquals(1, closed)
        composeTestRule.onNode(hasText(STATE_LABEL)).assertIsFocused()
    }

    @Test
    fun theReportCodeNamesTheVersionWhereItIsTheFourKCopy() {
        facts =
            TvStatusFacts(
                title = "Hero Movie",
                state = TitleState.Available,
                canRequest = true,
                requestCount = 1,
                fourKOpen = false,
                remainingOpen = false,
                mayUnblock = false,
                report = TvReportTarget("https://seerr.example/movie/1?is4k=1", "Seerr", is4k = true),
            )
        setPage()
        composeTestRule.pressOnRoot(Key.DirectionCenter)
        composeTestRule.pressOnRoot(Key.DirectionCenter)

        composeTestRule.onNode(hasText(string(R.string.tv_detail_report_version_4k), substring = true)).assertExists()
    }

    private fun pressBack() {
        composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }
}
